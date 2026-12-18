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
import com.example.ai.AiUiState
import com.example.ai.AssistantAction
import com.example.ai.VoiceListenState
import com.example.auto.mirror.AutoAccessibilityService
import com.example.auto.mirror.MirrorPermissionActivity
import com.example.data.local.RoutePinEntity
import com.example.data.radio.RadioRepository
import com.example.data.radio.RadioStation
import com.example.data.tv.TvChannel
import com.example.data.weather.WeatherUiState
import com.example.location.TelemetryState
import com.example.media.AutoMediaLibraryService
import com.example.media.AutoMediaLibraryService.Companion.toMediaItem
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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

    private val mediaListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncMediaStateToSurface()
            throttledInvalidate()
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
            throttledInvalidate()
        }
    }

    init {
        lifecycle.addObserver(this)
        actionsState?.value = this
    }

    override fun onStart(owner: LifecycleOwner) {
        actionsState?.value = this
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
                app.telemetryHolder.state.collect { state ->
                    telemetry = state
                    throttledInvalidate()
                }
            }
            launch {
                app.weatherRepository.weatherState.collect { state ->
                    weatherState = state
                    throttledInvalidate()
                }
            }
            launch {
                app.tvChannelRepository.channels.collect { list ->
                    channels = list
                    throttledInvalidate()
                }
            }
            launch {
                app.radioRepository.stations.collect { list ->
                    radioStations = list
                    if (activeRadioStationId == null) {
                        activeRadioStationId = list.firstOrNull()?.id
                        syncMediaStateToSurface()
                    }
                    throttledInvalidate()
                }
            }
            launch {
                app.weatherRepository.refreshForLocation(
                    telemetry.lastLatitude,
                    telemetry.lastLongitude
                )
            }
            launch {
                delay(4000L)
                if (app.phoneAppsRepository.apps.value.isEmpty()) {
                    app.phoneAppsRepository.refreshInstalledApps()
                }
            }
            launch {
                val prefs = app.userPreferencesRepository.preferences.first()
                val weatherText = (app.weatherRepository.weatherState.value as? WeatherUiState.Success)?.info?.let {
                    "${it.temperatureC}°C ${it.conditionText}"
                } ?: "Hava hazırlanıyor"
                surfaceState?.update {
                    it.copy(
                        headingUp = prefs.mapFollowHeading,
                        welcomeBannerText = "Hoş geldiniz • $weatherText"
                    )
                }
                delay(9000L)
                surfaceState?.update { it.copy(welcomeBannerText = null) }
            }
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        pendingInvalidateJob?.cancel()
        pendingInvalidateJob = null
        collectJob?.cancel()
        collectJob = null
        mediaController?.removeListener(mediaListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }

    private fun syncMediaStateToSurface() {
        val controller = mediaController
        surfaceState?.update { current ->
            current.copy(
                activeRadioStationId = activeRadioStationId ?: radioStations.firstOrNull()?.id,
                isRadioPlaying = controller?.isPlaying == true,
                isRadioBuffering = controller?.playbackState == Player.STATE_BUFFERING
            )
        }
    }

    private fun throttledInvalidate() {
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.CREATED)) return
        val now = System.currentTimeMillis()
        val elapsed = now - lastInvalidationTime
        if (elapsed >= MIN_INVALIDATE_INTERVAL_MS) {
            pendingInvalidateJob?.cancel()
            pendingInvalidateJob = null
            lastInvalidationTime = now
            invalidate()
        } else if (pendingInvalidateJob?.isActive != true) {
            val waitMs = (MIN_INVALIDATE_INTERVAL_MS - elapsed).coerceAtLeast(100L)
            pendingInvalidateJob = lifecycleScope.launch {
                delay(waitMs)
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.CREATED)) {
                    lastInvalidationTime = System.currentTimeMillis()
                    invalidate()
                }
            }
        }
    }

    private fun invalidateSafe() {
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.CREATED)) return
        pendingInvalidateJob?.cancel()
        pendingInvalidateJob = null
        lastInvalidationTime = System.currentTimeMillis()
        invalidate()
    }

    override fun onGetTemplate(): Template {
        return if (carContext.carAppApiLevel >= 2 && surfaceState != null) {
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
        surfaceState?.update { current ->
            if (tabId == TAB_TV) {
                mediaController?.pause()
                val channel = current.tvVideoChannel ?: channels.firstOrNull()
                current.copy(
                    activeTabId = TAB_TV,
                    tvVideoChannel = channel,
                    isTvVideoActive = channel != null,
                    showTvChannelGrid = channel == null
                )
            } else {
                current.copy(
                    activeTabId = tabId,
                    isTvVideoActive = false,
                    showTvChannelGrid = false,
                    isMirrorViewActive = tabId == TAB_APPS && app.screenMirrorHolder.state.value.isMirroring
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

    override fun onSelectRadioStation(station: RadioStation) {
        playRadioStation(station)
    }

    override fun onToggleRadioPlayPause() {
        val controller = mediaController
        if (controller == null) {
            val target = radioStations.firstOrNull { it.id == activeRadioStationId } ?: radioStations.firstOrNull()
            if (target != null) playRadioStation(target)
            return
        }
        if (controller.isPlaying) {
            controller.pause()
            syncMediaStateToSurface()
            invalidateSafe()
        } else if (controller.currentMediaItem != null) {
            controller.play()
            syncMediaStateToSurface()
            invalidateSafe()
        } else {
            val target = radioStations.firstOrNull { it.id == activeRadioStationId } ?: radioStations.firstOrNull()
            if (target != null) playRadioStation(target)
        }
    }

    override fun onStepRadio(step: Int) {
        if (radioStations.isEmpty()) return
        val currentIdx = radioStations.indexOfFirst { it.id == activeRadioStationId }.coerceAtLeast(0)
        val nextIdx = ((currentIdx + step) % radioStations.size + radioStations.size) % radioStations.size
        playRadioStation(radioStations[nextIdx])
    }

    override fun onSelectTvChannel(channel: TvChannel) {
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
            CarToast.makeText(carContext, "$label açılıyor", CarToast.LENGTH_SHORT).show()
        } else {
            CarToast.makeText(carContext, "$label başlatılamadı", CarToast.LENGTH_SHORT).show()
        }
        invalidateSafe()
    }

    override fun onToggleMirrorView(showMirror: Boolean) {
        surfaceState?.update { it.copy(isMirrorViewActive = showMirror) }
    }

    override fun onMirrorTap(normX: Float, normY: Float) {
        val service = AutoAccessibilityService.instance
        if (service == null) {
            CarToast.makeText(
                carContext,
                "Dokunmatik kontrol için telefondan Erişilebilirlik iznini açın.",
                CarToast.LENGTH_SHORT
            ).show()
            return
        }
        service.dispatchNormalizedTap(normX, normY)
    }

    override fun onMirrorSwipe(
        startNormX: Float,
        startNormY: Float,
        endNormX: Float,
        endNormY: Float
    ) {
        AutoAccessibilityService.instance?.dispatchNormalizedSwipe(
            startNormX,
            startNormY,
            endNormX,
            endNormY
        )
    }

    override fun onMirrorGlobalAction(actionType: Int) {
        val service = AutoAccessibilityService.instance
        if (service == null) {
            CarToast.makeText(
                carContext,
                "Erişilebilirlik servisi etkin değil.",
                CarToast.LENGTH_SHORT
            ).show()
            return
        }
        when (actionType) {
            0 -> service.performGlobalBack()
            1 -> service.performGlobalHome()
            else -> service.performGlobalRecents()
        }
    }

    override fun onRequestMirrorPermissionFromAuto() {
        MirrorPermissionActivity.launch(app)
        CarToast.makeText(
            carContext,
            "Telefonda ekran yansıtma iznini onaylayın.",
            CarToast.LENGTH_LONG
        ).show()
    }

    override fun onRefreshPhoneApps() {
        lifecycleScope.launch {
            app.phoneAppsRepository.refreshInstalledApps()
        }
    }

    override fun onSendAiPrompt(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return
        val activeStation = radioStations.firstOrNull { it.id == activeRadioStationId }
            ?: radioStations.firstOrNull()
        lifecycleScope.launch {
            app.aiAssistantStateHolder.submitPrompt(
                rawPrompt = trimmed,
                telemetry = telemetry,
                weatherState = weatherState,
                poiState = app.poiRepository.state.value,
                activeRadioName = activeStation?.name,
                isRadioPlaying = mediaController?.isPlaying == true,
                availableRadioNames = radioStations.map { it.name },
                executeAction = { action, param -> executeAiActionOnAuto(action, param) }
            )
            invalidateSafe()
        }
    }

    override fun onToggleAutoVoiceListen() {
        if (app.voiceChatController.listenState.value is VoiceListenState.Listening) {
            app.voiceChatController.stopListening()
            return
        }
        val hasMic = ContextCompat.checkSelfPermission(
            carContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            CarToast.makeText(
                carContext,
                "Sesli konuşma için önce telefonunuzdan AI Asistan ekranında mikrofon izni verin.",
                CarToast.LENGTH_LONG
            ).show()
            return
        }
        app.aiAssistantStateHolder.stopSpeaking()
        app.voiceChatController.startListening { spoken ->
            onSendAiPrompt(spoken)
        }
    }

    override fun onStopAutoTts() {
        app.aiAssistantStateHolder.stopSpeaking()
    }

    override fun onToggleAutoHandsFree() {
        app.aiAssistantStateHolder.toggleHandsFreeMode()
        val enabled = app.aiAssistantStateHolder.handsFreeMode.value
        CarToast.makeText(
            carContext,
            if (enabled) "Eller serbest sohbet açıldı" else "Eller serbest sohbet kapatıldı",
            CarToast.LENGTH_SHORT
        ).show()
    }

    private fun executeAiActionOnAuto(action: AssistantAction, param: String?): String? {
        return when (action) {
            AssistantAction.NONE -> null
            AssistantAction.PLAY_RADIO -> {
                val query = param?.trim().orEmpty()
                val match = if (query.isNotEmpty()) {
                    radioStations.firstOrNull { it.name.contains(query, ignoreCase = true) }
                        ?: radioStations.firstOrNull { it.category.contains(query, ignoreCase = true) }
                } else {
                    null
                }
                val target = match
                    ?: radioStations.firstOrNull { it.id == activeRadioStationId }
                    ?: radioStations.firstOrNull()
                if (target != null) {
                    playRadioStation(target)
                    "${target.name} çalınıyor"
                } else {
                    null
                }
            }
            AssistantAction.PAUSE_RADIO -> {
                mediaController?.pause()
                syncMediaStateToSurface()
                "Radyo duraklatıldı"
            }
            AssistantAction.NEXT_RADIO -> {
                onStepRadio(1)
                "Sonraki radyo"
            }
            AssistantAction.PREV_RADIO -> {
                onStepRadio(-1)
                "Önceki radyo"
            }
            AssistantAction.START_TRIP -> {
                if (!telemetry.isTracking) {
                    onToggleTrip()
                }
                "Yol kaydı başlatıldı"
            }
            AssistantAction.STOP_TRIP -> {
                if (telemetry.isTracking) {
                    onToggleTrip()
                }
                "Yol kaydı durduruldu"
            }
            AssistantAction.DROP_PIN -> {
                val label = param?.takeIf { it.isNotBlank() } ?: "Mola"
                val category = if (label.contains("radar", ignoreCase = true)) "RADAR" else "BREAK"
                onDropQuickPin(category, label)
                "$label iğnesi bırakıldı"
            }
            AssistantAction.SAVE_PARKED_CAR -> {
                app.telemetryHolder.saveManualParkedCar()
                "Park konumu kaydedildi"
            }
            AssistantAction.OPEN_WEATHER -> {
                onSelectTab(TAB_WEATHER)
                "Hava Durumu açılıyor"
            }
            AssistantAction.OPEN_RADIO -> {
                onSelectTab(TAB_RADIO)
                "Radyo açılıyor"
            }
            AssistantAction.OPEN_TV -> {
                onSelectTab(TAB_TV)
                "Canlı TV açılıyor"
            }
            AssistantAction.OPEN_YOUTUBE, AssistantAction.OPEN_YT_MUSIC -> {
                onSelectTab(TAB_APPS)
                "Medya sekmesi açılıyor"
            }
            AssistantAction.OPEN_POIS,
            AssistantAction.OPEN_GARAGE,
            AssistantAction.OPEN_HUD,
            AssistantAction.OPEN_EMERGENCY -> {
                onSelectTab(TAB_SPEED)
                "Kokpit ekranına dönüldü"
            }
        }
    }

    private fun buildFullScreenNavigationTemplate(): Template {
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

        val actionStrip = ActionStrip.Builder()
            .addAction(speedActionBuilder.build())
            .addAction(radioActionBuilder.build())
            .addAction(tvActionBuilder.build())
            .addAction(weatherActionBuilder.build())
            .build()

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
                mapActionStripBuilder
                    .addAction(
                        Action.Builder()
                            .setIcon(
                                tintedIcon(
                                    if (telemetry.isTracking) R.drawable.ic_car_stop else R.drawable.ic_car_play,
                                    if (telemetry.isTracking) CarColor.RED else CarColor.PRIMARY
                                )
                            )
                            .setOnClickListener { onToggleTrip() }
                            .build()
                    )
                    .addAction(
                        Action.Builder()
                            .setIcon(tintedIcon(R.drawable.ic_car_speed, CarColor.YELLOW))
                            .setOnClickListener { onCycleSpeedLimit() }
                            .build()
                    )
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
                        screenManager.push(AutoDetailScreen(carContext, app, TAB_SPEED))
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
                        screenManager.push(AutoDetailScreen(carContext, app, TAB_WEATHER))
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
                        screenManager.push(AutoDetailScreen(carContext, app, TAB_RADIO))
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
                        screenManager.push(AutoDetailScreen(carContext, app, TAB_TV))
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
                        screenManager.push(AutoDetailScreen(carContext, app, TAB_APPS))
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setImage(tintedIcon(R.drawable.ic_car_radio, CarColor.PRIMARY), Row.IMAGE_TYPE_ICON)
                    .setTitle("Sesli AI Asistan")
                    .addText("Sohbet et veya sesli sürüş komutu ver")
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(AutoDetailScreen(carContext, app, TAB_AI))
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

    internal fun buildAiPaneTemplate(
        includeHeader: Boolean,
        title: String = "Sesli AI Asistan",
        headerAction: Action = Action.BACK
    ): PaneTemplate {
        val lastReply = app.aiAssistantStateHolder.messages.value.lastOrNull { !it.isUser }?.text
            ?: "Sorularınızı sorun veya komut verin."
        val aiState = app.aiAssistantStateHolder.uiState.value
        val statusText = when (aiState) {
            AiUiState.Loading -> "Yanıt hazırlanıyor..."
            is AiUiState.Error -> aiState.message
            AiUiState.Idle -> lastReply
        }
        val paneBuilder = Pane.Builder()
            .addRow(
                Row.Builder()
                    .setImage(tintedIcon(R.drawable.ic_car_radio, CarColor.PRIMARY), Row.IMAGE_TYPE_ICON)
                    .setTitle("YolDostu AI")
                    .addText(statusText)
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("Konuş / Dinle")
                    .setOnClickListener { onToggleAutoVoiceListen() }
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("Hız ve Hava")
                    .setOnClickListener { onSendAiPrompt("Anlık hızım ve hava durumu nasıl?") }
                    .build()
            )

        val builder = PaneTemplate.Builder(paneBuilder.build())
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
            controller.setMediaItem(station.toMediaItem())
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
        private const val MIN_INVALIDATE_INTERVAL_MS = 1200L
        const val TAB_SPEED = "tab_speed"
        const val TAB_WEATHER = "tab_weather"
        const val TAB_RADIO = "tab_radio"
        const val TAB_TV = "tab_tv"
        const val TAB_APPS = "tab_apps"
        const val TAB_AI = "tab_ai"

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
                        invalidate()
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
    private val app: YolDostuApplication,
    private val mode: String
) : Screen(carContext) {
    private val helper = AutoDashboardScreen(carContext, app)

    override fun onGetTemplate(): Template {
        return when (mode) {
            AutoDashboardScreen.TAB_WEATHER -> helper.buildWeatherListTemplate(includeHeader = true)
            AutoDashboardScreen.TAB_RADIO -> helper.buildRadioCategoryGridTemplate(includeHeader = true)
            AutoDashboardScreen.TAB_TV -> helper.buildTvGridTemplate(includeHeader = true)
            AutoDashboardScreen.TAB_APPS -> helper.buildAppsListTemplate(includeHeader = true)
            AutoDashboardScreen.TAB_AI -> helper.buildAiPaneTemplate(includeHeader = true)
            else -> helper.buildSpeedPaneTemplate(includeHeader = true)
        }
    }
}
