package com.example.auto

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridTemplate
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.R
import com.example.YolDostuApplication
import com.example.auto.mirror.MirrorPermissionActivity
import com.example.data.local.AutoHomeLayout
import com.example.data.local.SpeedometerStyle
import com.example.data.local.AutoRightPanelMode
import com.example.data.local.AutoWallpaperStyle
import com.example.data.local.CarBrandBadge
import com.example.data.local.CockpitThemePreset
import com.example.data.local.EqualizerPreset
import com.example.data.local.RoutePinEntity
import com.example.data.radio.RadioCountry
import com.example.data.radio.RadioRepository
import com.example.data.radio.RadioStation
import com.example.data.tv.TvChannel
import com.example.data.weather.WeatherUiState
import com.example.location.TelemetryState
import com.example.media.ActiveMediaTarget
import com.example.media.AutoMediaLibraryService
import com.example.media.AutoMediaLibraryService.Companion.toMediaItem
import com.example.media.AutoWebMediaBridge
import com.example.media.WebMediaAction
import com.example.ai.DrivingContextSnapshot
import com.example.ai.GeminiRoadAssistant
import com.example.ai.activeAppCheckProvider
import com.example.ai.configureAppCheck
import com.example.auto.voice.AutoVoiceAssistant
import com.example.auto.voice.AutoVoiceCommand
import com.example.auto.voice.AutoVoiceCommandParser
import com.google.android.gms.location.LocationServices
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.math.roundToInt

class AutoDashboardScreen(
    carContext: CarContext,
    private val app: YolDostuApplication,
    private val surfaceState: MutableStateFlow<AutoSurfaceState>? = null,
    private val actionsState: MutableStateFlow<AutoSurfaceActions?>? = null
) : Screen(carContext), DefaultLifecycleObserver, AutoSurfaceActions {

    private var activeTabId: String = TAB_SPEED
    private var telemetry: TelemetryState = app.telemetryHolder.state.value
    private var weatherState: WeatherUiState = app.weatherRepository.weatherState.value
    private var channels: List<TvChannel> = app.tvChannelRepository.builtInChannels
    private var radioStations: List<RadioStation> = app.radioRepository.builtInStations
    private var activeMediaName: String? = null
    private var activeRadioStationId: String? = app.radioRepository.builtInStations.firstOrNull()?.id

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var collectJob: Job? = null
    private var pendingInvalidateJob: Job? = null
    private var lastInvalidationTime: Long = 0L
    private var autoResumeAttempted: Boolean = false
    private var hasShownBrandSplash: Boolean = false
    private var hasSpokenAutoWelcome: Boolean = false
    private var lastStoppedAtMillis: Long = 0L
    private var weatherRefreshedForRealGps: Boolean = false
    private var wasRadioPlayingBeforeVoice: Boolean = false
    private var wasWebPlayingBeforeVoice: Boolean = false
    private var voiceJob: Job? = null
    private var currentAutoHomeLayout: AutoHomeLayout = AutoHomeLayout.MAP_OVERLAY
    private val geminiAssistant: GeminiRoadAssistant
        get() = app.geminiRoadAssistant

    private val voiceAssistant: AutoVoiceAssistant = AutoVoiceAssistant(
        context = carContext,
        onTranscriptReady = { transcript -> executeVoiceCommand(transcript) },
        onPrepareAudioForListening = {
            wasRadioPlayingBeforeVoice = !AutoWebMediaBridge.isWebActive && mediaController?.isPlaying == true
            wasWebPlayingBeforeVoice = AutoWebMediaBridge.state.value.let {
                it.target == ActiveMediaTarget.WEB_BROWSER && it.isPlaying
            }
            if (wasRadioPlayingBeforeVoice) mediaController?.pause()
            if (wasWebPlayingBeforeVoice) AutoWebMediaBridge.pauseWebOnly()
        },
        onRestoreAudioIfNeeded = {
            restoreAudioAfterVoice()
        }
    )

    private val mediaListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncMediaStateToSurface()
            if (activeTabId == TAB_RADIO || !isSurfaceCockpitActive()) {
                throttledInvalidate()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncMediaStateToSurface()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            activeMediaName = mediaItem?.mediaMetadata?.title?.toString()
            val id = mediaItem?.mediaId
            if (!id.isNullOrBlank() && radioStations.any { it.id == id }) {
                activeRadioStationId = id
            }
            syncMediaStateToSurface()
            if (!isSurfaceCockpitActive()) {
                throttledInvalidate()
            }
        }
    }

    init {
        lifecycle.addObserver(this)
        actionsState?.value = this
    }

    override fun onStart(owner: LifecycleOwner) {
        actionsState?.value = this
        lifecycleScope.launch {
            runCatching { app.userPreferencesRepository.ensureBronzeLuxeMigration() }
        }
        runCatching {
            val sessionToken = SessionToken(
                carContext,
                ComponentName(carContext, AutoMediaLibraryService::class.java)
            )
            val future = MediaController.Builder(carContext, sessionToken).buildAsync()
            controllerFuture = future
            future.addListener({
                if (controllerFuture !== future || !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                    return@addListener
                }
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(mediaListener)
                    activeMediaName = controller.currentMediaItem?.mediaMetadata?.title?.toString()
                    controller.currentMediaItem?.mediaId?.let { id ->
                        if (radioStations.any { it.id == id }) {
                            activeRadioStationId = id
                        }
                    }
                    if (!autoResumeAttempted) {
                        autoResumeAttempted = true
                        lifecycleScope.launch {
                            val prefs = app.userPreferencesRepository.preferences.first()
                            surfaceState?.update { it.copy(headingUp = prefs.mapFollowHeading) }
                            if (prefs.autoResumeRadio && !controller.isPlaying) {
                                val station = radioStations.firstOrNull { it.id == prefs.lastRadioStationId }
                                    ?: radioStations.firstOrNull { it.isFavorite }
                                    ?: radioStations.firstOrNull()
                                if (station != null) {
                                    playRadioStation(station)
                                }
                            }
                        }
                    }
                    syncMediaStateToSurface()
                    throttledInvalidate()
                }
            }, ContextCompat.getMainExecutor(carContext))
        }

        collectJob?.cancel()
        collectJob = lifecycleScope.launch {
            launch {
                voiceAssistant.state.collect { vs ->
                    surfaceState?.update { it.copy(voiceUiState = vs) }
                }
            }
            launch {
                app.userPreferencesRepository.preferences.collect { prefs ->
                    val layoutChanged = prefs.autoHomeLayout != currentAutoHomeLayout
                    currentAutoHomeLayout = prefs.autoHomeLayout
                    if (layoutChanged) {
                        invalidateSafe()
                    }
                }
            }
            launch {
                app.telemetryHolder.state.collect { state ->
                    val trackingChanged = state.isTracking != telemetry.isTracking
                    telemetry = state
                    if (!weatherRefreshedForRealGps && state.lastLatitude != null && state.lastLongitude != null) {
                        weatherRefreshedForRealGps = true
                        launch {
                            app.weatherRepository.refreshForLocation(state.lastLatitude, state.lastLongitude)
                        }
                    }
                    // The Compose surface already observes telemetry directly; only invalidate the
                    // Car App template when tracking status flips (ActionStrip icon) or in fallback mode.
                    if (trackingChanged || !isSurfaceCockpitActive()) {
                        throttledInvalidate()
                    }
                }
            }
            launch {
                app.weatherRepository.weatherState.collect { state ->
                    weatherState = state
                    if (!isSurfaceCockpitActive()) {
                        throttledInvalidate()
                    }
                }
            }
            launch {
                app.tvChannelRepository.channels.collect { list ->
                    channels = list
                    if (!isSurfaceCockpitActive()) {
                        throttledInvalidate()
                    }
                }
            }
            launch {
                app.radioRepository.stations.collect { list ->
                    radioStations = list
                    if (activeRadioStationId == null) {
                        activeRadioStationId = list.firstOrNull()?.id
                        syncMediaStateToSurface()
                    }
                    if (!isSurfaceCockpitActive()) {
                        throttledInvalidate()
                    }
                }
            }
            launch {
                if (telemetry.lastLatitude != null && telemetry.lastLongitude != null) {
                    weatherRefreshedForRealGps = true
                    app.weatherRepository.refreshForLocation(
                        telemetry.lastLatitude,
                        telemetry.lastLongitude
                    )
                } else if (
                    ContextCompat.checkSelfPermission(
                        carContext,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(
                        carContext,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                ) {
                    try {
                        LocationServices.getFusedLocationProviderClient(carContext).lastLocation
                            .addOnSuccessListener { loc ->
                                if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return@addOnSuccessListener
                                if (loc != null) {
                                    weatherRefreshedForRealGps = true
                                    app.telemetryHolder.onLocationUpdate(loc)
                                    lifecycleScope.launch {
                                        app.weatherRepository.refreshForLocation(loc.latitude, loc.longitude)
                                    }
                                } else if (app.weatherRepository.hasSavedRealLocation()) {
                                    lifecycleScope.launch {
                                        app.weatherRepository.refreshForLocation()
                                    }
                                }
                            }
                    } catch (_: SecurityException) {
                        // Location permission revoked at runtime
                    } catch (_: Exception) {
                        // Ignore fused location failure during auto startup
                    }
                } else if (app.weatherRepository.hasSavedRealLocation()) {
                    app.weatherRepository.refreshForLocation()
                }
            }
            launch {
                delay(4000L)
                if (app.phoneAppsRepository.apps.value.isEmpty()) {
                    app.phoneAppsRepository.refreshInstalledApps()
                }
            }
            launch {
                delay(2500L)
                app.obdManager.startAutoConnectIfEnabled()
            }
            launch {
                val prefs = app.userPreferencesRepository.preferences.first()
                app.voiceAlertManager.isEnabled = prefs.voiceAlertsEnabled
                app.voiceAlertManager.isSpeedLimitAlertEnabled = prefs.speedLimitAlertEnabled
                app.voiceAlertManager.isWittyModeEnabled = prefs.wittyVoiceEnabled
                app.voiceAlertManager.driverName = prefs.driverName
                app.voiceAlertManager.welcomeMessage = prefs.welcomeMessage

                val shouldShowSplash = !hasShownBrandSplash
                hasShownBrandSplash = true
                if (lastStoppedAtMillis > 0L && System.currentTimeMillis() - lastStoppedAtMillis > 10 * 60_000L) {
                    hasSpokenAutoWelcome = false
                }
                surfaceState?.update {
                    it.copy(
                        headingUp = prefs.mapFollowHeading,
                        showBrandSplash = shouldShowSplash,
                        brandSplashWeatherText = "Konum ve hava alınıyor"
                    )
                }
                val splashHideJob = if (shouldShowSplash) {
                    launch {
                        delay(3400L)
                        surfaceState?.update { it.copy(showBrandSplash = false) }
                    }
                } else {
                    null
                }

                // Wait up to 6.5s for a real GPS + district + weather fix so the car always greets with live ilçe & weather.
                val weatherSuccess = withTimeoutOrNull(6_500L) {
                    app.weatherRepository.weatherState.first {
                        it is WeatherUiState.Success && it.info.isFromRealLocation
                    }
                } as? WeatherUiState.Success
                val realInfo = weatherSuccess?.info?.takeIf { it.isFromRealLocation }
                val weatherText = realInfo?.let {
                    "${it.locationName} ${it.temperatureC}°C ${it.conditionText}"
                } ?: "Konum alınıyor"

                surfaceState?.update {
                    it.copy(brandSplashWeatherText = weatherText)
                }

                val customTrim = prefs.welcomeMessage.trim()
                val nameTrim = prefs.driverName.trim()
                val aiGreetingBody = if (realInfo != null && prefs.voiceAlertsEnabled && !hasSpokenAutoWelcome) {
                    if (activeAppCheckProvider == "uninitialized") {
                        configureAppCheck(app, null)
                    }
                    runCatching {
                        geminiAssistant.generateStartupGreeting(
                            driverName = nameTrim,
                            districtName = realInfo.locationName,
                            temperatureC = realInfo.temperatureC,
                            conditionText = realInfo.conditionText,
                            wittyMode = prefs.wittyVoiceEnabled,
                            includeSalutation = false
                        )
                    }.getOrNull()?.takeIf { it.isNotBlank() }
                } else {
                    null
                }

                val welcomeParts = if (aiGreetingBody != null) {
                    buildList {
                        if (nameTrim.isNotEmpty()) {
                            add(if (nameTrim.endsWith(".") || nameTrim.endsWith("!") || nameTrim.endsWith("?")) nameTrim else "$nameTrim.")
                        }
                        if (customTrim.isNotEmpty()) {
                            add(if (customTrim.endsWith(".") || customTrim.endsWith("!") || customTrim.endsWith("?")) customTrim else "$customTrim.")
                        }
                        add(aiGreetingBody)
                    }
                } else {
                    app.voiceAlertManager.buildDynamicWelcomeParts(
                        rawName = nameTrim,
                        rawCustomMessage = customTrim,
                        locationName = realInfo?.locationName,
                        temperatureC = realInfo?.temperatureC,
                        conditionText = realInfo?.conditionText,
                        witty = prefs.wittyVoiceEnabled
                    )
                }

                val bannerGreeting = welcomeParts.joinToString(" ").ifBlank { "Hoş geldiniz" }
                surfaceState?.update {
                    it.copy(
                        welcomeBannerText = "$bannerGreeting • $weatherText",
                        brandSplashWeatherText = weatherText
                    )
                }
                if (!hasSpokenAutoWelcome && prefs.voiceAlertsEnabled) {
                    hasSpokenAutoWelcome = true
                    app.voiceAlertManager.announceWelcomeParts(welcomeParts, forceForAutoConnect = true)
                }
                splashHideJob?.join()
                delay(7000L)
                surfaceState?.update { it.copy(welcomeBannerText = null) }
            }
        }
        if (activeTabId == TAB_SPORT) {
            app.motionSensorTracker.start()
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        lastStoppedAtMillis = System.currentTimeMillis()
        app.motionSensorTracker.stop()
        voiceAssistant.cancelAndDismiss()
        pendingInvalidateJob?.cancel()
        pendingInvalidateJob = null
        collectJob?.cancel()
        collectJob = null
        voiceJob?.cancel()
        voiceJob = null
        mediaController?.removeListener(mediaListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }

    override fun onDestroy(owner: LifecycleOwner) {
        voiceAssistant.release()
    }

    private fun syncMediaStateToSurface() {
        val controller = mediaController
        val isWebActive = AutoWebMediaBridge.isWebActive
        surfaceState?.update { current ->
            current.copy(
                activeRadioStationId = activeRadioStationId ?: radioStations.firstOrNull()?.id,
                isRadioPlaying = !isWebActive && controller?.isPlaying == true,
                isRadioBuffering = !isWebActive && controller?.playbackState == Player.STATE_BUFFERING
            )
        }
    }

    private fun isSurfaceCockpitActive(): Boolean {
        val state = surfaceState
        return carContext.carAppApiLevel >= 2 && state != null && !state.value.surfaceFailed
    }

    private fun throttledInvalidate() {
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.CREATED)) return
        val now = System.currentTimeMillis()
        val elapsed = now - lastInvalidationTime
        if (elapsed >= MIN_INVALIDATE_INTERVAL_MS) {
            pendingInvalidateJob?.cancel()
            pendingInvalidateJob = null
            lastInvalidationTime = now
            runCatching { invalidate() }
        } else if (pendingInvalidateJob?.isActive != true) {
            val waitMs = (MIN_INVALIDATE_INTERVAL_MS - elapsed).coerceAtLeast(250L)
            pendingInvalidateJob = lifecycleScope.launch {
                delay(waitMs)
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.CREATED)) {
                    lastInvalidationTime = System.currentTimeMillis()
                    runCatching { invalidate() }
                }
            }
        }
    }

    private fun invalidateSafe() {
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.CREATED)) return
        pendingInvalidateJob?.cancel()
        pendingInvalidateJob = null
        lastInvalidationTime = System.currentTimeMillis()
        runCatching { invalidate() }
    }

    override fun onGetTemplate(): Template {
        return if (isSurfaceCockpitActive()) {
            buildFullScreenNavigationTemplate()
        } else {
            buildFallbackMenuTemplate()
        }
    }

    private fun tintedIcon(@DrawableRes resId: Int, color: CarColor? = null): CarIcon {
        val builder = CarIcon.Builder(IconCompat.createWithResource(carContext, resId))
        if (color != null) {
            builder.setTint(color)
        }
        return builder.build()
    }

    override fun onSelectTab(tabId: String) {
        activeTabId = tabId
        if (tabId == TAB_SPORT) {
            app.motionSensorTracker.start()
        } else {
            app.motionSensorTracker.stop()
        }
        surfaceState?.update { current ->
            if (tabId == TAB_TV) {
                mediaController?.pause()
                val channel = current.tvVideoChannel ?: channels.firstOrNull()
                current.copy(
                    activeTabId = TAB_TV,
                    tvVideoChannel = channel,
                    isTvVideoActive = channel != null,
                    showTvChannelGrid = channel == null,
                    pipMode = AutoPipMode.NONE,
                    showStyleDialog = false
                )
            } else {
                current.copy(
                    activeTabId = tabId,
                    isTvVideoActive = false,
                    showTvChannelGrid = false,
                    showStyleDialog = false,
                    pipMode = if (tabId == TAB_RADIO && current.pipMode == AutoPipMode.RADIO) {
                        AutoPipMode.NONE
                    } else {
                        current.pipMode
                    },
                    isMirrorViewActive = tabId == TAB_APPS && app.screenMirrorHolder.state.value.isMirroring,
                    expandBrowserOnAppsOpen = false
                )
            }
        }
        if (tabId == TAB_APPS && app.phoneAppsRepository.apps.value.isEmpty()) {
            lifecycleScope.launch {
                app.phoneAppsRepository.refreshInstalledApps()
                throttledInvalidate()
            }
        }
        invalidateSafe()
    }

    override fun onToggleTrip() {
        val hasLocation = hasLocationPermission()
        if (!hasLocation) {
            CarToast.makeText(
                carContext,
                "Güvenli bir anda telefon ekranından konum izni verin.",
                CarToast.LENGTH_LONG
            ).show()
            return
        }
        app.telemetryHolder.toggleTripRecording()
        invalidateSafe()
    }

    override fun onResetTrip() {
        app.telemetryHolder.resetSessionMetrics()
        CarToast.makeText(carContext, "Sürüş verileri sıfırlandı", CarToast.LENGTH_SHORT).show()
        invalidateSafe()
    }

    override fun onCycleSpeedLimit() {
        app.telemetryHolder.cycleSpeedLimit()
        val nextLimit = app.telemetryHolder.state.value.speedLimitKmh
        val msg = if (nextLimit > 0) "Hız limiti: $nextLimit km/s" else "Hız limiti uyarısı kapalı"
        CarToast.makeText(carContext, msg, CarToast.LENGTH_SHORT).show()
        invalidateSafe()
    }

    private fun activeRadioQueuePool(): List<RadioStation> {
        val queue = app.radioRepository.playbackQueue.value
        if (queue.isNotEmpty()) return queue
        val dir = app.radioRepository.directoryStations.value
        if (dir.isNotEmpty()) return dir
        return radioStations
    }

    private fun resolveRadioStation(stationId: String?): RadioStation? {
        if (stationId == null) return activeRadioQueuePool().firstOrNull()
        return app.radioRepository.directoryStations.value.firstOrNull { it.id == stationId }
            ?: app.radioRepository.playbackQueue.value.firstOrNull { it.id == stationId }
            ?: radioStations.firstOrNull { it.id == stationId }
            ?: activeRadioQueuePool().firstOrNull()
    }

    override fun onSelectRadioStation(station: RadioStation) {
        playRadioStation(station)
    }

    override fun onSelectRadioStationWithQueue(station: RadioStation, queue: List<RadioStation>) {
        if (queue.isNotEmpty()) {
            app.radioRepository.setPlaybackQueue(queue)
        }
        playRadioStation(station)
    }

    override fun onSelectRadioCountry(country: RadioCountry) {
        lifecycleScope.launch {
            app.radioRepository.selectCountry(country)
        }
    }

    override fun onBackToRadioCountries() {
        app.radioRepository.clearSelectedCountry()
    }

    override fun onLoadMoreRadioStations() {
        lifecycleScope.launch {
            app.radioRepository.loadMoreCountryStations()
        }
    }

    override fun onRefreshRadioCountries() {
        lifecycleScope.launch {
            app.radioRepository.loadCountries(force = true)
        }
    }

    override fun onToggleRadioFavorite(station: RadioStation) {
        lifecycleScope.launch {
            app.radioRepository.toggleFavorite(station)
        }
    }

    override fun onToggleRadioPlayPause() {
        val controller = mediaController
        val wasWebActive = AutoWebMediaBridge.state.value.target == ActiveMediaTarget.WEB_BROWSER
        if (controller == null || wasWebActive) {
            AutoWebMediaBridge.pauseWebOnly()
            AutoWebMediaBridge.markRadioActive()
            val target = resolveRadioStation(activeRadioStationId)
            if (target != null) playRadioStation(target)
            return
        }
        if (controller.isPlaying) {
            controller.pause()
            syncMediaStateToSurface()
            invalidateSafe()
        } else if (controller.currentMediaItem != null &&
            (activeRadioQueuePool().any { it.id == controller.currentMediaItem?.mediaId } ||
                radioStations.any { it.id == controller.currentMediaItem?.mediaId })
        ) {
            AutoWebMediaBridge.pauseWebOnly()
            AutoWebMediaBridge.markRadioActive()
            controller.play()
            syncMediaStateToSurface()
            invalidateSafe()
        } else {
            val target = resolveRadioStation(activeRadioStationId)
            if (target != null) playRadioStation(target)
        }
    }

    override fun onStepRadio(step: Int) {
        val pool = activeRadioQueuePool()
        if (pool.isEmpty()) return
        val currentIdx = pool.indexOfFirst { it.id == activeRadioStationId }.coerceAtLeast(0)
        val nextIdx = ((currentIdx + step) % pool.size + pool.size) % pool.size
        playRadioStation(pool[nextIdx])
    }

    override fun onSelectTvChannel(channel: TvChannel) {
        AutoWebMediaBridge.pauseWebOnly()
        AutoWebMediaBridge.markRadioActive()
        mediaController?.pause()
        surfaceState?.update {
            it.copy(
                activeTabId = TAB_TV,
                tvVideoChannel = channel,
                isTvVideoActive = true,
                showTvChannelGrid = false
            )
        }
        activeMediaName = channel.name
        CarToast.makeText(carContext, "${channel.name} tam ekran başlatılıyor", CarToast.LENGTH_SHORT).show()
        invalidateSafe()
    }

    override fun onStepTvChannel(step: Int) {
        if (channels.isEmpty()) return
        val currentId = surfaceState?.value?.tvVideoChannel?.id
        val currentIdx = channels.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
        val nextIdx = ((currentIdx + step) % channels.size + channels.size) % channels.size
        onSelectTvChannel(channels[nextIdx])
    }

    override fun onToggleTvChannelGrid() {
        surfaceState?.update {
            it.copy(
                activeTabId = TAB_TV,
                showTvChannelGrid = !it.showTvChannelGrid
            )
        }
        invalidateSafe()
    }

    override fun onStopTvVideo() {
        surfaceState?.update {
            it.copy(
                isTvVideoActive = false,
                showTvChannelGrid = true
            )
        }
        invalidateSafe()
    }

    override fun onRefreshWeather() {
        lifecycleScope.launch {
            app.weatherRepository.refreshForLocation(
                telemetry.lastLatitude,
                telemetry.lastLongitude
            )
        }
        CarToast.makeText(carContext, "Hava durumu güncelleniyor", CarToast.LENGTH_SHORT).show()
    }

    override fun onToggleMapFullscreen() {
        surfaceState?.update { it.copy(isMapFullscreen = !it.isMapFullscreen) }
        invalidateSafe()
    }

    override fun onToggleHeadingUp() {
        val next = !(surfaceState?.value?.headingUp ?: true)
        surfaceState?.update { it.copy(headingUp = next) }
        lifecycleScope.launch {
            app.userPreferencesRepository.setMapFollowHeading(next)
        }
        CarToast.makeText(
            carContext,
            if (next) "Harita gidiş yönüne dönüyor" else "Kuzey yukarı harita",
            CarToast.LENGTH_SHORT
        ).show()
    }

    override fun onDropQuickPin(category: String, label: String) {
        val lat = telemetry.lastLatitude ?: return
        val lon = telemetry.lastLongitude ?: return
        lifecycleScope.launch {
            app.garageRepository.addRoutePin(
                RoutePinEntity(
                    tripId = telemetry.activeTripId,
                    latitude = lat,
                    longitude = lon,
                    label = label,
                    category = category
                )
            )
        }
        CarToast.makeText(carContext, "$label iğnesi bırakıldı", CarToast.LENGTH_SHORT).show()
    }

    override fun onDismissWelcomeBanner() {
        surfaceState?.update { it.copy(welcomeBannerText = null) }
    }

    override fun onLaunchPhoneApp(packageName: String, label: String) {
        app.screenMirrorHolder.setActiveAppLabel(label)
        val launched = app.phoneAppsRepository.launchApp(packageName)
        if (launched) {
            surfaceState?.update {
                it.copy(
                    activeTabId = TAB_APPS,
                    isMirrorViewActive = true
                )
            }
            val msg = if (app.screenMirrorHolder.state.value.isMirroring) {
                "$label açıldı • Canlı yansıtma devam ediyor"
            } else {
                "$label açıldı • Görüntü için canlı yansıtmayı 1 kez başlatın"
            }
            CarToast.makeText(carContext, msg, CarToast.LENGTH_SHORT).show()
        } else {
            CarToast.makeText(carContext, "$label başlatılamadı", CarToast.LENGTH_SHORT).show()
        }
        invalidateSafe()
    }

    override fun onToggleMirrorView(showMirror: Boolean) {
        surfaceState?.update { it.copy(isMirrorViewActive = showMirror) }
    }

    override fun onMirrorTap(normX: Float, normY: Float) {
        CarToast.makeText(
            carContext,
            "Ekran yansıtma izleme modundadır; kontrolü telefondan yapın.",
            CarToast.LENGTH_SHORT
        ).show()
    }

    override fun onMirrorSwipe(
        startNormX: Float,
        startNormY: Float,
        endNormX: Float,
        endNormY: Float
    ) {
        // View-only mirroring without accessibility service.
    }

    override fun onMirrorGlobalAction(actionType: Int) {
        CarToast.makeText(
            carContext,
            "Ekran yansıtma izleme modundadır.",
            CarToast.LENGTH_SHORT
        ).show()
    }

    override fun onRequestMirrorPermissionFromAuto() {
        if (app.screenMirrorHolder.state.value.isMirroring) {
            surfaceState?.update {
                it.copy(
                    activeTabId = TAB_APPS,
                    isMirrorViewActive = true
                )
            }
            CarToast.makeText(
                carContext,
                "Canlı yansıtma zaten aktif.",
                CarToast.LENGTH_SHORT
            ).show()
            invalidateSafe()
            return
        }

        val pm = carContext.getSystemService(android.os.PowerManager::class.java)
        val km = carContext.getSystemService(android.app.KeyguardManager::class.java)
        val isLocked = (pm?.isInteractive == false) || (km?.isKeyguardLocked == true)

        MirrorPermissionActivity.launch(app)
        val msg = if (isLocked) {
            "Telefon ekranının kilidini açıp yansıtma onayına dokunun."
        } else {
            "Telefonda 1 kez ekran yansıtma iznini onaylayın."
        }
        CarToast.makeText(carContext, msg, CarToast.LENGTH_LONG).show()
    }

    override fun onRefreshPhoneApps() {
        lifecycleScope.launch {
            app.phoneAppsRepository.refreshInstalledApps()
        }
    }

    override fun onSetEqualizerPreset(preset: EqualizerPreset) {
        lifecycleScope.launch {
            app.userPreferencesRepository.setEqualizerPreset(preset)
        }
        CarToast.makeText(carContext, "EQ: ${preset.label}", CarToast.LENGTH_SHORT).show()
    }

    override fun onSetThemePreset(preset: CockpitThemePreset) {
        lifecycleScope.launch {
            app.userPreferencesRepository.setThemePreset(preset)
        }
        CarToast.makeText(carContext, "Tema: ${preset.label}", CarToast.LENGTH_SHORT).show()
    }

    override fun onSetWallpaperStyle(style: AutoWallpaperStyle) {
        lifecycleScope.launch {
            app.userPreferencesRepository.setAutoWallpaperStyle(style)
        }
        CarToast.makeText(carContext, "Duvar kağıdı: ${style.label}", CarToast.LENGTH_SHORT).show()
    }

    override fun onSetCarBrandBadge(badge: CarBrandBadge) {
        lifecycleScope.launch {
            app.userPreferencesRepository.setCarBrandBadge(badge)
        }
        CarToast.makeText(carContext, "Marka: ${badge.label}", CarToast.LENGTH_SHORT).show()
    }

    override fun onToggleCinemaNightMode() {
        lifecycleScope.launch {
            val current = app.userPreferencesRepository.preferences.first().cinemaNightMode
            val next = !current
            app.userPreferencesRepository.setCinemaNightMode(next)
            CarToast.makeText(
                carContext,
                if (next) "Gece Sinema Modu açıldı" else "Gece Sinema Modu kapatıldı",
                CarToast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onToggleAmbientEdgeGlow() {
        lifecycleScope.launch {
            val current = app.userPreferencesRepository.preferences.first().ambientEdgeGlowEnabled
            val next = !current
            app.userPreferencesRepository.setAmbientEdgeGlowEnabled(next)
            CarToast.makeText(
                carContext,
                if (next) "Ambiyans Kenar LED açıldı" else "Ambiyans Kenar LED kapatıldı",
                CarToast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onToggleStyleDialog(show: Boolean) {
        surfaceState?.update {
            it.copy(
                showStyleDialog = show,
                showMainMenu = if (show) false else it.showMainMenu
            )
        }
    }

    override fun onTriggerVoiceAssistant() {
        voiceJob?.cancel()
        voiceJob = null
        surfaceState?.update {
            it.copy(
                showEmergencyOverlay = false,
                showStyleDialog = false,
                showMainMenu = false
            )
        }
        voiceAssistant.startListening()
    }

    override fun onCancelVoiceAssistant() {
        voiceJob?.cancel()
        voiceJob = null
        voiceAssistant.cancelAndDismiss()
        restoreAudioAfterVoice()
    }

    override fun onToggleEmergencyOverlay(show: Boolean) {
        if (show) {
            voiceAssistant.cancelAndDismiss()
        }
        surfaceState?.update {
            it.copy(
                showEmergencyOverlay = show,
                showStyleDialog = false,
                showMainMenu = if (show) false else it.showMainMenu,
                showNavigationSearch = if (show) false else it.showNavigationSearch
            )
        }
        if (show) {
            speakFeedback("Acil durum ekranı açıldı.")
        }
    }

    override fun onToggleNavigationSearch(show: Boolean) {
        if (show) {
            voiceAssistant.cancelAndDismiss()
        }
        surfaceState?.update {
            it.copy(
                showNavigationSearch = show,
                showStyleDialog = false,
                showMainMenu = if (show) false else it.showMainMenu,
                showEmergencyOverlay = if (show) false else it.showEmergencyOverlay
            )
        }
    }

    override fun onToggleMainMenu(show: Boolean) {
        if (show) {
            voiceAssistant.cancelAndDismiss()
        }
        surfaceState?.update {
            it.copy(
                showMainMenu = show,
                showStyleDialog = if (show) false else it.showStyleDialog,
                showEmergencyOverlay = if (show) false else it.showEmergencyOverlay,
                showNavigationSearch = if (show) false else it.showNavigationSearch
            )
        }
    }

    override fun onToggleTrafficLayer() {
        lifecycleScope.launch {
            val prefs = app.userPreferencesRepository.preferences.first()
            val next = !prefs.trafficLayerEnabled
            app.userPreferencesRepository.setTrafficLayerEnabled(next)
            speakFeedback(
                when {
                    !next -> "Canlı trafik katmanı kapatıldı."
                    prefs.tomtomApiKey.isBlank() -> "Canlı trafik için Ayarlar ekranından TomTom API anahtarı ekleyin."
                    else -> "Canlı trafik katmanı açıldı."
                }
            )
        }
    }

    override fun onCycleMapTileStyle() {
        lifecycleScope.launch {
            val current = app.userPreferencesRepository.preferences.first().mapTileStyle
            val next = if (current == com.example.data.local.MapTileStyle.STANDARD) {
                com.example.data.local.MapTileStyle.DARK
            } else {
                com.example.data.local.MapTileStyle.STANDARD
            }
            app.userPreferencesRepository.setMapTileStyle(next)
        }
    }

    override fun onCancelNavigationRoute() {
        app.navigationManager.cancelRoute()
        speakFeedback("Navigasyon iptal edildi.")
    }

    override fun onStartNavigationToPoi(poi: com.example.data.poi.NearbyPoi) {
        val state = app.telemetryHolder.state.value
        val sLat = state.lastLatitude ?: return
        val sLon = state.lastLongitude ?: return
        app.navigationManager.startRouteToCoords(sLat, sLon, poi.latitude, poi.longitude, poi.name)
        speakFeedback("${poi.name} için rota oluşturuldu.")
    }

    override fun onSaveParkedCar() {
        val state = app.telemetryHolder.state.value
        if (state.lastLatitude == null || state.lastLongitude == null) {
            speakFeedback("GPS konumu bekleniyor.")
            return
        }
        app.telemetryHolder.saveManualParkedCar()
        speakFeedback("Park konumu kaydedildi.")
    }

    override fun onRefreshPois(force: Boolean) {
        val state = app.telemetryHolder.state.value
        val lat = state.lastLatitude ?: return
        val lon = state.lastLongitude ?: return
        lifecycleScope.launch {
            app.poiRepository.fetchNearbyPois(lat, lon, forceRefresh = force)
        }
    }

    private fun speakFeedback(message: String) {
        runCatching {
            app.voiceAlertManager.speakExternalRemark(message, flush = true)
        }
    }

    private fun restoreAudioAfterVoice(waitForSpeechStart: Boolean = false) {
        val resumeRadio = wasRadioPlayingBeforeVoice
        val resumeWeb = wasWebPlayingBeforeVoice
        wasRadioPlayingBeforeVoice = false
        wasWebPlayingBeforeVoice = false
        if (!resumeRadio && !resumeWeb) return
        lifecycleScope.launch {
            if (waitForSpeechStart) {
                withTimeoutOrNull(1_400L) {
                    app.voiceAlertManager.duckingActive.first { it }
                }
            }
            app.voiceAlertManager.duckingActive.first { !it }
            when {
                resumeRadio -> mediaController?.play()
                resumeWeb -> AutoWebMediaBridge.executeAction(WebMediaAction.PLAY)
            }
        }
    }

    private fun executeVoiceCommand(transcript: String): String? {
        val cmd = AutoVoiceCommandParser.parse(transcript, radioStations, channels)
        if (cmd is AutoVoiceCommand.Unknown) {
            askGeminiFromAuto(cmd.rawText.ifBlank { transcript })
            return null
        }
        val confirmation: String = when (cmd) {
            is AutoVoiceCommand.PlayRadioStation -> {
                wasRadioPlayingBeforeVoice = false
                wasWebPlayingBeforeVoice = false
                playRadioStation(cmd.station)
                "${cmd.station.name} açılıyor."
            }
            is AutoVoiceCommand.StepRadio -> {
                wasRadioPlayingBeforeVoice = false
                wasWebPlayingBeforeVoice = false
                onStepRadio(cmd.step)
                if (cmd.step > 0) "Sonraki radyo açılıyor." else "Önceki radyo açılıyor."
            }
            is AutoVoiceCommand.OpenTvChannel -> {
                wasRadioPlayingBeforeVoice = false
                wasWebPlayingBeforeVoice = false
                onSelectTvChannel(cmd.channel)
                "${cmd.channel.name} açılıyor."
            }
            is AutoVoiceCommand.StepTvChannel -> {
                wasRadioPlayingBeforeVoice = false
                wasWebPlayingBeforeVoice = false
                onStepTvChannel(cmd.step)
                if (cmd.step > 0) "Sonraki kanal açılıyor." else "Önceki kanal açılıyor."
            }
            AutoVoiceCommand.OpenTvGrid -> {
                onSelectTab(TAB_TV)
                surfaceState?.update { it.copy(showTvChannelGrid = true) }
                restoreAudioAfterVoice()
                "Canlı TV kanalları açılıyor."
            }
            AutoVoiceCommand.StopTv -> {
                wasRadioPlayingBeforeVoice = false
                wasWebPlayingBeforeVoice = false
                onStopTvVideo()
                "Televizyon kapatıldı."
            }
            is AutoVoiceCommand.SearchYouTubeMusic -> {
                wasRadioPlayingBeforeVoice = false
                wasWebPlayingBeforeVoice = false
                mediaController?.pause()
                activeTabId = TAB_SPEED
                surfaceState?.update {
                    it.copy(
                        activeTabId = TAB_SPEED,
                        rightPanelOverride = AutoRightPanelContent.YT_MUSIC,
                        isTvVideoActive = false,
                        isMapFullscreen = false,
                        pendingBrowserSearch = PendingBrowserSearch(
                            isMusic = true,
                            query = cmd.query,
                            nonce = System.currentTimeMillis()
                        )
                    )
                }
                "YouTube Müzik'te ${cmd.query} açılıyor."
            }
            is AutoVoiceCommand.SearchYouTube -> {
                wasRadioPlayingBeforeVoice = false
                wasWebPlayingBeforeVoice = false
                mediaController?.pause()
                activeTabId = TAB_SPEED
                surfaceState?.update {
                    it.copy(
                        activeTabId = TAB_SPEED,
                        rightPanelOverride = AutoRightPanelContent.YOUTUBE,
                        isTvVideoActive = false,
                        isMapFullscreen = false,
                        pendingBrowserSearch = PendingBrowserSearch(
                            isMusic = false,
                            query = cmd.query,
                            nonce = System.currentTimeMillis()
                        )
                    )
                }
                "YouTube'da ${cmd.query} açılıyor."
            }
            AutoVoiceCommand.OpenYouTubeMusic -> {
                wasRadioPlayingBeforeVoice = false
                wasWebPlayingBeforeVoice = false
                activeTabId = TAB_SPEED
                surfaceState?.update {
                    it.copy(
                        activeTabId = TAB_SPEED,
                        rightPanelOverride = AutoRightPanelContent.YT_MUSIC,
                        isTvVideoActive = false,
                        isMapFullscreen = false
                    )
                }
                "YouTube Müzik açılıyor."
            }
            AutoVoiceCommand.OpenYouTube -> {
                wasRadioPlayingBeforeVoice = false
                wasWebPlayingBeforeVoice = false
                activeTabId = TAB_SPEED
                surfaceState?.update {
                    it.copy(
                        activeTabId = TAB_SPEED,
                        rightPanelOverride = AutoRightPanelContent.YOUTUBE,
                        isTvVideoActive = false,
                        isMapFullscreen = false
                    )
                }
                "YouTube açılıyor."
            }
            AutoVoiceCommand.StopMedia -> {
                wasRadioPlayingBeforeVoice = false
                wasWebPlayingBeforeVoice = false
                mediaController?.pause()
                AutoWebMediaBridge.pauseWebOnly()
                syncMediaStateToSurface()
                "Medya durduruldu."
            }
            AutoVoiceCommand.ResumeMedia -> {
                if (wasWebPlayingBeforeVoice || AutoWebMediaBridge.isWebActive) {
                    wasRadioPlayingBeforeVoice = false
                    wasWebPlayingBeforeVoice = false
                    AutoWebMediaBridge.executeAction(WebMediaAction.PLAY)
                    "Müzik devam ediyor."
                } else {
                    wasRadioPlayingBeforeVoice = false
                    wasWebPlayingBeforeVoice = false
                    onToggleRadioPlayPause()
                    "Radyo başlatılıyor."
                }
            }
            AutoVoiceCommand.NextMedia -> {
                wasRadioPlayingBeforeVoice = false
                wasWebPlayingBeforeVoice = false
                if (AutoWebMediaBridge.isWebActive) {
                    AutoWebMediaBridge.executeAction(WebMediaAction.NEXT)
                } else {
                    onStepRadio(1)
                }
                "Sonrakine geçildi."
            }
            AutoVoiceCommand.PreviousMedia -> {
                wasRadioPlayingBeforeVoice = false
                wasWebPlayingBeforeVoice = false
                if (AutoWebMediaBridge.isWebActive) {
                    AutoWebMediaBridge.executeAction(WebMediaAction.PREVIOUS)
                } else {
                    onStepRadio(-1)
                }
                "Öncekine geçildi."
            }
            is AutoVoiceCommand.OpenScreen -> {
                onSelectTab(cmd.tabId)
                restoreAudioAfterVoice()
                when (cmd.tabId) {
                    TAB_SPORT -> "Spor ekranı açılıyor."
                    TAB_OBD -> "OBD araç bilgileri açılıyor."
                    TAB_WEATHER -> "Hava durumu açılıyor."
                    TAB_RADIO -> "Radyo ekranı açılıyor."
                    TAB_TV -> "Canlı TV açılıyor."
                    TAB_APPS -> "Uygulamalar açılıyor."
                    else -> "Ana ekran açılıyor."
                }
            }
            AutoVoiceCommand.OpenMapFullscreen -> {
                activeTabId = TAB_SPEED
                surfaceState?.update {
                    it.copy(
                        activeTabId = TAB_SPEED,
                        isMapFullscreen = true,
                        isTvVideoActive = false
                    )
                }
                restoreAudioAfterVoice()
                "Tam ekran harita açılıyor."
            }
            is AutoVoiceCommand.ToggleNightMode -> {
                lifecycleScope.launch {
                    app.userPreferencesRepository.setCinemaNightMode(cmd.enable)
                }
                restoreAudioAfterVoice()
                if (cmd.enable) "Gece modu açıldı." else "Gece modu kapatıldı."
            }
            is AutoVoiceCommand.SetSpeedLimit -> {
                app.telemetryHolder.setSpeedLimit(cmd.limitKmh)
                lifecycleScope.launch {
                    app.userPreferencesRepository.setSpeedLimitKmh(cmd.limitKmh)
                }
                restoreAudioAfterVoice()
                if (cmd.limitKmh > 0) "Hız limiti ${cmd.limitKmh} olarak ayarlandı." else "Hız limiti kapatıldı."
            }
            AutoVoiceCommand.StartTrip -> {
                if (!telemetry.isTracking) onToggleTrip()
                restoreAudioAfterVoice()
                "Sürüş kaydı başlatıldı."
            }
            AutoVoiceCommand.StopTrip -> {
                if (telemetry.isTracking) onToggleTrip()
                restoreAudioAfterVoice()
                "Sürüş kaydı bitirildi."
            }
            AutoVoiceCommand.ResetTrip -> {
                onResetTrip()
                restoreAudioAfterVoice()
                "Sürüş verileri sıfırlandı."
            }
            AutoVoiceCommand.OpenEmergency -> {
                restoreAudioAfterVoice()
                onToggleEmergencyOverlay(true)
                "Acil durum ekranı açılıyor."
            }
            is AutoVoiceCommand.NavigateTo -> {
                restoreAudioAfterVoice()
                activeTabId = TAB_SPEED
                surfaceState?.update {
                    it.copy(
                        activeTabId = TAB_SPEED,
                        isMapFullscreen = true,
                        showNavigationSearch = false,
                        rightPanelOverride = AutoRightPanelContent.MAP,
                        isTvVideoActive = false
                    )
                }
                app.navigationManager.startRouteByQuery(cmd.destinationQuery) { ok, msg ->
                    if (!ok) speakFeedback(msg)
                }
                "${cmd.destinationQuery} için rota aranıyor."
            }
            AutoVoiceCommand.NavigateHome -> {
                restoreAudioAfterVoice()
                lifecycleScope.launch {
                    val prefs = app.userPreferencesRepository.preferences.first()
                    val home = prefs.homePlace
                    val sLat = telemetry.lastLatitude
                    val sLon = telemetry.lastLongitude
                    if (home == null) {
                        speakFeedback("Kayıtlı ev adresi bulunamadı. Ayarlar'dan ekleyebilirsiniz.")
                    } else if (sLat == null || sLon == null) {
                        speakFeedback("GPS konumu bekleniyor.")
                    } else {
                        surfaceState?.update {
                            it.copy(activeTabId = TAB_SPEED, isMapFullscreen = true, showNavigationSearch = false, rightPanelOverride = AutoRightPanelContent.MAP)
                        }
                        app.navigationManager.startRouteToCoords(sLat, sLon, home.latitude, home.longitude, "Ev")
                    }
                }
                "Ev rotası hazırlanıyor."
            }
            AutoVoiceCommand.NavigateWork -> {
                restoreAudioAfterVoice()
                lifecycleScope.launch {
                    val prefs = app.userPreferencesRepository.preferences.first()
                    val work = prefs.workPlace
                    val sLat = telemetry.lastLatitude
                    val sLon = telemetry.lastLongitude
                    if (work == null) {
                        speakFeedback("Kayıtlı iş adresi bulunamadı. Ayarlar'dan ekleyebilirsiniz.")
                    } else if (sLat == null || sLon == null) {
                        speakFeedback("GPS konumu bekleniyor.")
                    } else {
                        surfaceState?.update {
                            it.copy(activeTabId = TAB_SPEED, isMapFullscreen = true, showNavigationSearch = false, rightPanelOverride = AutoRightPanelContent.MAP)
                        }
                        app.navigationManager.startRouteToCoords(sLat, sLon, work.latitude, work.longitude, "İş")
                    }
                }
                "İş rotası hazırlanıyor."
            }
            AutoVoiceCommand.CancelNavigation -> {
                restoreAudioAfterVoice()
                app.navigationManager.cancelRoute()
                "Navigasyon iptal edildi."
            }
            is AutoVoiceCommand.ToggleTrafficLayer -> {
                restoreAudioAfterVoice()
                lifecycleScope.launch {
                    app.userPreferencesRepository.setTrafficLayerEnabled(cmd.enable)
                }
                if (cmd.enable) "Canlı trafik katmanı açıldı." else "Canlı trafik katmanı kapatıldı."
            }
            is AutoVoiceCommand.Unknown -> {
                // Already handled above before the when block
                return null
            }
        }
        speakFeedback(confirmation)
        invalidateSafe()
        return confirmation
    }

    private fun askGeminiFromAuto(question: String) {
        val cleaned = question.trim()
        if (cleaned.isBlank()) {
            restoreAudioAfterVoice()
            voiceAssistant.showFinalFeedback(question, "Söylediğiniz anlaşılamadı.", isError = true)
            return
        }
        voiceJob?.cancel()
        if (activeAppCheckProvider == "uninitialized") {
            configureAppCheck(app, null)
        }
        voiceAssistant.showProcessing(cleaned, "Düşünüyorum...")
        voiceJob = lifecycleScope.launch {
            try {
                val prefs = app.userPreferencesRepository.preferences.first()
                val weatherInfo = (weatherState as? WeatherUiState.Success)?.info?.takeIf { it.isFromRealLocation }
                val weatherText = weatherInfo?.let {
                    "${it.locationName}, ${it.temperatureC}°C, ${it.conditionText}"
                }
                val webState = AutoWebMediaBridge.state.value
                val mediaSummary = when {
                    webState.target == ActiveMediaTarget.WEB_BROWSER && webState.title.isNotBlank() ->
                        (if (webState.isMusic) "YouTube Müzik: " else "YouTube: ") + webState.title
                    !activeMediaName.isNullOrBlank() -> "Radyo: $activeMediaName"
                    else -> null
                }
                val snapshot = DrivingContextSnapshot(
                    driverName = prefs.driverName,
                    speedKmh = telemetry.currentSpeedKmh.roundToInt(),
                    speedLimitKmh = telemetry.speedLimitKmh,
                    avgSpeedKmh = telemetry.avgSpeedKmh.roundToInt(),
                    distanceKm = telemetry.distanceMeters / 1000.0,
                    elapsedMinutes = (telemetry.elapsedSeconds / 60L).toInt(),
                    slopePercent = telemetry.roadSlopePercent,
                    weatherSummary = weatherText,
                    carModel = prefs.carModelLabel.ifBlank { prefs.carBrandBadge.label },
                    wittyMode = prefs.wittyVoiceEnabled,
                    activeMediaSummary = mediaSummary,
                    districtName = weatherInfo?.locationName
                )

                val reply = geminiAssistant.streamReply(cleaned, snapshot) { partial ->
                    if (partial.isNotBlank()) {
                        voiceAssistant.updateStreamingFeedback(cleaned, partial)
                    }
                }
                if (reply.isNotBlank()) {
                    voiceAssistant.showFinalFeedback(cleaned, reply, isError = false, dismissAfterMs = 6800L)
                    speakFeedback(reply)
                    restoreAudioAfterVoice(waitForSpeechStart = true)
                } else {
                    val msg = "Şu an yanıt alınamadı, lütfen tekrar deneyin."
                    voiceAssistant.showFinalFeedback(cleaned, msg, isError = true)
                    speakFeedback(msg)
                    restoreAudioAfterVoice(waitForSpeechStart = true)
                }
            } catch (e: TimeoutCancellationException) {
                val msg = "Bağlantı zaman aşımına uğradı. İnterneti kontrol edip tekrar deneyin."
                voiceAssistant.showFinalFeedback(cleaned, msg, isError = true)
                speakFeedback(msg)
                restoreAudioAfterVoice(waitForSpeechStart = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("AutoDashboardScreen", "Gemini voice query failed", e)
                val raw = e.localizedMessage.orEmpty()
                val msg = when {
                    raw.contains("too many attempts", ignoreCase = true) ||
                        raw.contains("rate limit", ignoreCase = true) ||
                        raw.contains("quota", ignoreCase = true) ||
                        raw.contains("429") ->
                        "Asistan şu an yoğun, birkaç dakika sonra tekrar deneyin."
                    raw.contains("App Check", ignoreCase = true) ||
                        raw.contains("attestation", ignoreCase = true) ||
                        raw.contains("recaptcha", ignoreCase = true) ->
                        "Asistan doğrulaması tamamlanamadı. VPN kapalıysa tekrar deneyin."
                    else -> "Asistan bağlantısında sorun oluştu. Doğrudan komutlar çalışıyor."
                }
                voiceAssistant.showFinalFeedback(cleaned, msg, isError = true)
                speakFeedback(msg)
                restoreAudioAfterVoice(waitForSpeechStart = true)
            }
        }
    }

    override fun onSetRightPanelContent(content: AutoRightPanelContent) {
        surfaceState?.update { it.copy(rightPanelOverride = content, expandBrowserOnAppsOpen = false) }
    }

    override fun onSetAutoRightPanelMode(mode: AutoRightPanelMode) {
        lifecycleScope.launch {
            app.userPreferencesRepository.setAutoRightPanelMode(mode)
        }
        surfaceState?.update {
            it.copy(
                rightPanelOverride = AutoRightPanelContent.DEFAULT,
                expandBrowserOnAppsOpen = false
            )
        }
        CarToast.makeText(carContext, "Sağ panel: ${mode.label}", CarToast.LENGTH_SHORT).show()
    }

    override fun onSetAutoHomeLayout(layout: AutoHomeLayout) {
        lifecycleScope.launch {
            app.userPreferencesRepository.setAutoHomeLayout(layout)
        }
        surfaceState?.update {
            it.copy(
                activeTabId = TAB_SPEED,
                isTvVideoActive = false,
                showTvChannelGrid = false,
                isMapFullscreen = false
            )
        }
        CarToast.makeText(carContext, "Ana ekran: ${layout.label}", CarToast.LENGTH_SHORT).show()
        invalidateSafe()
    }

    override fun onSetSpeedometerStyle(style: SpeedometerStyle) {
        lifecycleScope.launch {
            app.userPreferencesRepository.setSpeedometerStyle(style)
        }
        CarToast.makeText(carContext, "Kadran: ${style.label}", CarToast.LENGTH_SHORT).show()
    }

    override fun onToggleAutoHideCockpitChrome() {
        lifecycleScope.launch {
            val current = app.userPreferencesRepository.preferences.first().autoHideCockpitChrome
            app.userPreferencesRepository.setAutoHideCockpitChrome(!current)
        }
    }

    override fun onOpenBrowserFullscreen(isMusic: Boolean) {
        activeTabId = TAB_APPS
        surfaceState?.update {
            it.copy(
                activeTabId = TAB_APPS,
                rightPanelOverride = if (isMusic) AutoRightPanelContent.YT_MUSIC else AutoRightPanelContent.YOUTUBE,
                expandBrowserOnAppsOpen = true,
                isMirrorViewActive = false,
                isTvVideoActive = false,
                showTvChannelGrid = false,
                showStyleDialog = false
            )
        }
        invalidateSafe()
    }

    override fun onSetPipMode(mode: AutoPipMode) {
        if (mode == AutoPipMode.TV) {
            AutoWebMediaBridge.pauseWebOnly()
            AutoWebMediaBridge.markRadioActive()
            mediaController?.pause()
            val fallbackChannel = surfaceState?.value?.tvVideoChannel ?: channels.firstOrNull()
            if (fallbackChannel == null) {
                CarToast.makeText(carContext, "TV kanalı bulunamadı", CarToast.LENGTH_SHORT).show()
                return
            }
            surfaceState?.update {
                it.copy(
                    pipMode = AutoPipMode.TV,
                    tvVideoChannel = fallbackChannel
                )
            }
        } else {
            surfaceState?.update { it.copy(pipMode = mode) }
        }
    }

    override fun onArmLaunchTimer() {
        app.telemetryHolder.armLaunchTimer()
        CarToast.makeText(carContext, "0–100 km/s ölçümü hazır! Kalkış yapabilirsiniz.", CarToast.LENGTH_SHORT).show()
    }

    override fun onResetLaunchTimer() {
        app.telemetryHolder.resetLaunchTimer()
    }

    override fun onResetPeakG() {
        app.motionSensorTracker.resetPeak()
        CarToast.makeText(carContext, "Peak G sıfırlandı", CarToast.LENGTH_SHORT).show()
    }

    override fun onDismissBrandSplash() {
        surfaceState?.update { it.copy(showBrandSplash = false) }
    }

    override fun onConnectObd() {
        app.obdManager.connect()
    }

    override fun onDisconnectObd() {
        app.obdManager.disconnect(speakSummary = true)
    }

    override fun onReadObdDtcs() {
        app.obdManager.readDtcs()
    }

    override fun onExplainObdDtcs() {
        app.obdManager.explainDtcsWithGemini(speakAloud = true)
    }

    override fun onToggleObdShiftMode() {
        app.obdManager.toggleShiftMode()
    }

    override fun onDismissObdAlert() {
        app.obdManager.dismissActiveAlert()
    }

    private fun buildFullScreenNavigationTemplate(): Template {
        // On MAP_OVERLAY mode, keep the system ActionStrip minimal (single icon-only button, no title)
        // because Android Auto requires setActionStrip() on NavigationTemplate and all tabs live in
        // our auto-hiding top-left menu cluster instead of crowding the top-right corner.
        val isMapOverlayMode = activeTabId == TAB_SPEED && currentAutoHomeLayout == AutoHomeLayout.MAP_OVERLAY
        val actionStrip = if (isMapOverlayMode) {
            ActionStrip.Builder()
                .addAction(
                    Action.Builder()
                        .setIcon(tintedIcon(R.drawable.ic_car_speed, CarColor.PRIMARY))
                        .setOnClickListener { onToggleMainMenu(true) }
                        .build()
                )
                .build()
        } else {
            // Car App Library allows at most 1 label button on an ActionStrip; keep active tab labeled and others crisp tinted icons so all 4 tabs stay visible.
            val speedActionBuilder = Action.Builder()
                .setIcon(tintedIcon(R.drawable.ic_car_speed, if (activeTabId == TAB_SPEED) CarColor.PRIMARY else null))
                .setOnClickListener { onSelectTab(TAB_SPEED) }
            if (activeTabId == TAB_SPEED) speedActionBuilder.setTitle("Km")

            val radioActionBuilder = Action.Builder()
                .setIcon(tintedIcon(R.drawable.ic_car_radio, if (activeTabId == TAB_RADIO) CarColor.GREEN else null))
                .setOnClickListener { onSelectTab(TAB_RADIO) }
            if (activeTabId == TAB_RADIO) radioActionBuilder.setTitle("Radyo")

            val tvActionBuilder = Action.Builder()
                .setIcon(tintedIcon(R.drawable.ic_car_tv, if (activeTabId == TAB_TV) CarColor.RED else null))
                .setOnClickListener { onSelectTab(TAB_TV) }
            if (activeTabId == TAB_TV) tvActionBuilder.setTitle("Canlı TV")

            val weatherActionBuilder = Action.Builder()
                .setIcon(tintedIcon(R.drawable.ic_car_weather, if (activeTabId == TAB_WEATHER) CarColor.YELLOW else null))
                .setOnClickListener { onSelectTab(TAB_WEATHER) }
            if (activeTabId == TAB_WEATHER) weatherActionBuilder.setTitle("Hava")

            ActionStrip.Builder()
                .addAction(speedActionBuilder.build())
                .addAction(radioActionBuilder.build())
                .addAction(tvActionBuilder.build())
                .addAction(weatherActionBuilder.build())
                .build()
        }

        val mapActionStripBuilder = ActionStrip.Builder()
            .addAction(Action.PAN)

        when (activeTabId) {
            TAB_RADIO -> {
                val isPlaying = mediaController?.isPlaying == true
                mapActionStripBuilder
                    .addAction(
                        Action.Builder()
                            .setIcon(tintedIcon(R.drawable.ic_car_prev))
                            .setOnClickListener { onStepRadio(-1) }
                            .build()
                    )
                    .addAction(
                        Action.Builder()
                            .setIcon(tintedIcon(if (isPlaying) R.drawable.ic_car_stop else R.drawable.ic_car_play, CarColor.GREEN))
                            .setOnClickListener { onToggleRadioPlayPause() }
                            .build()
                    )
                    .addAction(
                        Action.Builder()
                            .setIcon(tintedIcon(R.drawable.ic_car_next))
                            .setOnClickListener { onStepRadio(1) }
                            .build()
                    )
            }

            TAB_TV -> {
                mapActionStripBuilder
                    .addAction(
                        Action.Builder()
                            .setIcon(tintedIcon(R.drawable.ic_car_prev))
                            .setOnClickListener { onStepTvChannel(-1) }
                            .build()
                    )
                    .addAction(
                        Action.Builder()
                            .setIcon(tintedIcon(R.drawable.ic_car_tv, CarColor.PRIMARY))
                            .setOnClickListener { onToggleTvChannelGrid() }
                            .build()
                    )
                    .addAction(
                        Action.Builder()
                            .setIcon(tintedIcon(R.drawable.ic_car_next))
                            .setOnClickListener { onStepTvChannel(1) }
                            .build()
                    )
            }

            TAB_WEATHER -> {
                mapActionStripBuilder.addAction(
                    Action.Builder()
                        .setIcon(tintedIcon(R.drawable.ic_car_weather, CarColor.YELLOW))
                        .setOnClickListener { onRefreshWeather() }
                        .build()
                )
            }

            else -> {
                // Bitir/Başlat and Limit buttons are already placed prominently inside the speedometer card.
                // Keeping MapActionStrip minimal avoids covering the radio bar and bottom quick-action dock.
            }
        }

        return NavigationTemplate.Builder()
            .setActionStrip(actionStrip)
            .setMapActionStrip(mapActionStripBuilder.build())
            .setPanModeListener { inPanMode ->
                surfaceState?.update { it.copy(isPanMode = inPanMode) }
            }
            .build()
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            carContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                carContext,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
    }

    private fun buildFallbackMenuTemplate(): Template {
        val listBuilder = ItemList.Builder()
            .addItem(
                Row.Builder()
                    .setImage(tintedIcon(R.drawable.ic_car_speed, CarColor.PRIMARY), Row.IMAGE_TYPE_ICON)
                    .setTitle("Anlık: ${telemetry.currentSpeedKmh.roundToInt()} km/s • Ort: ${telemetry.avgSpeedKmh.roundToInt()} km/s")
                    .addText("Maks: ${telemetry.maxSpeedKmh.roundToInt()} km/s • Mesafe: ${formatDistance(telemetry.distanceMeters)}")
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(AutoDetailScreen(carContext, this, TAB_SPEED))
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setImage(tintedIcon(R.drawable.ic_car_weather, CarColor.YELLOW), Row.IMAGE_TYPE_ICON)
                    .setTitle("Hava Durumu")
                    .addText(weatherSummaryLine())
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(AutoDetailScreen(carContext, this, TAB_WEATHER))
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setImage(tintedIcon(R.drawable.ic_car_radio, CarColor.GREEN), Row.IMAGE_TYPE_ICON)
                    .setTitle("Dünya Radyoları")
                    .addText("Kategorilere ayrılmış dünya radyoları")
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(AutoDetailScreen(carContext, this, TAB_RADIO))
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setImage(tintedIcon(R.drawable.ic_car_tv, CarColor.BLUE), Row.IMAGE_TYPE_ICON)
                    .setTitle("Canlı TV (Ses Modu)")
                    .addText("Kanalları araçta canlı ses yayını olarak aç")
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(AutoDetailScreen(carContext, this, TAB_TV))
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setImage(tintedIcon(R.drawable.ic_car_speed, CarColor.YELLOW), Row.IMAGE_TYPE_ICON)
                    .setTitle("Spor Kokpit & 0–100")
                    .addText("G-Force ölçer, eğim ve hızlanma kronometresi")
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(AutoDetailScreen(carContext, this, TAB_SPORT))
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setImage(tintedIcon(R.drawable.ic_car_play, CarColor.RED), Row.IMAGE_TYPE_ICON)
                    .setTitle("Telefon Uygulamaları")
                    .addText("Kurulu uygulamaları telefonda açıp yansıt")
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(AutoDetailScreen(carContext, this, TAB_APPS))
                    }
                    .build()
            )

        return ListTemplate.Builder()
            .setTitle("YolDostu")
            .setHeaderAction(Action.APP_ICON)
            .setSingleList(listBuilder.build())
            .build()
    }

    internal fun buildSpeedPaneTemplate(
        includeHeader: Boolean,
        title: String = "Hız & Yol Kaydı",
        headerAction: Action = Action.BACK
    ): PaneTemplate {
        val isOverLimit = telemetry.speedLimitKmh > 0 && telemetry.currentSpeedKmh > telemetry.speedLimitKmh
        val paneBuilder = Pane.Builder()
            .addRow(
                Row.Builder()
                    .setImage(tintedIcon(R.drawable.ic_car_speed, if (isOverLimit) CarColor.RED else CarColor.PRIMARY), Row.IMAGE_TYPE_ICON)
                    .setTitle("${telemetry.currentSpeedKmh.roundToInt()} km/s • Ort ${telemetry.avgSpeedKmh.roundToInt()}")
                    .addText(if (telemetry.isTracking) "Kayıt Aktif" else "Kayda Hazır")
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle(if (telemetry.isTracking) "Kaydı Bitir" else "Kaydı Başlat")
                    .setOnClickListener { onToggleTrip() }
                    .build()
            )

        val builder = PaneTemplate.Builder(paneBuilder.build())
        if (includeHeader) {
            builder.setTitle(title).setHeaderAction(headerAction)
        }
        return builder.build()
    }

    internal fun buildWeatherListTemplate(
        includeHeader: Boolean,
        title: String = "Hava Durumu",
        headerAction: Action = Action.BACK
    ): ListTemplate {
        val listBuilder = ItemList.Builder()
        when (val state = weatherState) {
            WeatherUiState.Loading -> {
                listBuilder.addItem(
                    Row.Builder()
                        .setTitle("Hava durumu yükleniyor...")
                        .build()
                )
            }
            is WeatherUiState.Error -> {
                listBuilder.addItem(
                    Row.Builder()
                        .setTitle("Hava bilgisi alınamadı")
                        .addText(state.message)
                        .build()
                )
            }
            is WeatherUiState.Success -> {
                val info = state.info
                listBuilder.addItem(
                    Row.Builder()
                        .setTitle("${info.locationName}: ${info.temperatureC}°C • ${info.conditionText}")
                        .addText("Hissedilen ${info.feelsLikeC}°C • Rüzgar ${info.windSpeedKmh} km/s")
                        .build()
                )
            }
        }
        val builder = ListTemplate.Builder().setSingleList(listBuilder.build())
        if (includeHeader) {
            builder.setTitle(title).setHeaderAction(headerAction)
        }
        return builder.build()
    }

    internal fun buildRadioCategoryGridTemplate(
        includeHeader: Boolean,
        title: String = "Dünya Radyoları",
        headerAction: Action = Action.BACK
    ): GridTemplate {
        val listBuilder = ItemList.Builder()
        radioStations.groupBy { it.category }.entries.take(6).forEach { (category, stationsInCat) ->
            val (iconRes, tint) = radioCategoryVisual(category)
            listBuilder.addItem(
                GridItem.Builder()
                    .setImage(tintedIcon(iconRes, tint), GridItem.IMAGE_TYPE_ICON)
                    .setTitle(category)
                    .setText("${stationsInCat.size} radyo")
                    .setOnClickListener {
                        screenManager.push(
                            AutoRadioCategoryScreen(
                                carContext = carContext,
                                category = category,
                                stations = stationsInCat,
                                activeMediaName = activeMediaName,
                                onSelectStation = { station -> playRadioStation(station) }
                            )
                        )
                    }
                    .build()
            )
        }
        val builder = GridTemplate.Builder().setSingleList(listBuilder.build())
        if (includeHeader) {
            builder.setTitle(title).setHeaderAction(headerAction)
        }
        return builder.build()
    }

    internal fun buildTvGridTemplate(
        includeHeader: Boolean,
        title: String = "Canlı TV",
        headerAction: Action = Action.BACK
    ): GridTemplate {
        val listBuilder = ItemList.Builder()
        channels.take(6).forEach { channel ->
            listBuilder.addItem(
                GridItem.Builder()
                    .setImage(tintedIcon(R.drawable.ic_car_tv, CarColor.PRIMARY), GridItem.IMAGE_TYPE_ICON)
                    .setTitle(channel.name)
                    .setText(channel.category)
                    .setOnClickListener { playAudioChannel(channel) }
                    .build()
            )
        }
        val builder = GridTemplate.Builder().setSingleList(listBuilder.build())
        if (includeHeader) {
            builder.setTitle(title).setHeaderAction(headerAction)
        }
        return builder.build()
    }

    internal fun buildAppsListTemplate(
        includeHeader: Boolean,
        title: String = "Telefon Uygulamaları",
        headerAction: Action = Action.BACK
    ): ListTemplate {
        val listBuilder = ItemList.Builder()
        val apps = app.phoneAppsRepository.apps.value.take(6)
        if (apps.isEmpty()) {
            listBuilder.addItem(
                Row.Builder()
                    .setTitle("Uygulamalar yükleniyor...")
                    .addText("Telefon ekranından yansıtma izni verebilirsiniz")
                    .build()
            )
        } else {
            apps.forEach { entry ->
                listBuilder.addItem(
                    Row.Builder()
                        .setTitle(entry.label)
                        .addText(entry.packageName)
                        .setOnClickListener {
                            app.phoneAppsRepository.launchApp(entry.packageName)
                            CarToast.makeText(carContext, "${entry.label} açılıyor", CarToast.LENGTH_SHORT).show()
                        }
                        .build()
                )
            }
        }
        val builder = ListTemplate.Builder().setSingleList(listBuilder.build())
        if (includeHeader) {
            builder.setTitle(title).setHeaderAction(headerAction)
        }
        return builder.build()
    }

    private fun radioCategoryVisual(category: String): Pair<Int, CarColor> = when (category) {
        RadioRepository.CAT_TURKEY -> R.drawable.ic_car_radio to CarColor.RED
        RadioRepository.CAT_NEWS -> R.drawable.ic_car_news to CarColor.BLUE
        RadioRepository.CAT_JAZZ -> R.drawable.ic_car_music to CarColor.YELLOW
        RadioRepository.CAT_CHILL -> R.drawable.ic_car_music to CarColor.GREEN
        RadioRepository.CAT_ROCK -> R.drawable.ic_car_radio to CarColor.PRIMARY
        RadioRepository.CAT_CLASSICAL -> R.drawable.ic_car_music to CarColor.SECONDARY
        else -> R.drawable.ic_car_news to CarColor.PRIMARY
    }

    private fun playAudioChannel(channel: TvChannel) {
        val controller = mediaController ?: return
        runCatching {
            controller.setMediaItem(channel.toMediaItem())
            controller.prepare()
            controller.play()
            activeMediaName = channel.name
            invalidateSafe()
        }
    }

    private fun playRadioStation(station: RadioStation) {
        // Smart audio handoff: starting Radio pauses any playing YouTube / YT Music tab
        AutoWebMediaBridge.pauseWebOnly()
        AutoWebMediaBridge.markRadioActive()
        surfaceState?.update {
            it.copy(
                activeRadioStationId = station.id,
                isTvVideoActive = false
            )
        }
        activeRadioStationId = station.id
        val controller = mediaController
        if (controller == null) {
            CarToast.makeText(carContext, "Radyo oynatıcı hazırlanıyor...", CarToast.LENGTH_SHORT).show()
            return
        }
        val started = runCatching {
            val playbackPool = app.radioRepository.playbackQueue.value
            val fullQueue = when {
                playbackPool.any { it.id == station.id } -> playbackPool
                radioStations.any { it.id == station.id } -> radioStations
                else -> listOf(station)
            }
            val fullTargetIndex = fullQueue.indexOfFirst { it.id == station.id }.coerceAtLeast(0)
            // Keep MediaController queue bounded to <= 250 items centered around the active station for snappy IPC
            val queue = if (fullQueue.size <= 250) {
                fullQueue
            } else {
                val start = (fullTargetIndex - 125).coerceIn(0, fullQueue.size - 250)
                fullQueue.subList(start, start + 250)
            }
            val targetIndex = queue.indexOfFirst { it.id == station.id }.coerceAtLeast(0)
            // Keep the active country queue loaded so car steering-wheel Next/Previous immediately switches stations
            val queueMatches = controller.mediaItemCount == queue.size &&
                queue.indices.all { idx -> controller.getMediaItemAt(idx).mediaId == queue[idx].id }
            if (queueMatches) {
                controller.seekToDefaultPosition(targetIndex)
            } else {
                controller.setMediaItems(queue.map { it.toMediaItem() }, targetIndex, 0L)
            }
            controller.prepare()
            controller.play()
            true
        }.getOrDefault(false)
        if (!started) {
            CarToast.makeText(carContext, "${station.name} açılamadı", CarToast.LENGTH_SHORT).show()
            return
        }
        activeMediaName = station.name
        lifecycleScope.launch {
            app.userPreferencesRepository.setLastRadioStationId(station.id)
        }
        CarToast.makeText(carContext, "${station.name} çalınıyor", CarToast.LENGTH_SHORT).show()
        syncMediaStateToSurface()
        invalidateSafe()
    }

    private fun weatherSummaryLine(): String = when (val state = weatherState) {
        WeatherUiState.Loading -> "Hava verisi yükleniyor..."
        is WeatherUiState.Error -> "Bağlantı bekleniyor"
        is WeatherUiState.Success -> "${state.info.locationName}: ${state.info.temperatureC}°C, ${state.info.conditionText}"
    }

    companion object {
        private const val MIN_INVALIDATE_INTERVAL_MS = 4000L
        const val TAB_SPEED = "tab_speed"
        const val TAB_SPORT = "tab_sport"
        const val TAB_OBD = "tab_obd"
        const val TAB_WEATHER = "tab_weather"
        const val TAB_RADIO = "tab_radio"
        const val TAB_TV = "tab_tv"
        const val TAB_APPS = "tab_apps"

        fun formatDistance(meters: Double): String {
            return if (meters < 1000.0) {
                "${meters.roundToInt()} m"
            } else {
                String.format(Locale.forLanguageTag("tr-TR"), "%.2f km", meters / 1000.0)
            }
        }

        fun formatDuration(seconds: Long): String {
            val hrs = seconds / 3600
            val mins = (seconds % 3600) / 60
            val secs = seconds % 60
            return if (hrs > 0) {
                String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
            } else {
                String.format(Locale.US, "%02d:%02d", mins, secs)
            }
        }
    }
}

class AutoRadioCategoryScreen(
    carContext: CarContext,
    private val category: String,
    private val stations: List<RadioStation>,
    private var activeMediaName: String?,
    private val onSelectStation: (RadioStation) -> Unit
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val listBuilder = ItemList.Builder()
        stations.take(6).forEach { station ->
            val isSelected = activeMediaName == station.name
            val icon = CarIcon.Builder(
                IconCompat.createWithResource(
                    carContext,
                    if (isSelected) R.drawable.ic_car_play else R.drawable.ic_car_radio
                )
            )
                .setTint(if (isSelected) CarColor.GREEN else CarColor.PRIMARY)
                .build()

            listBuilder.addItem(
                GridItem.Builder()
                    .setImage(icon, GridItem.IMAGE_TYPE_ICON)
                    .setTitle(station.name)
                    .setText(if (isSelected) "Çalıyor • ${station.country}" else station.country)
                    .setOnClickListener {
                        activeMediaName = station.name
                        onSelectStation(station)
                        runCatching { invalidate() }
                    }
                    .build()
            )
        }
        return GridTemplate.Builder()
            .setTitle(category)
            .setHeaderAction(Action.BACK)
            .setSingleList(listBuilder.build())
            .build()
    }
}

class AutoDetailScreen(
    carContext: CarContext,
    private val delegate: AutoDashboardScreen,
    private val mode: String
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        return when (mode) {
            AutoDashboardScreen.TAB_WEATHER -> delegate.buildWeatherListTemplate(includeHeader = true)
            AutoDashboardScreen.TAB_RADIO -> delegate.buildRadioCategoryGridTemplate(includeHeader = true)
            AutoDashboardScreen.TAB_TV -> delegate.buildTvGridTemplate(includeHeader = true)
            AutoDashboardScreen.TAB_APPS -> delegate.buildAppsListTemplate(includeHeader = true)
            AutoDashboardScreen.TAB_SPORT -> delegate.buildSpeedPaneTemplate(includeHeader = true, title = "Spor Kokpit")
            else -> delegate.buildSpeedPaneTemplate(includeHeader = true)
        }
    }
}
