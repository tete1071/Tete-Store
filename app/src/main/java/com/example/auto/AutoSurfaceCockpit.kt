package com.example.auto

import android.graphics.Rect
import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.YolDostuApplication
import com.example.auto.mirror.InstalledAppEntry
import com.example.auto.mirror.MirrorState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.WbCloudy
import com.example.data.local.AutoHomeLayout
import com.example.data.local.AutoRightPanelMode
import com.example.data.local.AutoWallpaperStyle
import com.example.data.local.CarBrandBadge
import com.example.data.local.CockpitThemePreset
import com.example.data.local.EqualizerPreset
import com.example.data.local.MapTileStyle
import com.example.data.local.RoutePinEntity
import com.example.data.local.SpeedometerStyle
import com.example.data.local.UserPreferences
import com.example.data.poi.NearbyPoi
import com.example.data.poi.PoiUiState
import com.example.data.radio.RadioCountry
import com.example.data.radio.RadioStation
import com.example.data.radio.countryFlag
import com.example.data.radio.countryFlagFor
import com.example.data.radio.countryWithFlag
import com.example.data.tv.TvChannel
import com.example.data.weather.WeatherUiState
import com.example.location.TelemetryState
import com.example.auto.voice.AutoVoiceUiState
import com.example.media.ActiveMediaTarget
import com.example.media.AutoWebMediaBridge
import com.example.media.WebMediaState
import com.example.data.navigation.InAppNavigationState
import com.example.ui.components.RadioCountryRowCard
import com.example.ui.components.RadioEmblemHero
import com.example.ui.components.RadioStationDirectoryCard
import com.example.ui.components.RoutePathCanvas
import com.example.ui.components.SpeedometerGauge
import com.example.ui.components.TrafficTileCache
import com.example.ui.components.formatStationCount
import com.example.ui.theme.BronzeObsidianBg
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class AutoRightPanelContent {
    DEFAULT,
    MAP,
    YOUTUBE,
    YT_MUSIC
}

data class AutoSurfaceState(
    val activeTabId: String = AutoDashboardScreen.TAB_SPEED,
    val visibleArea: Rect? = null,
    val surfaceWidth: Int = 0,
    val surfaceHeight: Int = 0,
    val activeRadioStationId: String? = null,
    val isRadioPlaying: Boolean = false,
    val isRadioBuffering: Boolean = false,
    val tvVideoChannel: TvChannel? = null,
    val isTvVideoActive: Boolean = false,
    val showTvChannelGrid: Boolean = false,
    val isPanMode: Boolean = false,
    val isMapFullscreen: Boolean = false,
    val headingUp: Boolean = true,
    val welcomeBannerText: String? = null,
    val isMirrorViewActive: Boolean = false,
    val rightPanelOverride: AutoRightPanelContent = AutoRightPanelContent.DEFAULT,
    val expandBrowserOnAppsOpen: Boolean = false,
    val pipMode: AutoPipMode = AutoPipMode.NONE,
    val showStyleDialog: Boolean = false,
    val showEmergencyOverlay: Boolean = false,
    val showNavigationSearch: Boolean = false,
    val showMainMenu: Boolean = false,
    val voiceUiState: AutoVoiceUiState = AutoVoiceUiState(),
    val pendingBrowserSearch: PendingBrowserSearch? = null,
    val showBrandSplash: Boolean = false,
    val brandSplashWeatherText: String = "Hazırlanıyor",
    val surfaceFailed: Boolean = false
)

interface AutoSurfaceActions {
    fun onSelectTab(tabId: String)
    fun onToggleTrip()
    fun onResetTrip()
    fun onCycleSpeedLimit()
    fun onSelectRadioStation(station: RadioStation)
    fun onSelectRadioStationWithQueue(station: RadioStation, queue: List<RadioStation>)
    fun onSelectRadioCountry(country: RadioCountry)
    fun onBackToRadioCountries()
    fun onLoadMoreRadioStations()
    fun onRefreshRadioCountries()
    fun onToggleRadioFavorite(station: RadioStation)
    fun onToggleRadioPlayPause()
    fun onStepRadio(step: Int)
    fun onSelectTvChannel(channel: TvChannel)
    fun onStepTvChannel(step: Int)
    fun onToggleTvChannelGrid()
    fun onStopTvVideo()
    fun onRefreshWeather()
    fun onToggleMapFullscreen()
    fun onToggleHeadingUp()
    fun onDropQuickPin(category: String, label: String)
    fun onDismissWelcomeBanner()
    fun onLaunchPhoneApp(packageName: String, label: String)
    fun onToggleMirrorView(showMirror: Boolean)
    fun onMirrorTap(normX: Float, normY: Float)
    fun onMirrorSwipe(startNormX: Float, startNormY: Float, endNormX: Float, endNormY: Float)
    fun onMirrorGlobalAction(actionType: Int)
    fun onRequestMirrorPermissionFromAuto()
    fun onRefreshPhoneApps()
    fun onSetEqualizerPreset(preset: EqualizerPreset)
    fun onSetThemePreset(preset: CockpitThemePreset)
    fun onSetWallpaperStyle(style: AutoWallpaperStyle)
    fun onSetCarBrandBadge(badge: CarBrandBadge)
    fun onToggleCinemaNightMode()
    fun onToggleAmbientEdgeGlow()
    fun onToggleStyleDialog(show: Boolean)
    fun onTriggerVoiceAssistant()
    fun onCancelVoiceAssistant()
    fun onToggleEmergencyOverlay(show: Boolean)
    fun onToggleNavigationSearch(show: Boolean)
    fun onToggleMainMenu(show: Boolean)
    fun onToggleTrafficLayer()
    fun onCycleMapTileStyle()
    fun onCancelNavigationRoute()
    fun onSetRightPanelContent(content: AutoRightPanelContent)
    fun onSetAutoRightPanelMode(mode: AutoRightPanelMode)
    fun onSetAutoHomeLayout(layout: AutoHomeLayout)
    fun onSetSpeedometerStyle(style: SpeedometerStyle)
    fun onToggleAutoHideCockpitChrome()
    fun onOpenBrowserFullscreen(isMusic: Boolean)
    fun onSetPipMode(mode: AutoPipMode)
    fun onArmLaunchTimer()
    fun onResetLaunchTimer()
    fun onResetPeakG()
    fun onDismissBrandSplash()
    fun onStartNavigationToPoi(poi: com.example.data.poi.NearbyPoi) {}
    fun onSaveParkedCar() {}
    fun onRefreshPois(force: Boolean = false) {}
    fun onConnectObd() {}
    fun onDisconnectObd() {}
    fun onReadObdDtcs() {}
    fun onExplainObdDtcs() {}
    fun onToggleObdShiftMode() {}
    fun onDismissObdAlert() {}
}

@Composable
fun AutoSurfaceCockpit(
    app: YolDostuApplication,
    surfaceState: AutoSurfaceState,
    actions: AutoSurfaceActions?,
    scrollEvents: SharedFlow<Float>? = null
) {
    val telemetry by app.telemetryHolder.state.collectAsStateWithLifecycle()
    val weatherState by app.weatherRepository.weatherState.collectAsStateWithLifecycle()
    val userPrefs by app.userPreferencesRepository.preferences.collectAsStateWithLifecycle(initialValue = UserPreferences())
    val poiState by app.poiRepository.state.collectAsStateWithLifecycle()
    val pins by app.garageRepository.allPins.collectAsStateWithLifecycle(initialValue = emptyList())
    val radioStations by app.radioRepository.stations.collectAsStateWithLifecycle(
        initialValue = app.radioRepository.builtInStations
    )
    val radioCountries by app.radioRepository.countries.collectAsStateWithLifecycle()
    val isLoadingRadioCountries by app.radioRepository.isLoadingCountries.collectAsStateWithLifecycle()
    val radioCountriesError by app.radioRepository.countriesError.collectAsStateWithLifecycle()
    val selectedRadioCountry by app.radioRepository.selectedCountry.collectAsStateWithLifecycle()
    val directoryRadioStations by app.radioRepository.directoryStations.collectAsStateWithLifecycle()
    val isLoadingDirectoryStations by app.radioRepository.isLoadingDirectoryStations.collectAsStateWithLifecycle()
    val hasMoreDirectoryStations by app.radioRepository.hasMoreDirectoryStations.collectAsStateWithLifecycle()
    val directoryStationsError by app.radioRepository.directoryStationsError.collectAsStateWithLifecycle()
    val radioPlaybackQueue by app.radioRepository.playbackQueue.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        app.radioRepository.loadCountries(force = false)
    }
    val resolveActiveRadioStation: (String?) -> RadioStation? = { id ->
        if (id != null) {
            directoryRadioStations.firstOrNull { it.id == id }
                ?: radioPlaybackQueue.firstOrNull { it.id == id }
                ?: radioStations.firstOrNull { it.id == id }
                ?: radioStations.firstOrNull()
        } else {
            radioStations.firstOrNull()
        }
    }
    val tvChannels by app.tvChannelRepository.channels.collectAsStateWithLifecycle(
        initialValue = app.tvChannelRepository.builtInChannels
    )
    val motionState by app.motionSensorTracker.state.collectAsStateWithLifecycle()
    val speedHistory by app.telemetryHolder.speedHistory.collectAsStateWithLifecycle()
    val currentG = kotlin.math.hypot(motionState.lateralG, motionState.longitudinalG)
    val pois = (poiState as? PoiUiState.Success)?.items.orEmpty()
    val accents = LocalCockpitAccents.current
    val density = LocalDensity.current
    val browserSlotController = remember { AutoBrowserSlotController() }
    var isHtmlVideoFullscreen by remember { mutableStateOf(false) }
    val webMediaState by AutoWebMediaBridge.state.collectAsStateWithLifecycle()
    val navState by app.navigationManager.state.collectAsStateWithLifecycle()
    val obdState by app.obdManager.state.collectAsStateWithLifecycle()
    val trafficStatus by TrafficTileCache.status.collectAsStateWithLifecycle()

    val isFullScreenTvOrMap = (surfaceState.activeTabId == AutoDashboardScreen.TAB_TV &&
        surfaceState.isTvVideoActive &&
        !surfaceState.showTvChannelGrid &&
        surfaceState.tvVideoChannel != null) || surfaceState.isMapFullscreen
    val isBrowserFullscreen = surfaceState.activeTabId == AutoDashboardScreen.TAB_APPS &&
        surfaceState.expandBrowserOnAppsOpen
    val isWebPanelActive = (surfaceState.activeTabId == AutoDashboardScreen.TAB_SPEED &&
        userPrefs.autoHomeLayout == AutoHomeLayout.MEDIA_FIRST &&
        (surfaceState.rightPanelOverride == AutoRightPanelContent.YOUTUBE ||
            surfaceState.rightPanelOverride == AutoRightPanelContent.YT_MUSIC ||
            (surfaceState.rightPanelOverride == AutoRightPanelContent.DEFAULT &&
                (userPrefs.autoRightPanelMode == AutoRightPanelMode.YOUTUBE ||
                    userPrefs.autoRightPanelMode == AutoRightPanelMode.YT_MUSIC)))) ||
        surfaceState.activeTabId == AutoDashboardScreen.TAB_APPS
    val isFullScreenMapOverlay = surfaceState.activeTabId == AutoDashboardScreen.TAB_SPEED &&
        userPrefs.autoHomeLayout == AutoHomeLayout.MAP_OVERLAY
    val isFullScreenChrome = isFullScreenTvOrMap || isBrowserFullscreen || isHtmlVideoFullscreen || isFullScreenMapOverlay

    val anyBlockingOverlay = isFullScreenTvOrMap ||
        surfaceState.showStyleDialog ||
        surfaceState.showBrandSplash ||
        surfaceState.showEmergencyOverlay ||
        surfaceState.showNavigationSearch ||
        surfaceState.showMainMenu ||
        surfaceState.voiceUiState.isVisible

    var isChromeAutoHidden by remember { mutableStateOf(false) }
    var lastInteractionTick by remember { mutableIntStateOf(0) }
    val canAutoHideChrome = surfaceState.activeTabId == AutoDashboardScreen.TAB_SPEED &&
        !isFullScreenChrome &&
        userPrefs.autoHideCockpitChrome &&
        !anyBlockingOverlay

    LaunchedEffect(lastInteractionTick, canAutoHideChrome) {
        if (canAutoHideChrome) {
            delay(6_000L)
            isChromeAutoHidden = true
        } else {
            isChromeAutoHidden = false
        }
    }
    val isCalmHidden = canAutoHideChrome && isChromeAutoHidden

    val rect = surfaceState.visibleArea
    val hasValidRect = rect != null &&
        rect.width() > 40 &&
        rect.height() > 40 &&
        surfaceState.surfaceWidth > 0 &&
        surfaceState.surfaceHeight > 0

    // Keep padding minimal and responsive so there's never a forced side block;
    // when ActionStrip or cockpit chrome auto-hides, the cockpit expands smoothly edge-to-edge.
    val targetTop = when {
        isFullScreenChrome -> 0.dp
        isCalmHidden -> 4.dp
        hasValidRect && rect != null -> with(density) { (rect.top - 4).coerceIn(0, 120).toDp() }.coerceAtLeast(8.dp)
        else -> 10.dp
    }
    val targetBottom = when {
        isFullScreenChrome -> 0.dp
        isCalmHidden -> 4.dp
        else -> 10.dp
    }
    val targetHorizontal = when {
        isFullScreenChrome -> 0.dp
        isCalmHidden -> 6.dp
        else -> 12.dp
    }

    val padTop by animateDpAsState(targetValue = targetTop, animationSpec = tween(320), label = "autoPadTop")
    val padBottom by animateDpAsState(targetValue = targetBottom, animationSpec = tween(320), label = "autoPadBottom")
    val padHorizontal by animateDpAsState(targetValue = targetHorizontal, animationSpec = tween(320), label = "autoPadHorizontal")

    CompositionLocalProvider(LocalAutoBrowserSlotController provides browserSlotController) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BronzeObsidianBg)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.any { it.pressed }) {
                                lastInteractionTick++
                                isChromeAutoHidden = false
                            }
                        }
                    }
                }
                .onGloballyPositioned { coords ->
                    browserSlotController.rootOriginInRoot = coords.positionInRoot()
                }
        ) {
            if (!isFullScreenChrome) {
                val weatherConditionText = (weatherState as? WeatherUiState.Success)?.info?.conditionText.orEmpty()
                AutoWallpaperBackground(
                    style = userPrefs.autoWallpaperStyle,
                    cinemaNightMode = userPrefs.cinemaNightMode,
                    weatherCondition = weatherConditionText,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Fill the empty top-left band next to Android Auto's system ActionStrip (hidden when WebView / Tile Launcher is active to avoid overlap)
            if (!isFullScreenChrome && !isWebPanelActive && userPrefs.autoHomeLayout != AutoHomeLayout.TILE_LAUNCHER && hasValidRect && rect != null && rect.top >= 40) {
                val topStripHeight = with(density) { (rect.top - 10).coerceIn(32, 46).toDp() }
                AnimatedVisibility(
                    visible = !isCalmHidden,
                    enter = fadeIn(tween(220)),
                    exit = fadeOut(tween(420)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .padding(start = 12.dp, top = 5.dp, end = 248.dp)
                ) {
                    AutoTopGlassStatusStrip(
                        badge = userPrefs.carBrandBadge,
                        modelLabel = userPrefs.carModelLabel,
                        licensePlate = userPrefs.licensePlate,
                        weatherState = weatherState,
                        isAutoSpeed = telemetry.carHardwareSpeedKmh != null,
                        isRadioPlaying = surfaceState.isRadioPlaying,
                        webMediaState = webMediaState,
                        activeLayout = userPrefs.autoHomeLayout,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(topStripHeight)
                    )
                }
            }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = padHorizontal,
                    top = padTop,
                    end = padHorizontal,
                    bottom = padBottom
                )
        ) {
            if (surfaceState.isMapFullscreen) {
                AutoSurfaceFullscreenMapView(
                    telemetry = telemetry,
                    tileStyle = userPrefs.mapTileStyle,
                    headingUp = surfaceState.headingUp,
                    pois = pois,
                    pins = pins,
                    navState = navState,
                    trafficEnabled = userPrefs.trafficLayerEnabled,
                    tomtomApiKey = userPrefs.tomtomApiKey,
                    actions = actions,
                    modifier = Modifier.fillMaxSize()
                )
            } else {

            when (surfaceState.activeTabId) {
                AutoDashboardScreen.TAB_SPORT -> {
                    val launchState by app.telemetryHolder.launchTimer.state.collectAsStateWithLifecycle()
                    AutoSportCockpitView(
                        speedKmh = telemetry.currentSpeedKmh,
                        motion = motionState,
                        launchState = launchState,
                        activeTheme = userPrefs.themePreset,
                        speedHistory = speedHistory,
                        onArmLaunch = { actions?.onArmLaunchTimer() },
                        onResetLaunch = { actions?.onResetLaunchTimer() },
                        onResetPeakG = { actions?.onResetPeakG() },
                        onSelectTheme = { actions?.onSetThemePreset(it) },
                        onBackToSpeed = { actions?.onSelectTab(AutoDashboardScreen.TAB_SPEED) },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                AutoDashboardScreen.TAB_OBD -> {
                    AutoObdCockpitView(
                        obdState = obdState,
                        onConnect = { actions?.onConnectObd() },
                        onDisconnect = { actions?.onDisconnectObd() },
                        onReadDtcs = { actions?.onReadObdDtcs() },
                        onExplainDtcs = { actions?.onExplainObdDtcs() },
                        onToggleShiftMode = { actions?.onToggleObdShiftMode() },
                        onNavigateToSuggestedPoi = {
                            obdState.suggestedPoi?.let { poi ->
                                actions?.onStartNavigationToPoi(poi)
                                actions?.onSelectTab(AutoDashboardScreen.TAB_SPEED)
                            }
                        },
                        onBack = { actions?.onSelectTab(AutoDashboardScreen.TAB_SPEED) },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                AutoDashboardScreen.TAB_TV -> {
                    val activeChannel = surfaceState.tvVideoChannel ?: tvChannels.firstOrNull()
                    if (surfaceState.isTvVideoActive && !surfaceState.showTvChannelGrid && activeChannel != null) {
                        AutoSurfaceTvPlayer(
                            channel = activeChannel,
                            channels = tvChannels,
                            speedKmh = telemetry.currentSpeedKmh,
                            actions = actions,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        AutoSurfaceTvChannelGrid(
                            channels = tvChannels,
                            activeChannelId = activeChannel?.id,
                            isTvVideoActive = surfaceState.isTvVideoActive,
                            scrollEvents = scrollEvents,
                            actions = actions,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                AutoDashboardScreen.TAB_RADIO -> {
                    AutoSurfaceRadioPlayer(
                        stations = radioStations,
                        countries = radioCountries,
                        isLoadingCountries = isLoadingRadioCountries,
                        countriesError = radioCountriesError,
                        selectedCountry = selectedRadioCountry,
                        directoryStations = directoryRadioStations,
                        isLoadingDirectoryStations = isLoadingDirectoryStations,
                        hasMoreDirectoryStations = hasMoreDirectoryStations,
                        directoryStationsError = directoryStationsError,
                        playbackQueue = radioPlaybackQueue,
                        activeStationId = surfaceState.activeRadioStationId,
                        isPlaying = surfaceState.isRadioPlaying,
                        isBuffering = surfaceState.isRadioBuffering,
                        eqPreset = userPrefs.equalizerPreset,
                        scrollEvents = scrollEvents,
                        actions = actions,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                AutoDashboardScreen.TAB_WEATHER -> {
                    AutoSurfaceWeatherView(
                        weatherState = weatherState,
                        actions = actions,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                AutoDashboardScreen.TAB_APPS -> {
                    val mirrorState by app.screenMirrorHolder.state.collectAsStateWithLifecycle()
                    val phoneApps by app.phoneAppsRepository.apps.collectAsStateWithLifecycle()
                    AutoSurfacePhoneAppsView(
                        mirrorState = mirrorState,
                        phoneApps = phoneApps,
                        speedKmh = telemetry.currentSpeedKmh,
                        scrollEvents = scrollEvents,
                        isAccessibilityReady = false,
                        preferMirrorView = surfaceState.isMirrorViewActive,
                        autoRightPanelMode = userPrefs.autoRightPanelMode,
                        preferredRightPanel = surfaceState.rightPanelOverride,
                        openBrowserInitially = surfaceState.expandBrowserOnAppsOpen,
                        actions = actions,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                else -> {
                    val activeStation = resolveActiveRadioStation(surfaceState.activeRadioStationId)
                    when (userPrefs.autoHomeLayout) {
                        AutoHomeLayout.MEDIA_FIRST -> {
                            AutoMediaFirstHomeLayout(
                                telemetry = telemetry,
                                weatherState = weatherState,
                                radioStations = radioStations,
                                activeStation = activeStation,
                                isRadioPlaying = surfaceState.isRadioPlaying,
                                tileStyle = userPrefs.mapTileStyle,
                                headingUp = surfaceState.headingUp,
                                activeTheme = userPrefs.themePreset,
                                activeLayout = userPrefs.autoHomeLayout,
                                carBrandBadge = userPrefs.carBrandBadge,
                                licensePlate = userPrefs.licensePlate,
                                rightPanelOverride = surfaceState.rightPanelOverride,
                                scrollEvents = scrollEvents,
                                pois = pois,
                                pins = pins,
                                navState = navState,
                                trafficEnabled = userPrefs.trafficLayerEnabled,
                                tomtomApiKey = userPrefs.tomtomApiKey,
                                actions = actions,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        AutoHomeLayout.TILE_LAUNCHER -> {
                            val phoneApps by app.phoneAppsRepository.apps.collectAsStateWithLifecycle()
                            AutoTileLauncherHomeLayout(
                                telemetry = telemetry,
                                weatherState = weatherState,
                                activeStation = activeStation,
                                isRadioPlaying = surfaceState.isRadioPlaying,
                                tvChannelCount = tvChannels.size,
                                phoneAppCount = phoneApps.size,
                                activeTheme = userPrefs.themePreset,
                                activeLayout = userPrefs.autoHomeLayout,
                                carBrandBadge = userPrefs.carBrandBadge,
                                carModelLabel = userPrefs.carModelLabel,
                                licensePlate = userPrefs.licensePlate,
                                actions = actions,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        AutoHomeLayout.MINIMAL_CLUSTER -> {
                            AutoMinimalClusterHomeLayout(
                                telemetry = telemetry,
                                weatherState = weatherState,
                                activeStation = activeStation,
                                isRadioPlaying = surfaceState.isRadioPlaying,
                                activeTheme = userPrefs.themePreset,
                                activeLayout = userPrefs.autoHomeLayout,
                                speedometerStyle = userPrefs.speedometerStyle,
                                isChromeAutoHidden = isCalmHidden,
                                carBrandBadge = userPrefs.carBrandBadge,
                                carModelLabel = userPrefs.carModelLabel,
                                licensePlate = userPrefs.licensePlate,
                                actions = actions,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        AutoHomeLayout.CLASSIC_SPLIT -> {
                            AutoSurfaceSpeedCockpit(
                                telemetry = telemetry,
                                weatherState = weatherState,
                                activeStation = activeStation,
                                isRadioPlaying = surfaceState.isRadioPlaying,
                                tileStyle = userPrefs.mapTileStyle,
                                headingUp = surfaceState.headingUp,
                                welcomeBannerText = surfaceState.welcomeBannerText,
                                carBrandBadge = userPrefs.carBrandBadge,
                                carModelLabel = userPrefs.carModelLabel,
                                licensePlate = userPrefs.licensePlate,
                                cinemaNightMode = userPrefs.cinemaNightMode,
                                pipMode = surfaceState.pipMode,
                                activeTheme = userPrefs.themePreset,
                                activeLayout = userPrefs.autoHomeLayout,
                                speedometerStyle = userPrefs.speedometerStyle,
                                isChromeAutoHidden = isCalmHidden,
                                rightPanelMode = userPrefs.autoRightPanelMode,
                                rightPanelOverride = surfaceState.rightPanelOverride,
                                scrollEvents = scrollEvents,
                                pois = pois,
                                pins = pins,
                                navState = navState,
                                trafficEnabled = userPrefs.trafficLayerEnabled,
                                tomtomApiKey = userPrefs.tomtomApiKey,
                                actions = actions,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        AutoHomeLayout.MAP_OVERLAY -> {
                            AutoMapOverlayHomeLayout(
                                telemetry = telemetry,
                                activeStation = activeStation,
                                isRadioPlaying = surfaceState.isRadioPlaying,
                                webMediaState = webMediaState,
                                tileStyle = userPrefs.mapTileStyle,
                                headingUp = surfaceState.headingUp,
                                pois = pois,
                                pins = pins,
                                navState = navState,
                                trafficEnabled = userPrefs.trafficLayerEnabled,
                                tomtomApiKey = userPrefs.tomtomApiKey,
                                cinemaNightMode = userPrefs.cinemaNightMode,
                                actions = actions,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
            } // end else (!isMapFullscreen)

            if (surfaceState.pipMode != AutoPipMode.NONE &&
                !surfaceState.isMapFullscreen &&
                surfaceState.activeTabId == AutoDashboardScreen.TAB_SPEED
            ) {
                val activeStation = resolveActiveRadioStation(surfaceState.activeRadioStationId)
                val activeChannel = surfaceState.tvVideoChannel ?: tvChannels.firstOrNull()
                AutoSplitPipOverlay(
                    pipMode = surfaceState.pipMode,
                    activeStation = activeStation,
                    isRadioPlaying = surfaceState.isRadioPlaying,
                    isRadioBuffering = surfaceState.isRadioBuffering,
                    eqPreset = userPrefs.equalizerPreset,
                    activeChannel = activeChannel,
                    onToggleRadioPlayPause = { actions?.onToggleRadioPlayPause() },
                    onStepRadio = { actions?.onStepRadio(it) },
                    onExpand = {
                        val targetTab = if (surfaceState.pipMode == AutoPipMode.TV) {
                            AutoDashboardScreen.TAB_TV
                        } else {
                            AutoDashboardScreen.TAB_RADIO
                        }
                        actions?.onSetPipMode(AutoPipMode.NONE)
                        actions?.onSelectTab(targetTab)
                    },
                    onClose = { actions?.onSetPipMode(AutoPipMode.NONE) },
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 6.dp, bottom = 58.dp)
                )
            }
        }

        // Single persistent WebView overlay: stays alive across all tabs/layouts so YT Music never cuts off!
        AutoPersistentBrowserOverlay(
            controller = browserSlotController,
            speedKmh = telemetry.currentSpeedKmh,
            scrollEvents = scrollEvents,
            pendingSearch = surfaceState.pendingBrowserSearch,
            forceParked = anyBlockingOverlay,
            onHtmlFullscreenChanged = { isHtmlVideoFullscreen = it },
            onVoiceSearch = { actions?.onTriggerVoiceAssistant() }
        )

        // Compact background now-playing bar when YT / YT Music continues playing on another screen
        val showBgWebBar = webMediaState.target == ActiveMediaTarget.WEB_BROWSER &&
            webMediaState.hasLoadedSession &&
            !browserSlotController.isSlotVisible &&
            !anyBlockingOverlay &&
            !isFullScreenChrome &&
            (webMediaState.isPlaying || webMediaState.title.isNotBlank())
        if (showBgWebBar) {
            AutoBackgroundWebMediaBar(
                webState = webMediaState,
                onOpenBrowser = { isMusic ->
                    actions?.onSetRightPanelContent(
                        if (isMusic) AutoRightPanelContent.YT_MUSIC else AutoRightPanelContent.YOUTUBE
                    )
                    actions?.onSelectTab(AutoDashboardScreen.TAB_SPEED)
                },
                onStop = { AutoWebMediaBridge.stopAndHandOffToRadio() },
                modifier = Modifier
                    .align(
                        if (surfaceState.pipMode != AutoPipMode.NONE && surfaceState.activeTabId == AutoDashboardScreen.TAB_SPEED) {
                            Alignment.BottomEnd
                        } else {
                            Alignment.BottomCenter
                        }
                    )
                    .padding(start = 14.dp, end = 72.dp, bottom = 64.dp)
                    .widthIn(max = 460.dp)
            )
        }

        if (userPrefs.ambientEdgeGlowEnabled && !isFullScreenChrome) {
            AutoAmbientEdgeGlow(
                speedKmh = telemetry.currentSpeedKmh,
                speedLimitKmh = telemetry.speedLimitKmh,
                currentG = currentG,
                cinemaNightMode = userPrefs.cinemaNightMode,
                modifier = Modifier.fillMaxSize()
            )
        }

        obdState.activeAlert?.let { alert ->
            AutoObdAlertBanner(
                alert = alert,
                onDismiss = { actions?.onDismissObdAlert() },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
                    .widthIn(max = 560.dp)
            )
        }

        if (surfaceState.showStyleDialog) {
            AutoStyleCustomizerDialog(
                activeTheme = userPrefs.themePreset,
                activeWallpaper = userPrefs.autoWallpaperStyle,
                activeBrand = userPrefs.carBrandBadge,
                licensePlate = userPrefs.licensePlate,
                cinemaNightMode = userPrefs.cinemaNightMode,
                ambientEdgeGlowEnabled = userPrefs.ambientEdgeGlowEnabled,
                autoHideCockpitChrome = userPrefs.autoHideCockpitChrome,
                activeRightPanelMode = userPrefs.autoRightPanelMode,
                activeHomeLayout = userPrefs.autoHomeLayout,
                activeSpeedometerStyle = userPrefs.speedometerStyle,
                onSelectTheme = { actions?.onSetThemePreset(it) },
                onSelectWallpaper = { actions?.onSetWallpaperStyle(it) },
                onSelectBrand = { actions?.onSetCarBrandBadge(it) },
                onSelectRightPanelMode = { actions?.onSetAutoRightPanelMode(it) },
                onSelectHomeLayout = { actions?.onSetAutoHomeLayout(it) },
                onSelectSpeedometerStyle = { actions?.onSetSpeedometerStyle(it) },
                onToggleAutoHideCockpitChrome = { actions?.onToggleAutoHideCockpitChrome() },
                onToggleCinemaNightMode = { actions?.onToggleCinemaNightMode() },
                onToggleAmbientEdgeGlow = { actions?.onToggleAmbientEdgeGlow() },
                onDismiss = { actions?.onToggleStyleDialog(false) },
                modifier = Modifier.fillMaxSize()
            )
        }

        AutoVoiceAssistantOverlay(
            voiceState = surfaceState.voiceUiState,
            onDismiss = { actions?.onCancelVoiceAssistant() },
            onRetry = { actions?.onTriggerVoiceAssistant() },
            modifier = Modifier.fillMaxSize()
        )

        AutoEmergencyOverlay(
            visible = surfaceState.showEmergencyOverlay,
            telemetry = telemetry,
            poiState = poiState,
            carModelLabel = userPrefs.carModelLabel,
            licensePlate = userPrefs.licensePlate,
            onDismiss = { actions?.onToggleEmergencyOverlay(false) },
            modifier = Modifier.fillMaxSize()
        )

        AutoNavigationSearchOverlay(
            visible = surfaceState.showNavigationSearch,
            navState = navState,
            trafficStatus = trafficStatus,
            trafficEnabled = userPrefs.trafficLayerEnabled,
            hasTomTomKey = userPrefs.tomtomApiKey.isNotBlank(),
            homePlace = userPrefs.homePlace,
            workPlace = userPrefs.workPlace,
            pois = pois,
            onSearch = { app.navigationManager.search(it) },
            onSelectResult = { res ->
                app.navigationManager.startRouteTo(res)
                actions?.onToggleNavigationSearch(false)
                actions?.onSetRightPanelContent(AutoRightPanelContent.MAP)
                actions?.onSelectTab(AutoDashboardScreen.TAB_SPEED)
                if (!surfaceState.isMapFullscreen) actions?.onToggleMapFullscreen()
            },
            onSelectSavedPlace = { place, label ->
                val sLat = telemetry.lastLatitude
                val sLon = telemetry.lastLongitude
                if (sLat != null && sLon != null) {
                    app.navigationManager.startRouteToCoords(sLat, sLon, place.latitude, place.longitude, label)
                    actions?.onToggleNavigationSearch(false)
                    actions?.onSetRightPanelContent(AutoRightPanelContent.MAP)
                    actions?.onSelectTab(AutoDashboardScreen.TAB_SPEED)
                    if (!surfaceState.isMapFullscreen) actions?.onToggleMapFullscreen()
                }
            },
            onToggleTraffic = { actions?.onToggleTrafficLayer() },
            onVoiceDestination = {
                actions?.onToggleNavigationSearch(false)
                actions?.onTriggerVoiceAssistant()
            },
            onCancelRoute = { actions?.onCancelNavigationRoute() },
            onDismiss = { actions?.onToggleNavigationSearch(false) },
            modifier = Modifier.fillMaxSize()
        )

        AutoMainMenuOverlay(
            visible = surfaceState.showMainMenu,
            userPrefs = userPrefs,
            telemetry = telemetry,
            weatherState = weatherState,
            activeStation = resolveActiveRadioStation(surfaceState.activeRadioStationId),
            isRadioPlaying = surfaceState.isRadioPlaying,
            headingUp = surfaceState.headingUp,
            pipMode = surfaceState.pipMode,
            navState = navState,
            trafficStatus = trafficStatus,
            actions = actions,
            onDismiss = { actions?.onToggleMainMenu(false) },
            modifier = Modifier.fillMaxSize()
        )

        AutoBrandWelcomeSplash(
            visible = surfaceState.showBrandSplash,
            badge = userPrefs.carBrandBadge,
            modelLabel = userPrefs.carModelLabel,
            licensePlate = userPrefs.licensePlate,
            weatherText = surfaceState.brandSplashWeatherText,
            onDismiss = { actions?.onDismissBrandSplash() },
            modifier = Modifier.fillMaxSize()
        )
    }
    } // end CompositionLocalProvider
}

@Composable
private fun AutoSurfaceFullscreenMapView(
    telemetry: TelemetryState,
    tileStyle: MapTileStyle,
    headingUp: Boolean,
    pois: List<NearbyPoi>,
    pins: List<RoutePinEntity>,
    navState: InAppNavigationState,
    trafficEnabled: Boolean,
    tomtomApiKey: String,
    actions: AutoSurfaceActions?,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val speed = telemetry.currentSpeedKmh.roundToInt()
    val isOver = telemetry.speedLimitKmh > 0 && speed > telemetry.speedLimitKmh
    val hasTrafficKey = tomtomApiKey.isNotBlank()

    Box(modifier = modifier.background(Color.Black)) {
        RoutePathCanvas(
            points = telemetry.livePoints,
            tileStyle = tileStyle,
            interactive = true,
            speedLimitKmh = telemetry.speedLimitKmh,
            currentLat = telemetry.lastLatitude,
            currentLon = telemetry.lastLongitude,
            bearingDegrees = telemetry.bearingDegrees,
            headingUp = headingUp,
            onToggleHeadingUp = { actions?.onToggleHeadingUp() },
            onToggleFullscreen = { actions?.onToggleMapFullscreen() },
            isFullscreen = true,
            pois = pois,
            routePins = pins,
            navigationRoute = navState.activeRoute?.points.orEmpty(),
            showTrafficLayer = trafficEnabled,
            tomtomApiKey = tomtomApiKey,
            modifier = Modifier.fillMaxSize()
        )

        if (navState.activeRoute != null) {
            AutoTurnGuidanceBanner(
                navState = navState,
                compact = false,
                onCancelRoute = { actions?.onCancelNavigationRoute() },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(start = 150.dp, end = 120.dp, top = 46.dp)
                    .widthIn(max = 560.dp)
            )
        }

        Surface(
            color = Color.Black.copy(alpha = 0.78f),
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp, top = 52.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$speed km/s",
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Black,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isOver) accents.coral else accents.cyan
                )
                if (telemetry.speedLimitKmh > 0) {
                    Text(
                        text = "LİMİT ${telemetry.speedLimitKmh}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isOver) accents.coral else accents.amber
                    )
                }
            }
        }

        Surface(
            color = Color.Black.copy(alpha = 0.82f),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { actions?.onToggleNavigationSearch(true) },
                    colors = ButtonDefaults.buttonColors(containerColor = accents.cyan, contentColor = Color(0xFF042229)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("auto_map_search_button")
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Adres Ara", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { actions?.onToggleTrafficLayer() },
                    border = BorderStroke(1.dp, if (trafficEnabled && hasTrafficKey) accents.emerald else accents.cardBorder),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("auto_map_traffic_button")
                ) {
                    Icon(
                        Icons.Rounded.Traffic,
                        contentDescription = null,
                        tint = if (trafficEnabled && hasTrafficKey) accents.emerald else Color.White
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Trafik",
                        color = if (trafficEnabled && hasTrafficKey) accents.emerald else Color.White
                    )
                }
                OutlinedButton(
                    onClick = { actions?.onCycleMapTileStyle() },
                    border = BorderStroke(1.dp, if (tileStyle == MapTileStyle.STANDARD) accents.cyan else accents.cardBorder),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("auto_map_style_button")
                ) {
                    Text(
                        text = if (tileStyle == MapTileStyle.STANDARD) "Açık" else "Koyu",
                        color = if (tileStyle == MapTileStyle.STANDARD) accents.cyan else Color.White,
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = { actions?.onDropQuickPin("RADAR", "Radar") },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Radar", color = accents.amber)
                }
                Button(
                    onClick = { actions?.onToggleMapFullscreen() },
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.FullscreenExit, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Kokpite Dön")
                }
            }
        }
    }
}

@Composable
private fun AutoSurfaceSpeedCockpit(
    telemetry: TelemetryState,
    weatherState: WeatherUiState,
    activeStation: RadioStation?,
    isRadioPlaying: Boolean,
    tileStyle: MapTileStyle,
    headingUp: Boolean,
    welcomeBannerText: String?,
    carBrandBadge: CarBrandBadge,
    carModelLabel: String,
    licensePlate: String,
    cinemaNightMode: Boolean,
    pipMode: AutoPipMode,
    activeTheme: CockpitThemePreset = CockpitThemePreset.BRONZE_LUXE,
    activeLayout: AutoHomeLayout = AutoHomeLayout.CLASSIC_SPLIT,
    speedometerStyle: SpeedometerStyle = SpeedometerStyle.CLASSIC,
    isChromeAutoHidden: Boolean = false,
    rightPanelMode: AutoRightPanelMode,
    rightPanelOverride: AutoRightPanelContent,
    scrollEvents: SharedFlow<Float>?,
    pois: List<NearbyPoi>,
    pins: List<RoutePinEntity>,
    navState: InAppNavigationState = InAppNavigationState(),
    trafficEnabled: Boolean = false,
    tomtomApiKey: String = "",
    actions: AutoSurfaceActions?,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val isOverLimit = telemetry.speedLimitKmh > 0 && telemetry.currentSpeedKmh > telemetry.speedLimitKmh
    val activeRightPanel = when {
        rightPanelOverride != AutoRightPanelContent.DEFAULT -> rightPanelOverride
        rightPanelMode == AutoRightPanelMode.YOUTUBE -> AutoRightPanelContent.YOUTUBE
        rightPanelMode == AutoRightPanelMode.YT_MUSIC -> AutoRightPanelContent.YT_MUSIC
        else -> AutoRightPanelContent.MAP
    }

    val isBrowserPanel = activeRightPanel == AutoRightPanelContent.YOUTUBE ||
        activeRightPanel == AutoRightPanelContent.YT_MUSIC

    BoxWithConstraints(modifier = modifier) {
        val isWide = maxWidth >= 460.dp
        if (isWide) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: Full Speedometer Cluster for Map, OR sleek compact digital speed sidebar for YouTube / YT Music
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                        border = BorderStroke(
                            width = if (isOverLimit) 2.dp else 1.2.dp,
                            brush = Brush.linearGradient(
                                listOf(
                                    if (isOverLimit) accents.coral else accents.cyan.copy(alpha = 0.42f),
                                    accents.cardBorder,
                                    if (isOverLimit) accents.coral.copy(alpha = 0.55f) else accents.emerald.copy(alpha = 0.25f)
                                )
                            )
                        ),
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(if (isBrowserPanel) 0.22f else 0.95f)
                            .fillMaxHeight()
                    ) {
                        if (isBrowserPanel) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                                Color(0xFF070C12).copy(alpha = 0.96f)
                                            )
                                        )
                                    )
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = if (isChromeAutoHidden) Arrangement.Center else Arrangement.SpaceBetween
                            ) {
                                AnimatedVisibility(
                                    visible = !isChromeAutoHidden,
                                    enter = fadeIn(tween(220)) + expandVertically(),
                                    exit = fadeOut(tween(360)) + shrinkVertically()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AutoBrandBadgeEmblem(
                                            badge = carBrandBadge,
                                            accent = accents.cyan,
                                            size = 24.dp
                                        )
                                        Surface(
                                            color = if (telemetry.carHardwareSpeedKmh != null) accents.emerald.copy(alpha = 0.18f) else accents.cyan.copy(alpha = 0.14f),
                                            shape = CircleShape
                                        ) {
                                            Text(
                                                text = if (telemetry.carHardwareSpeedKmh != null) "ARAÇ" else "GPS",
                                                fontFamily = MonoFontFamily,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (telemetry.carHardwareSpeedKmh != null) accents.emerald else accents.cyan,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${telemetry.currentSpeedKmh.roundToInt()}",
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = if (isChromeAutoHidden) 66.sp else 54.sp,
                                        lineHeight = if (isChromeAutoHidden) 66.sp else 54.sp,
                                        color = if (isOverLimit) accents.coral else Color.White
                                    )
                                    Text(
                                        text = if (!isChromeAutoHidden && telemetry.speedLimitKmh > 0) "km/s • Lim ${telemetry.speedLimitKmh}" else "km/s",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isOverLimit) accents.coral else accents.cyan,
                                        maxLines = 1
                                    )
                                    AnimatedVisibility(
                                        visible = !isChromeAutoHidden,
                                        enter = fadeIn(tween(220)) + expandVertically(),
                                        exit = fadeOut(tween(360)) + shrinkVertically()
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = AutoDashboardScreen.formatDistance(telemetry.distanceMeters),
                                                fontFamily = MonoFontFamily,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = accents.emerald,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = AutoDashboardScreen.formatDuration(telemetry.elapsedSeconds),
                                                fontFamily = MonoFontFamily,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.72f),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                AnimatedVisibility(
                                    visible = !isChromeAutoHidden,
                                    enter = fadeIn(tween(220)) + expandVertically(),
                                    exit = fadeOut(tween(360)) + shrinkVertically()
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Button(
                                            onClick = { actions?.onToggleTrip() },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (telemetry.isTracking) accents.coral else accents.cyan,
                                                contentColor = if (telemetry.isTracking) Color.White else Color(0xFF042229)
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 6.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                        ) {
                                            Icon(
                                                if (telemetry.isTracking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(if (telemetry.isTracking) "Bitir" else "Başlat", maxLines = 1, fontWeight = FontWeight.Bold)
                                        }

                                        Surface(
                                            onClick = { actions?.onSetRightPanelContent(AutoRightPanelContent.MAP) },
                                            color = accents.cyan.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, accents.cyan.copy(alpha = 0.5f)),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center,
                                                modifier = Modifier.padding(horizontal = 6.dp)
                                            ) {
                                                Icon(Icons.Rounded.Map, contentDescription = "Haritaya Dön", tint = accents.cyan, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Harita", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                                Color(0xFF070C12).copy(alpha = 0.96f)
                                            )
                                        )
                                    )
                                    .padding(
                                        horizontal = if (isChromeAutoHidden) 8.dp else 12.dp,
                                        vertical = if (isChromeAutoHidden) 6.dp else 10.dp
                                    ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                // Removed duplicate carModelLabel/plate header that overlapped the dial arc/ticks
                                SpeedometerGauge(
                                    speedKmh = telemetry.currentSpeedKmh,
                                    isTracking = telemetry.isTracking,
                                    isAutoSpeed = telemetry.carHardwareSpeedKmh != null,
                                    speedLimitKmh = telemetry.speedLimitKmh,
                                    style = speedometerStyle,
                                    minimalMode = isChromeAutoHidden,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                )

                                AnimatedVisibility(
                                    visible = !isChromeAutoHidden,
                                    enter = fadeIn(tween(220)) + expandVertically(),
                                    exit = fadeOut(tween(380)) + shrinkVertically()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Button(
                                            onClick = { actions?.onToggleTrip() },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (telemetry.isTracking) accents.coral else accents.cyan,
                                                contentColor = if (telemetry.isTracking) Color.White else Color(0xFF042229)
                                            ),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .weight(1.25f)
                                                .height(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (telemetry.isTracking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = if (telemetry.isTracking) "Bitir" else "Başlat",
                                                maxLines = 1,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        OutlinedButton(
                                            onClick = { actions?.onCycleSpeedLimit() },
                                            border = BorderStroke(
                                                1.dp,
                                                if (isOverLimit) accents.coral else accents.cyan.copy(alpha = 0.45f)
                                            ),
                                            shape = RoundedCornerShape(14.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp),
                                            modifier = Modifier
                                                .weight(0.95f)
                                                .height(48.dp)
                                        ) {
                                            Text(
                                                text = if (telemetry.speedLimitKmh > 0) "Limit ${telemetry.speedLimitKmh}" else "Limit",
                                                maxLines = 1,
                                                fontFamily = MonoFontFamily,
                                                color = if (isOverLimit) accents.coral else accents.cyan,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }

                                        FilledIconButton(
                                            onClick = {
                                                val allStyles = SpeedometerStyle.entries
                                                val next = allStyles[(speedometerStyle.ordinal + 1) % allStyles.size]
                                                actions?.onSetSpeedometerStyle(next)
                                            },
                                            colors = IconButtonDefaults.filledIconButtonColors(
                                                containerColor = accents.cyan.copy(alpha = 0.16f),
                                                contentColor = accents.cyan
                                            ),
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("auto_cycle_speedometer_style")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Palette,
                                                contentDescription = "Kadran Tipini Değiştir"
                                            )
                                        }

                                        FilledIconButton(
                                            onClick = { actions?.onResetTrip() },
                                            colors = IconButtonDefaults.filledIconButtonColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
                                            ),
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.RestartAlt,
                                                contentDescription = "Sıfırla"
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Right: Full-size YouTube / YT Music stage (when active) OR Telemetry + Map + Media Deck
                    Column(
                        modifier = Modifier
                            .weight(if (isBrowserPanel) 0.78f else 1.10f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!isBrowserPanel) {
                            AnimatedVisibility(
                                visible = !isChromeAutoHidden,
                                enter = fadeIn(tween(220)) + expandVertically(),
                                exit = fadeOut(tween(380)) + shrinkVertically()
                            ) {
                                val weatherShort = when (val w = weatherState) {
                                    is WeatherUiState.Success -> "${w.info.temperatureC}°C"
                                    WeatherUiState.Loading -> "..."
                                    is WeatherUiState.Error -> w.cached?.let { "${it.temperatureC}°C" } ?: "--°C"
                                }
                                val weatherSub = when (val w = weatherState) {
                                    is WeatherUiState.Success -> w.info.conditionText
                                    else -> "Hava"
                                }
                                AutoCompactTelemetryStrip(
                                    avgMax = "${telemetry.avgSpeedKmh.roundToInt()} / ${telemetry.maxSpeedKmh.roundToInt()}",
                                    distance = AutoDashboardScreen.formatDistance(telemetry.distanceMeters),
                                    duration = AutoDashboardScreen.formatDuration(telemetry.elapsedSeconds),
                                    compass = formatCompass(telemetry.bearingDegrees),
                                    altitude = telemetry.lastAltitudeMeters?.roundToInt()?.let { "$it m" } ?: "--",
                                    weatherTemp = weatherShort,
                                    weatherLabel = weatherSub,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = welcomeBannerText != null && !isChromeAutoHidden,
                            enter = fadeIn(tween(220)) + expandVertically(),
                            exit = fadeOut(tween(380)) + shrinkVertically()
                        ) {
                            welcomeBannerText?.let { banner ->
                                Surface(
                                    color = accents.cyan.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, accents.cyan.copy(alpha = 0.45f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, end = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = banner,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = { actions?.onDismissWelcomeBanner() }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Kapat", tint = accents.cyan)
                                        }
                                    }
                                }
                            }
                        }

                        // Swappable Right Stage: Live Map OR embedded YouTube / YT Music Browser
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(
                                width = 1.2.dp,
                                color = when (activeRightPanel) {
                                    AutoRightPanelContent.YOUTUBE -> accents.coral.copy(alpha = 0.65f)
                                    AutoRightPanelContent.YT_MUSIC -> accents.amber.copy(alpha = 0.65f)
                                    else -> accents.cardBorder
                                }
                            ),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            when (activeRightPanel) {
                                AutoRightPanelContent.YOUTUBE, AutoRightPanelContent.YT_MUSIC -> {
                                    val isMusic = activeRightPanel == AutoRightPanelContent.YT_MUSIC
                                    AutoInAppBrowserPane(
                                        isMusic = isMusic,
                                        speedKmh = telemetry.currentSpeedKmh,
                                        scrollEvents = scrollEvents,
                                        compact = true,
                                        onSwitchMode = { targetMusic ->
                                            actions?.onSetRightPanelContent(
                                                if (targetMusic) AutoRightPanelContent.YT_MUSIC else AutoRightPanelContent.YOUTUBE
                                            )
                                        },
                                        onShowMap = {
                                            actions?.onSetRightPanelContent(AutoRightPanelContent.MAP)
                                        },
                                        onExpand = {
                                            actions?.onOpenBrowserFullscreen(isMusic)
                                        },
                                        onExitToApps = {
                                            actions?.onSetRightPanelContent(AutoRightPanelContent.MAP)
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                else -> {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        RoutePathCanvas(
                                            points = telemetry.livePoints,
                                            tileStyle = tileStyle,
                                            speedLimitKmh = telemetry.speedLimitKmh,
                                            currentLat = telemetry.lastLatitude,
                                            currentLon = telemetry.lastLongitude,
                                            bearingDegrees = telemetry.bearingDegrees,
                                            headingUp = headingUp,
                                            onToggleHeadingUp = { actions?.onToggleHeadingUp() },
                                            onToggleFullscreen = { actions?.onToggleMapFullscreen() },
                                            pois = pois,
                                            routePins = pins,
                                            navigationRoute = navState.activeRoute?.points.orEmpty(),
                                            showTrafficLayer = trafficEnabled,
                                            tomtomApiKey = tomtomApiKey,
                                            showOverlays = !isChromeAutoHidden,
                                            modifier = Modifier.fillMaxSize()
                                        )

                                        if (navState.activeRoute != null) {
                                            AutoTurnGuidanceBanner(
                                                navState = navState,
                                                compact = true,
                                                onCancelRoute = { actions?.onCancelNavigationRoute() },
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .padding(horizontal = 6.dp, vertical = 6.dp)
                                            )
                                        }

                                        // Simplified floating switcher: YT | Müzik | Rota (auto-hides in calm mode)
                                        androidx.compose.animation.AnimatedVisibility(
                                            visible = !isChromeAutoHidden,
                                            enter = fadeIn(tween(240)),
                                            exit = fadeOut(tween(380)),
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(6.dp)
                                        ) {
                                            Surface(
                                                color = Color(0xFF0A0F16).copy(alpha = 0.78f),
                                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                                shape = CircleShape
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Surface(
                                                        onClick = { actions?.onSetRightPanelContent(AutoRightPanelContent.YOUTUBE) },
                                                        color = Color.Transparent,
                                                        shape = CircleShape,
                                                        modifier = Modifier.height(48.dp)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 10.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.PlayCircle,
                                                                contentDescription = "YouTube Aç",
                                                                tint = accents.coral,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            Text(
                                                                text = "YT",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.Bold,
                                                                color = Color.White,
                                                                maxLines = 1
                                                            )
                                                        }
                                                    }

                                                    Surface(
                                                        onClick = { actions?.onSetRightPanelContent(AutoRightPanelContent.YT_MUSIC) },
                                                        color = Color.Transparent,
                                                        shape = CircleShape,
                                                        modifier = Modifier.height(48.dp)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 10.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.LibraryMusic,
                                                                contentDescription = "YT Music Aç",
                                                                tint = accents.amber,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            Text(
                                                                text = "Müzik",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.Bold,
                                                                color = Color.White,
                                                                maxLines = 1
                                                            )
                                                        }
                                                    }

                                                    Surface(
                                                        onClick = { actions?.onToggleNavigationSearch(true) },
                                                        color = Color.Transparent,
                                                        shape = CircleShape,
                                                        modifier = Modifier.height(48.dp)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 10.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Search,
                                                                contentDescription = "Adres Ara",
                                                                tint = accents.emerald,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                            Text(
                                                                text = "Rota",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.Bold,
                                                                color = Color.White,
                                                                maxLines = 1
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Frosted Glass Media Deck (Radio) hidden while YouTube/YT Music fills stage or chrome auto-hides
                        if (!isBrowserPanel) {
                            AnimatedVisibility(
                                visible = !isChromeAutoHidden && activeStation != null,
                                enter = fadeIn(tween(220)) + expandVertically(),
                                exit = fadeOut(tween(380)) + shrinkVertically()
                            ) {
                                activeStation?.let { station ->
                                    val subtitle = remember(station.country, station.category) {
                                        listOf(station.country, station.category)
                                            .map { it.trim() }
                                            .filter { it.isNotBlank() }
                                            .distinct()
                                            .joinToString(" • ")
                                    }
                                    val mediaAccent = if (isRadioPlaying) accents.emerald else accents.cyan
                                    Card(
                                        onClick = { actions?.onSelectTab(AutoDashboardScreen.TAB_RADIO) },
                                        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                                        border = BorderStroke(
                                            width = if (isRadioPlaying) 1.3.dp else 1.dp,
                                            color = if (isRadioPlaying) accents.emerald.copy(alpha = 0.72f) else accents.cardBorder
                                        ),
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(
                                                    Brush.horizontalGradient(
                                                        listOf(
                                                            mediaAccent.copy(alpha = if (isRadioPlaying) 0.22f else 0.10f),
                                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                                            Color(0xFF070C12).copy(alpha = 0.96f)
                                                        )
                                                    )
                                                )
                                                .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                color = mediaAccent.copy(alpha = 0.18f),
                                                border = BorderStroke(1.dp, mediaAccent.copy(alpha = 0.42f)),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.size(40.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    if (isRadioPlaying) {
                                                        AnimatedMediaBars(
                                                            isPlaying = true,
                                                            accent = mediaAccent,
                                                            modifier = Modifier.height(20.dp)
                                                        )
                                                    } else {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Radio,
                                                            contentDescription = null,
                                                            tint = mediaAccent,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = station.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (subtitle.isNotBlank()) {
                                                    Text(
                                                        text = if (isRadioPlaying) "CANLI • $subtitle" else subtitle,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = if (isRadioPlaying) FontWeight.SemiBold else FontWeight.Normal,
                                                        color = if (isRadioPlaying) accents.emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            IconButton(onClick = { actions?.onStepRadio(-1) }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.SkipPrevious,
                                                    contentDescription = "Önceki",
                                                    tint = Color.White.copy(alpha = 0.9f),
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                            FilledIconButton(
                                                onClick = { actions?.onToggleRadioPlayPause() },
                                                colors = IconButtonDefaults.filledIconButtonColors(
                                                    containerColor = mediaAccent,
                                                    contentColor = Color(0xFF041C1A)
                                                ),
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (isRadioPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                    contentDescription = if (isRadioPlaying) "Duraklat" else "Oynat",
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                            IconButton(onClick = { actions?.onStepRadio(1) }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.SkipNext,
                                                    contentDescription = "Sonraki",
                                                    tint = Color.White.copy(alpha = 0.9f),
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Clean zero-scroll 4-button bottom dock (auto-hides in calm mode)
                AnimatedVisibility(
                    visible = !isChromeAutoHidden,
                    enter = fadeIn(tween(220)) + expandVertically(),
                    exit = fadeOut(tween(380)) + shrinkVertically()
                ) {
                    AutoCleanBottomDock(actions = actions)
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SpeedometerGauge(
                    speedKmh = telemetry.currentSpeedKmh,
                    isTracking = telemetry.isTracking,
                    isAutoSpeed = telemetry.carHardwareSpeedKmh != null,
                    speedLimitKmh = telemetry.speedLimitKmh,
                    style = speedometerStyle,
                    minimalMode = isChromeAutoHidden,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
                AnimatedVisibility(
                    visible = !isChromeAutoHidden,
                    enter = fadeIn(tween(220)) + expandVertically(),
                    exit = fadeOut(tween(380)) + shrinkVertically()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AutoMiniMetricCard(
                                label = "Ort / Maks",
                                value = "${telemetry.avgSpeedKmh.roundToInt()} / ${telemetry.maxSpeedKmh.roundToInt()}",
                                accent = accents.cyan,
                                modifier = Modifier.weight(1f)
                            )
                            AutoMiniMetricCard(
                                label = "Mesafe",
                                value = AutoDashboardScreen.formatDistance(telemetry.distanceMeters),
                                accent = accents.emerald,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { actions?.onSelectTab(AutoDashboardScreen.TAB_APPS) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Uygulamalar", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

private val AutoRadioGold = Color(0xFFD8BF8A)
private val AutoRadioObsidianTop = Color(0xFF0B0C0E)
private val AutoRadioObsidianBottom = Color(0xFF101114)
private val AutoRadioPanelSurface = Color(0xFF141518)
private val AutoRadioPillSurface = Color(0xFF1E2024)

@Composable
private fun AutoSurfaceRadioPlayer(
    stations: List<RadioStation>,
    countries: List<RadioCountry>,
    isLoadingCountries: Boolean,
    countriesError: String?,
    selectedCountry: RadioCountry?,
    directoryStations: List<RadioStation>,
    isLoadingDirectoryStations: Boolean,
    hasMoreDirectoryStations: Boolean,
    directoryStationsError: String?,
    playbackQueue: List<RadioStation>,
    activeStationId: String?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    eqPreset: EqualizerPreset,
    scrollEvents: SharedFlow<Float>? = null,
    actions: AutoSurfaceActions?,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val activeAccent = if (isPlaying) accents.emerald else AutoRadioGold
    var sortAlphabetical by remember { mutableStateOf(false) }
    var gridMode by remember { mutableStateOf(false) }

    val favoriteCount = remember(stations) { stations.count { it.isFavorite } }
    val customCount = remember(stations) { stations.count { it.isCustom } }
    val sortedCountries = remember(countries, sortAlphabetical) {
        if (sortAlphabetical) {
            countries.sortedBy { it.name.lowercase() }
        } else {
            countries
        }
    }
    val displayedStations = remember(directoryStations, sortAlphabetical) {
        if (sortAlphabetical) {
            directoryStations.sortedBy { it.name.lowercase() }
        } else {
            directoryStations
        }
    }
    val activeStation = remember(activeStationId, directoryStations, playbackQueue, stations) {
        if (activeStationId != null) {
            directoryStations.firstOrNull { it.id == activeStationId }
                ?: playbackQueue.firstOrNull { it.id == activeStationId }
                ?: stations.firstOrNull { it.id == activeStationId }
                ?: stations.firstOrNull()
        } else {
            stations.firstOrNull()
        }
    }

    val turkeyCountry = remember(countries) {
        countries.firstOrNull { it.isoCode.equals("TR", ignoreCase = true) }
    }

    Row(
        modifier = modifier
            .background(
                Brush.verticalGradient(
                    colors = listOf(AutoRadioObsidianTop, AutoRadioObsidianBottom)
                )
            )
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Left: Obsidian & Gold Circular Radio Emblem Hero + Controls
        Card(
            colors = CardDefaults.cardColors(containerColor = AutoRadioPanelSurface),
            border = BorderStroke(
                width = if (isPlaying) 1.5.dp else 1.dp,
                color = if (isPlaying) accents.emerald.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.08f)
            ),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .weight(0.88f)
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = when {
                            isPlaying -> accents.emerald
                            isBuffering -> accents.amber
                            else -> AutoRadioPillSurface
                        },
                        shape = CircleShape
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Radio,
                                contentDescription = null,
                                tint = if (isPlaying || isBuffering) Color.Black else AutoRadioGold,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = when {
                                    isBuffering -> "BAĞLANIYOR..."
                                    isPlaying -> "CANLI"
                                    else -> "HAZIR"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isPlaying || isBuffering) Color.Black else Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Text(
                        text = activeStation?.countryWithFlag ?: "Dünya",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RadioEmblemHero(
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        accentColor = activeAccent,
                        flagEmoji = activeStation?.countryFlag,
                        diameter = 124.dp
                    )
                    Text(
                        text = activeStation?.name ?: "Radyo",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeStation?.let {
                            buildString {
                                append(it.genre.ifBlank { "Canlı Yayın" })
                                if (it.bitrateKbps > 0) append(" • ${it.bitrateKbps} kbps")
                            }
                        } ?: "Bir istasyon seçin",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    AutoAudioSpectrumVisualizer(
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        eqPreset = eqPreset,
                        accentColor = activeAccent,
                        barCount = 20,
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .height(28.dp)
                    )
                }

                // Transport Controls (min 48.dp touch targets)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledIconButton(
                        onClick = { actions?.onStepRadio(-1) },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = AutoRadioPillSurface,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.size(50.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Önceki istasyon",
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    FilledIconButton(
                        onClick = { actions?.onToggleRadioPlayPause() },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = activeAccent,
                            contentColor = Color(0xFF14110A)
                        ),
                        modifier = Modifier.size(62.dp)
                    ) {
                        if (isBuffering) {
                            CircularProgressIndicator(
                                color = Color(0xFF14110A),
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(26.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Duraklat" else "Oynat",
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }

                    FilledIconButton(
                        onClick = { actions?.onStepRadio(1) },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = AutoRadioPillSurface,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.size(50.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Sonraki istasyon",
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                AutoEqualizerBar(
                    activePreset = eqPreset,
                    onSelect = { actions?.onSetEqualizerPreset(it) }
                )
            }
        }

        // Right: World Countries -> Country Stations Drill-Down
        val countryListState = rememberLazyListState()
        val stationListState = rememberLazyListState()
        val stationGridState = rememberLazyGridState()
        val radioScope = rememberCoroutineScope()

        LaunchedEffect(scrollEvents, selectedCountry, gridMode) {
            scrollEvents?.collect { deltaY ->
                if (selectedCountry == null) {
                    countryListState.scrollBy(deltaY)
                } else if (gridMode) {
                    stationGridState.scrollBy(deltaY)
                } else {
                    stationListState.scrollBy(deltaY)
                }
            }
        }
        LaunchedEffect(selectedCountry?.isoCode) {
            stationListState.scrollToItem(0)
            stationGridState.scrollToItem(0)
        }

        // Trigger pagination when user scrolls near the end of a country's live station list
        val shouldLoadMore = selectedCountry != null &&
            hasMoreDirectoryStations &&
            !isLoadingDirectoryStations &&
            displayedStations.isNotEmpty()
        LaunchedEffect(
            stationListState.firstVisibleItemIndex,
            stationGridState.firstVisibleItemIndex,
            shouldLoadMore,
            gridMode
        ) {
            if (!shouldLoadMore) return@LaunchedEffect
            val lastVisible = if (gridMode) {
                stationGridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            } else {
                stationListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            }
            if (lastVisible >= (displayedStations.size - 16).coerceAtLeast(0)) {
                actions?.onLoadMoreRadioStations()
            }
        }

        val canScrollBack = when {
            selectedCountry == null -> countryListState.canScrollBackward
            gridMode -> stationGridState.canScrollBackward
            else -> stationListState.canScrollBackward
        }
        val canScrollForward = when {
            selectedCountry == null -> countryListState.canScrollForward
            gridMode -> stationGridState.canScrollForward
            else -> stationListState.canScrollForward
        }

        Column(
            modifier = Modifier
                .weight(1.32f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top bar for Countries vs Stations
            Surface(
                color = AutoRadioPanelSurface,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (selectedCountry != null) {
                        FilledIconButton(
                            onClick = { actions?.onBackToRadioCountries() },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = AutoRadioPillSurface,
                                contentColor = AutoRadioGold
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Ülkelere dön"
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${selectedCountry.flag} ${selectedCountry.name}".trim(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append("${formatStationCount(displayedStations.size)} yüklü")
                                    if (selectedCountry.stationCount > displayedStations.size) {
                                        append(" / ${formatStationCount(selectedCountry.stationCount)}")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = AutoRadioGold.copy(alpha = 0.85f),
                                maxLines = 1
                            )
                        }
                        FilledIconButton(
                            onClick = { sortAlphabetical = !sortAlphabetical },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (sortAlphabetical) AutoRadioGold.copy(alpha = 0.22f) else AutoRadioPillSurface,
                                contentColor = if (sortAlphabetical) AutoRadioGold else Color.White.copy(alpha = 0.85f)
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SortByAlpha,
                                contentDescription = "Sırala"
                            )
                        }
                        FilledIconButton(
                            onClick = { gridMode = !gridMode },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (gridMode) AutoRadioGold.copy(alpha = 0.22f) else AutoRadioPillSurface,
                                contentColor = if (gridMode) AutoRadioGold else Color.White.copy(alpha = 0.85f)
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (gridMode) Icons.Rounded.List else Icons.Rounded.GridView,
                                contentDescription = "Görünüm değiştir"
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = AutoRadioGold,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ülkeler",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1
                            )
                            Text(
                                text = "${countries.size} ülke • Dünya radyoları",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.58f),
                                maxLines = 1
                            )
                        }
                        FilledIconButton(
                            onClick = { sortAlphabetical = !sortAlphabetical },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (sortAlphabetical) AutoRadioGold.copy(alpha = 0.22f) else AutoRadioPillSurface,
                                contentColor = if (sortAlphabetical) AutoRadioGold else Color.White.copy(alpha = 0.85f)
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SortByAlpha,
                                contentDescription = "Ülkeleri sırala"
                            )
                        }
                        FilledIconButton(
                            onClick = { actions?.onRefreshRadioCountries() },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = AutoRadioPillSurface,
                                contentColor = AutoRadioGold
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            if (isLoadingCountries) {
                                CircularProgressIndicator(
                                    color = AutoRadioGold,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Ülkeleri yenile"
                                )
                            }
                        }
                    }

                    FilledIconButton(
                        onClick = {
                            radioScope.launch {
                                when {
                                    selectedCountry == null -> countryListState.scrollBy(-400f)
                                    gridMode -> stationGridState.scrollBy(-400f)
                                    else -> stationListState.scrollBy(-400f)
                                }
                            }
                        },
                        enabled = canScrollBack,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = AutoRadioPillSurface,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Yukarı kaydır")
                    }
                    FilledIconButton(
                        onClick = {
                            radioScope.launch {
                                when {
                                    selectedCountry == null -> countryListState.scrollBy(400f)
                                    gridMode -> stationGridState.scrollBy(400f)
                                    else -> stationListState.scrollBy(400f)
                                }
                            }
                        },
                        enabled = canScrollForward,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = AutoRadioPillSurface,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Aşağı kaydır")
                    }
                }
            }

            if (selectedCountry == null) {
                // Quick shortcut chips: Türkiye, Favoriler, Özel
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    if (turkeyCountry != null) {
                        item(key = "shortcut_tr") {
                            FilterChip(
                                selected = false,
                                onClick = { actions?.onSelectRadioCountry(turkeyCountry) },
                                label = {
                                    Text(
                                        text = "🇹🇷 Türkiye (${formatStationCount(turkeyCountry.stationCount)})",
                                        maxLines = 1
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = AutoRadioPillSurface,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }
                    item(key = "shortcut_fav") {
                        FilterChip(
                            selected = false,
                            onClick = {
                                actions?.onSelectRadioCountry(
                                    RadioCountry(
                                        name = "Favoriler",
                                        isoCode = RadioCountry.CODE_FAVORITES,
                                        stationCount = favoriteCount,
                                        flag = "⭐"
                                    )
                                )
                            },
                            label = { Text("⭐ Favoriler ($favoriteCount)", maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = AutoRadioPillSurface,
                                labelColor = Color.White
                            )
                        )
                    }
                    if (customCount > 0) {
                        item(key = "shortcut_custom") {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    actions?.onSelectRadioCountry(
                                        RadioCountry(
                                            name = "Özel İstasyonlar",
                                            isoCode = RadioCountry.CODE_CUSTOM,
                                            stationCount = customCount,
                                            flag = "📻"
                                        )
                                    )
                                },
                                label = { Text("📻 Özel ($customCount)", maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = AutoRadioPillSurface,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }
                }

                if (!countriesError.isNullOrBlank()) {
                    Text(
                        text = countriesError,
                        style = MaterialTheme.typography.labelSmall,
                        color = accents.amber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }

                LazyColumn(
                    state = countryListState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    items(sortedCountries, key = { "${it.isoCode}_${it.name}" }) { country ->
                        RadioCountryRowCard(
                            country = country,
                            accentColor = AutoRadioGold,
                            isActive = false,
                            onClick = { actions?.onSelectRadioCountry(country) }
                        )
                    }
                }
            } else {
                if (!directoryStationsError.isNullOrBlank()) {
                    Text(
                        text = directoryStationsError,
                        style = MaterialTheme.typography.labelSmall,
                        color = accents.amber,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }

                if (isLoadingDirectoryStations && displayedStations.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(color = AutoRadioGold)
                            Text(
                                text = "${selectedCountry.name} istasyonları yükleniyor...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }
                } else if (displayedStations.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Bu ülkede henüz istasyon bulunamadı.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                    }
                } else if (gridMode) {
                    LazyVerticalGrid(
                        state = stationGridState,
                        columns = GridCells.Fixed(2),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        items(displayedStations, key = { it.id }) { station ->
                            RadioStationDirectoryCard(
                                station = station,
                                isSelected = station.id == activeStation?.id,
                                isPlaying = isPlaying && station.id == activeStation?.id,
                                onSelect = { actions?.onSelectRadioStationWithQueue(station, displayedStations) },
                                onToggleFavorite = { actions?.onToggleRadioFavorite(station) },
                                accentColor = AutoRadioGold,
                                compact = true
                            )
                        }
                        if (hasMoreDirectoryStations || isLoadingDirectoryStations) {
                            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(2) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isLoadingDirectoryStations) {
                                        CircularProgressIndicator(color = AutoRadioGold, modifier = Modifier.size(28.dp))
                                    } else {
                                        OutlinedButton(
                                            onClick = { actions?.onLoadMoreRadioStations() },
                                            border = BorderStroke(1.dp, AutoRadioGold.copy(alpha = 0.6f)),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Daha Fazla İstasyon Yükle", color = AutoRadioGold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = stationListState,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        items(displayedStations, key = { it.id }) { station ->
                            RadioStationDirectoryCard(
                                station = station,
                                isSelected = station.id == activeStation?.id,
                                isPlaying = isPlaying && station.id == activeStation?.id,
                                onSelect = { actions?.onSelectRadioStationWithQueue(station, displayedStations) },
                                onToggleFavorite = { actions?.onToggleRadioFavorite(station) },
                                accentColor = AutoRadioGold,
                                compact = true
                            )
                        }
                        if (hasMoreDirectoryStations || isLoadingDirectoryStations) {
                            item(key = "load_more_footer") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isLoadingDirectoryStations) {
                                        CircularProgressIndicator(color = AutoRadioGold, modifier = Modifier.size(28.dp))
                                    } else {
                                        OutlinedButton(
                                            onClick = { actions?.onLoadMoreRadioStations() },
                                            border = BorderStroke(1.dp, AutoRadioGold.copy(alpha = 0.6f)),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Daha Fazla İstasyon Yükle", color = AutoRadioGold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoSurfaceTvChannelGrid(
    channels: List<TvChannel>,
    activeChannelId: String?,
    isTvVideoActive: Boolean,
    scrollEvents: SharedFlow<Float>? = null,
    actions: AutoSurfaceActions?,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    var selectedCategory by remember { mutableStateOf("Tümü") }
    val categories = remember(channels) { (listOf("Tümü", "Favoriler") + channels.map { it.category }).distinct() }
    val filteredChannels = remember(channels, selectedCategory) {
        when (selectedCategory) {
            "Tümü" -> channels
            "Favoriler" -> channels.filter { it.isFavorite }
            else -> channels.filter { it.category == selectedCategory }
        }
    }
    val tvGridState = rememberLazyGridState()
    val tvScope = rememberCoroutineScope()
    LaunchedEffect(scrollEvents) {
        scrollEvents?.collect { deltaY ->
            tvGridState.scrollBy(deltaY)
        }
    }
    LaunchedEffect(selectedCategory) {
        tvGridState.scrollToItem(0)
    }
    val canTvScrollBack = tvGridState.canScrollBackward
    val canTvScrollForward = tvGridState.canScrollForward

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LiveTv,
                    contentDescription = null,
                    tint = accents.coral,
                    modifier = Modifier.size(26.dp)
                )
                Text(
                    text = "Canlı TV Kanalları (${filteredChannels.size})",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { tvScope.launch { tvGridState.scrollBy(-420f) } },
                    enabled = canTvScrollBack,
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Yukarı", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { tvScope.launch { tvGridState.scrollBy(420f) } },
                    enabled = canTvScrollForward,
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Aşağı", maxLines = 1)
                }
                if (isTvVideoActive) {
                    Button(
                        onClick = { actions?.onToggleTvChannelGrid() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accents.cyan,
                            contentColor = Color(0xFF042229)
                        ),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Fullscreen, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Yayına Dön", maxLines = 1)
                    }
                }
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(categories, key = { it }) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accents.cyan.copy(alpha = 0.24f),
                        selectedLabelColor = accents.cyan
                    )
                )
            }
        }

        LazyVerticalGrid(
            state = tvGridState,
            columns = GridCells.Fixed(3),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            items(filteredChannels, key = { it.id }) { channel ->
                val isSelected = channel.id == activeChannelId
                Card(
                    onClick = { actions?.onSelectTvChannel(channel) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    border = BorderStroke(
                        1.5.dp,
                        if (isSelected) accents.cyan else accents.cardBorder
                    ),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isSelected) Icons.Rounded.PlayArrow else Icons.Rounded.LiveTv,
                                contentDescription = null,
                                tint = if (isSelected) accents.cyan else accents.coral,
                                modifier = Modifier.size(26.dp)
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = channel.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Tam Ekran İzle",
                            style = MaterialTheme.typography.labelSmall,
                            color = accents.cyan
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoSurfaceWeatherView(
    weatherState: WeatherUiState,
    actions: AutoSurfaceActions?,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    when (weatherState) {
        WeatherUiState.Loading -> {
            Box(modifier = modifier, contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accents.cyan)
            }
        }
        is WeatherUiState.Error -> {
            Box(modifier = modifier, contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = weatherState.message,
                        style = MaterialTheme.typography.titleMedium,
                        color = accents.coral
                    )
                    Button(onClick = { actions?.onRefreshWeather() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Yenile")
                    }
                }
            }
        }
        is WeatherUiState.Success -> {
            val info = weatherState.info
            Row(
                modifier = modifier,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, accents.cardBorder),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = info.locationName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = info.conditionText,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = accents.cyan
                                )
                            }
                            Icon(
                                imageVector = autoWmoIcon(info.weatherCode),
                                contentDescription = info.conditionText,
                                tint = accents.amber,
                                modifier = Modifier.size(48.dp)
                            )
                        }

                        Text(
                            text = "${info.temperatureC}°C",
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 62.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AutoMiniMetricCard(
                                label = "Hissedilen",
                                value = "${info.feelsLikeC}°C",
                                accent = accents.amber,
                                modifier = Modifier.weight(1f)
                            )
                            AutoMiniMetricCard(
                                label = "Rüzgar",
                                value = "${info.windSpeedKmh} km/s",
                                accent = accents.cyan,
                                modifier = Modifier.weight(1f)
                            )
                            AutoMiniMetricCard(
                                label = "Nem",
                                value = "%${info.humidityPercent}",
                                accent = accents.emerald,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = accents.emerald.copy(alpha = 0.14f)),
                        border = BorderStroke(1.dp, accents.emerald.copy(alpha = 0.5f)),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = accents.emerald,
                                modifier = Modifier.size(26.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Sürüş Tavsiyesi",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = accents.emerald
                                )
                                Text(
                                    text = info.drivingAdvice,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            IconButton(onClick = { actions?.onRefreshWeather() }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Yenile", tint = accents.cyan)
                            }
                        }
                    }

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        items(info.hourly) { hour ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, accents.cardBorder),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = hour.timeLabel,
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = autoWmoIcon(hour.weatherCode),
                                            contentDescription = null,
                                            tint = accents.amber,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = hour.conditionText,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(
                                            text = "%${hour.precipChance}",
                                            color = accents.cyan,
                                            fontFamily = MonoFontFamily
                                        )
                                        Text(
                                            text = "${hour.tempC}°C",
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = MonoFontFamily
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoTopGlassStatusStrip(
    badge: CarBrandBadge,
    modelLabel: String,
    licensePlate: String,
    weatherState: WeatherUiState,
    isAutoSpeed: Boolean,
    isRadioPlaying: Boolean,
    webMediaState: WebMediaState,
    activeLayout: AutoHomeLayout,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val weatherText = when (val w = weatherState) {
        is WeatherUiState.Success -> "${w.info.temperatureC}°C • ${w.info.conditionText}"
        WeatherUiState.Loading -> "Hava yükleniyor"
        is WeatherUiState.Error -> w.cached?.let { "${it.temperatureC}°C" } ?: "--°C"
    }
    val isWebPlaying = webMediaState.target == ActiveMediaTarget.WEB_BROWSER && webMediaState.isPlaying

    Surface(
        color = Color(0xFF0A121B).copy(alpha = 0.78f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        shape = CircleShape,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AutoBrandBadgeEmblem(
                badge = badge,
                accent = accents.cyan,
                size = 20.dp
            )
            Text(
                text = modelLabel.ifBlank { badge.label },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (licensePlate.isNotBlank()) {
                Surface(
                    color = Color.White.copy(alpha = 0.10f),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.18f)),
                    shape = RoundedCornerShape(5.dp)
                ) {
                    Text(
                        text = licensePlate,
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(14.dp)
                    .background(Color.White.copy(alpha = 0.14f))
            )

            Icon(
                imageVector = Icons.Rounded.WbCloudy,
                contentDescription = null,
                tint = accents.cyan,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = weatherText,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.90f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.weight(1f))

            if (isWebPlaying) {
                val mediaAccent = if (webMediaState.isMusic) accents.amber else accents.coral
                Surface(
                    color = mediaAccent.copy(alpha = 0.18f),
                    shape = CircleShape
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AnimatedMediaBars(
                            isPlaying = true,
                            accent = mediaAccent,
                            modifier = Modifier.height(11.dp)
                        )
                        Text(
                            text = if (webMediaState.isMusic) "YT Music" else "YouTube",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = mediaAccent,
                            maxLines = 1
                        )
                    }
                }
            } else if (isRadioPlaying) {
                Surface(
                    color = accents.emerald.copy(alpha = 0.18f),
                    shape = CircleShape
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AnimatedMediaBars(
                            isPlaying = true,
                            accent = accents.emerald,
                            modifier = Modifier.height(11.dp)
                        )
                        Text(
                            text = "Radyo",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accents.emerald,
                            maxLines = 1
                        )
                    }
                }
            }

            Surface(
                color = (if (isAutoSpeed) accents.emerald else accents.cyan).copy(alpha = 0.14f),
                shape = CircleShape
            ) {
                Text(
                    text = if (isAutoSpeed) "ARAÇ" else "GPS",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isAutoSpeed) accents.emerald else accents.cyan,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            Text(
                text = activeLayout.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AutoCompactTelemetryStrip(
    avgMax: String,
    distance: String,
    duration: String,
    compass: String,
    altitude: String,
    weatherTemp: String,
    weatherLabel: String,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    Surface(
        color = Color.Transparent,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                listOf(
                    accents.cyan.copy(alpha = 0.35f),
                    Color.White.copy(alpha = 0.12f),
                    accents.emerald.copy(alpha = 0.30f)
                )
            )
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            Color(0xFF0A111A).copy(alpha = 0.94f)
                        )
                    )
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TelemetryStripCell(
                label = "Ort / Maks",
                value = avgMax,
                accent = accents.cyan,
                icon = Icons.Rounded.Speed,
                modifier = Modifier.weight(1f)
            )
            TelemetryStripDivider()
            TelemetryStripCell(
                label = duration,
                value = distance,
                accent = accents.emerald,
                icon = Icons.Rounded.Navigation,
                modifier = Modifier.weight(1f)
            )
            TelemetryStripDivider()
            TelemetryStripCell(
                label = "Rakım $altitude",
                value = compass,
                accent = accents.amber,
                icon = Icons.Rounded.MyLocation,
                modifier = Modifier.weight(0.9f)
            )
            TelemetryStripDivider()
            TelemetryStripCell(
                label = weatherLabel,
                value = weatherTemp,
                accent = accents.cyan,
                icon = Icons.Rounded.WbCloudy,
                modifier = Modifier.weight(0.95f)
            )
        }
    }
}

@Composable
private fun TelemetryStripDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 6.dp)
            .width(1.dp)
            .height(28.dp)
            .background(Color.White.copy(alpha = 0.10f))
    )
}

@Composable
private fun TelemetryStripCell(
    label: String,
    value: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent.copy(alpha = 0.85f),
            modifier = Modifier.size(16.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun AutoMiniMetricCard(
    label: String,
    value: String,
    accent: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
        ),
        border = BorderStroke(1.dp, accents.cardBorder),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent.copy(alpha = 0.72f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun AutoSurfaceTvPlayer(
    channel: TvChannel,
    channels: List<TvChannel>,
    speedKmh: Float,
    actions: AutoSurfaceActions?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accents = LocalCockpitAccents.current
    var isBuffering by remember { mutableStateOf(true) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var showOverlay by remember { mutableStateOf(true) }

    val exoPlayer = remember {
        runCatching {
            val httpFactory = DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15_000)
                .setReadTimeoutMs(15_000)
                .setUserAgent("Mozilla/5.0 (Linux; Android 14) YolDostu/1.0")
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build()
            ExoPlayer.Builder(context)
                .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
                .setAudioAttributes(audioAttributes, true)
                .build()
        }.getOrNull()
    }

    val app = context.applicationContext as? YolDostuApplication
    val isAssistantDucked by (app?.voiceAlertManager?.duckingActive?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) })
    LaunchedEffect(isAssistantDucked, exoPlayer) {
        exoPlayer?.volume = if (isAssistantDucked) 0f else 1f
    }

    DisposableEffect(exoPlayer) {
        val player = exoPlayer
        if (player == null) {
            isBuffering = false
            playbackError = "Video oynatıcı başlatılamadı"
            onDispose { }
        } else {
            val listener = object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    isBuffering = playbackState == Player.STATE_BUFFERING
                    if (playbackState == Player.STATE_READY) {
                        playbackError = null
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    isBuffering = false
                    playbackError = "Yayın yüklenemedi (${error.errorCodeName})"
                }
            }
            player.addListener(listener)
            onDispose {
                runCatching {
                    player.removeListener(listener)
                    player.release()
                }
            }
        }
    }

    LaunchedEffect(channel.id, channel.streamUrl, exoPlayer) {
        val player = exoPlayer ?: return@LaunchedEffect
        playbackError = null
        isBuffering = true
        showOverlay = true
        runCatching {
            val builder = MediaItem.Builder()
                .setMediaId(channel.id)
                .setUri(channel.streamUrl)
            if (channel.streamUrl.contains("m3u8", ignoreCase = true)) {
                builder.setMimeType(MimeTypes.APPLICATION_M3U8)
            }
            player.setMediaItem(builder.build())
            player.prepare()
            player.playWhenReady = true
        }.onFailure { err ->
            isBuffering = false
            playbackError = "Yayın yüklenemedi (${err.localizedMessage ?: "Hata"})"
        }
    }

    LaunchedEffect(showOverlay, channel.id) {
        if (showOverlay) {
            delay(4500L)
            showOverlay = false
        }
    }

    Box(
        modifier = modifier
            .background(Color.Black)
            .clickable { showOverlay = !showOverlay }
    ) {
        var playerViewFailed by remember { mutableStateOf(false) }
        if (!playerViewFailed) {
            AndroidView(
                factory = { ctx ->
                    runCatching {
                        val view = LayoutInflater.from(ctx)
                            .inflate(R.layout.view_auto_player_texture, null, false) as PlayerView
                        view.player = exoPlayer
                        view.useController = false
                        view
                    }.getOrElse { err ->
                        playerViewFailed = true
                        playbackError = "Video yüzeyi açılamadı (${err.localizedMessage ?: "Hata"})"
                        android.view.View(ctx)
                    }
                },
                update = { view -> (view as? PlayerView)?.player = exoPlayer },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (isBuffering && playbackError == null) {
            CircularProgressIndicator(
                color = accents.cyan,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        playbackError?.let { err ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.85f))
                    .padding(18.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = accents.coral,
                    modifier = Modifier.size(38.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = err,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            playbackError = null
                            isBuffering = true
                            runCatching {
                                exoPlayer?.prepare()
                                exoPlayer?.playWhenReady = true
                            }.onFailure { err ->
                                isBuffering = false
                                playbackError = "Yayın yüklenemedi (${err.localizedMessage ?: "Hata"})"
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Yeniden Dene")
                    }
                    OutlinedButton(onClick = { actions?.onToggleTvChannelGrid() }) {
                        Text("Kanallar", color = Color.White)
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showOverlay,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top HUD pills (safe below ActionStrip)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 16.dp, top = 56.dp, end = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = accents.coral,
                        shape = CircleShape
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LiveTv,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "CANLI • ${channel.name}",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = "${speedKmh.roundToInt()} km/s",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelLarge,
                            color = accents.cyan,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }

                // Bottom Overlay Control Bar
                Surface(
                    color = Color.Black.copy(alpha = 0.78f),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledIconButton(
                            onClick = { actions?.onStepTvChannel(-1) },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = Color.White.copy(alpha = 0.14f),
                                contentColor = Color.White
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Önceki kanal")
                        }

                        FilledIconButton(
                            onClick = { actions?.onStepTvChannel(1) },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = Color.White.copy(alpha = 0.14f),
                                contentColor = Color.White
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Sonraki kanal")
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            channels.forEach { item ->
                                val selected = item.id == channel.id
                                FilterChip(
                                    selected = selected,
                                    onClick = { actions?.onSelectTvChannel(item) },
                                    label = { Text(item.name, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = accents.cyan,
                                        selectedLabelColor = Color(0xFF042229),
                                        containerColor = Color.White.copy(alpha = 0.12f),
                                        labelColor = Color.White
                                    )
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { actions?.onToggleTvChannelGrid() },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.GridView, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Kanallar", color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

private enum class AutoAppsSubMode {
    APP_GRID,
    LIVE_MIRROR,
    IN_APP_YOUTUBE,
    IN_APP_YT_MUSIC
}

@Composable
private fun AutoSurfacePhoneAppsView(
    mirrorState: MirrorState,
    phoneApps: List<InstalledAppEntry>,
    speedKmh: Float,
    scrollEvents: SharedFlow<Float>?,
    isAccessibilityReady: Boolean,
    preferMirrorView: Boolean,
    autoRightPanelMode: AutoRightPanelMode = AutoRightPanelMode.AUTO_MEDIA,
    preferredRightPanel: AutoRightPanelContent = AutoRightPanelContent.DEFAULT,
    openBrowserInitially: Boolean = false,
    actions: AutoSurfaceActions?,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    var subMode by remember {
        mutableStateOf(
            when {
                preferMirrorView && mirrorState.isMirroring -> AutoAppsSubMode.LIVE_MIRROR
                openBrowserInitially && preferredRightPanel == AutoRightPanelContent.YOUTUBE -> AutoAppsSubMode.IN_APP_YOUTUBE
                openBrowserInitially && preferredRightPanel == AutoRightPanelContent.YT_MUSIC -> AutoAppsSubMode.IN_APP_YT_MUSIC
                else -> AutoAppsSubMode.APP_GRID
            }
        )
    }

    LaunchedEffect(openBrowserInitially, preferredRightPanel) {
        if (openBrowserInitially) {
            subMode = if (preferredRightPanel == AutoRightPanelContent.YT_MUSIC) {
                AutoAppsSubMode.IN_APP_YT_MUSIC
            } else {
                AutoAppsSubMode.IN_APP_YOUTUBE
            }
        }
    }

    LaunchedEffect(preferMirrorView, mirrorState.isMirroring) {
        if (preferMirrorView && mirrorState.isMirroring) {
            subMode = AutoAppsSubMode.LIVE_MIRROR
        }
    }

    LaunchedEffect(Unit) {
        actions?.onRefreshPhoneApps()
    }

    val isBrowserSubMode = subMode == AutoAppsSubMode.IN_APP_YOUTUBE || subMode == AutoAppsSubMode.IN_APP_YT_MUSIC
    val isFullscreenBrowserView = openBrowserInitially && isBrowserSubMode
    if (isFullscreenBrowserView) {
        val isMusic = subMode == AutoAppsSubMode.IN_APP_YT_MUSIC
        AutoInAppBrowserPane(
            isMusic = isMusic,
            speedKmh = speedKmh,
            scrollEvents = scrollEvents,
            onSwitchMode = { targetMusic ->
                subMode = if (targetMusic) {
                    AutoAppsSubMode.IN_APP_YT_MUSIC
                } else {
                    AutoAppsSubMode.IN_APP_YOUTUBE
                }
            },
            onShowMap = {
                actions?.onSetRightPanelContent(AutoRightPanelContent.MAP)
                actions?.onSelectTab(AutoDashboardScreen.TAB_SPEED)
            },
            onExitToApps = {
                actions?.onSetRightPanelContent(
                    if (isMusic) AutoRightPanelContent.YT_MUSIC else AutoRightPanelContent.YOUTUBE
                )
                actions?.onSelectTab(AutoDashboardScreen.TAB_SPEED)
            },
            cornerRadiusDp = 0f,
            modifier = modifier.fillMaxSize()
        )
        return
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Left Car-Friendly Control Rail
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, accents.cardBorder),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .width(190.dp)
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        actions?.onToggleMirrorView(false)
                        subMode = AutoAppsSubMode.IN_APP_YOUTUBE
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (subMode == AutoAppsSubMode.IN_APP_YOUTUBE) accents.coral else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("YouTube", maxLines = 1)
                }

                Button(
                    onClick = {
                        actions?.onToggleMirrorView(false)
                        subMode = AutoAppsSubMode.IN_APP_YT_MUSIC
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (subMode == AutoAppsSubMode.IN_APP_YT_MUSIC) accents.amber else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (subMode == AutoAppsSubMode.IN_APP_YT_MUSIC) Color.Black else Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.LibraryMusic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("YT Music", maxLines = 1)
                }

                Button(
                    onClick = {
                        actions?.onToggleMirrorView(false)
                        subMode = AutoAppsSubMode.APP_GRID
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (subMode == AutoAppsSubMode.APP_GRID) accents.cyan else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (subMode == AutoAppsSubMode.APP_GRID) Color(0xFF042229) else Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Uygulamalar", maxLines = 1)
                }

                Button(
                    onClick = {
                        actions?.onToggleMirrorView(true)
                        subMode = AutoAppsSubMode.LIVE_MIRROR
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (subMode == AutoAppsSubMode.LIVE_MIRROR) accents.emerald else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (subMode == AutoAppsSubMode.LIVE_MIRROR) Color.Black else Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(
                        if (mirrorState.isMirroring) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Canlı Ekran", maxLines = 1)
                }

                Spacer(modifier = Modifier.weight(1f))

                // Phone Navigation Controls for Mirrored Apps
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledIconButton(
                        onClick = { actions?.onMirrorGlobalAction(0) },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri")
                    }
                    FilledIconButton(
                        onClick = { actions?.onMirrorGlobalAction(1) },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Home, contentDescription = "Ana Ekran")
                    }
                    FilledIconButton(
                        onClick = { actions?.onMirrorGlobalAction(2) },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.ViewCarousel, contentDescription = "Son Uygulamalar")
                    }
                }

                OutlinedButton(
                    onClick = { actions?.onSelectTab(AutoDashboardScreen.TAB_SPEED) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Kokpit", maxLines = 1)
                }
            }
        }

        // Right Main Stage
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, accents.cardBorder),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            when (subMode) {
                AutoAppsSubMode.IN_APP_YOUTUBE, AutoAppsSubMode.IN_APP_YT_MUSIC -> {
                    val isMusic = subMode == AutoAppsSubMode.IN_APP_YT_MUSIC
                    AutoInAppBrowserPane(
                        isMusic = isMusic,
                        speedKmh = speedKmh,
                        scrollEvents = scrollEvents,
                        onSwitchMode = { targetMusic ->
                            subMode = if (targetMusic) {
                                AutoAppsSubMode.IN_APP_YT_MUSIC
                            } else {
                                AutoAppsSubMode.IN_APP_YOUTUBE
                            }
                        },
                        onShowMap = {
                            actions?.onSetRightPanelContent(AutoRightPanelContent.MAP)
                            actions?.onSelectTab(AutoDashboardScreen.TAB_SPEED)
                        },
                        onExpand = { actions?.onOpenBrowserFullscreen(isMusic) },
                        onExitToApps = { subMode = AutoAppsSubMode.APP_GRID },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                AutoAppsSubMode.LIVE_MIRROR -> {
                    AutoInteractiveMirrorPane(
                        mirrorState = mirrorState,
                        isAccessibilityReady = isAccessibilityReady,
                        onTap = { nx, ny -> actions?.onMirrorTap(nx, ny) },
                        onSwipe = { sx, sy, ex, ey -> actions?.onMirrorSwipe(sx, sy, ex, ey) },
                        onRequestStart = { actions?.onRequestMirrorPermissionFromAuto() },
                        onSwitchToApps = { subMode = AutoAppsSubMode.APP_GRID },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                AutoAppsSubMode.APP_GRID -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Telefondaki Uygulamalar (${phoneApps.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (mirrorState.isMirroring) accents.emerald.copy(alpha = 0.16f) else accents.amber.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = if (mirrorState.isMirroring) "Yansıtma Açık" else "Yansıtma Bekliyor",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (mirrorState.isMirroring) accents.emerald else accents.amber,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = accents.cyan.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "İzleme Modu",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accents.cyan,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        if (phoneApps.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Telefondaki uygulamalar taranıyor...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 148.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(phoneApps, key = { it.packageName }) { entry ->
                                    Card(
                                        onClick = {
                                            when (entry.packageName) {
                                                "com.google.android.youtube" -> {
                                                    actions?.onToggleMirrorView(false)
                                                    if (autoRightPanelMode != AutoRightPanelMode.MAP) {
                                                        actions?.onSetRightPanelContent(AutoRightPanelContent.YOUTUBE)
                                                        actions?.onSelectTab(AutoDashboardScreen.TAB_SPEED)
                                                    } else {
                                                        subMode = AutoAppsSubMode.IN_APP_YOUTUBE
                                                    }
                                                }
                                                "com.google.android.apps.youtube.music" -> {
                                                    actions?.onToggleMirrorView(false)
                                                    if (autoRightPanelMode != AutoRightPanelMode.MAP) {
                                                        actions?.onSetRightPanelContent(AutoRightPanelContent.YT_MUSIC)
                                                        actions?.onSelectTab(AutoDashboardScreen.TAB_SPEED)
                                                    } else {
                                                        subMode = AutoAppsSubMode.IN_APP_YT_MUSIC
                                                    }
                                                }
                                                else -> {
                                                    actions?.onLaunchPhoneApp(entry.packageName, entry.label)
                                                    subMode = AutoAppsSubMode.LIVE_MIRROR
                                                }
                                            }
                                        },
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                        ),
                                        border = BorderStroke(
                                            1.dp,
                                            if (entry.isFeatured) accents.cyan.copy(alpha = 0.55f) else accents.cardBorder
                                        ),
                                        shape = MaterialTheme.shapes.medium
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            if (entry.icon != null) {
                                                Image(
                                                    bitmap = entry.icon,
                                                    contentDescription = entry.label,
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                )
                                            } else {
                                                Icon(
                                                    Icons.Rounded.Apps,
                                                    contentDescription = entry.label,
                                                    tint = accents.cyan,
                                                    modifier = Modifier.size(32.dp)
                                                )
                                            }
                                            Text(
                                                text = entry.label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AutoInteractiveMirrorPane(
    mirrorState: MirrorState,
    isAccessibilityReady: Boolean,
    onTap: (normX: Float, normY: Float) -> Unit,
    onSwipe: (startNormX: Float, startNormY: Float, endNormX: Float, endNormY: Float) -> Unit,
    onRequestStart: () -> Unit,
    onSwitchToApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    val frame = mirrorState.latestFrame

    Box(
        modifier = modifier
            .background(Color.Black)
            .onSizeChanged { containerSize = it },
        contentAlignment = Alignment.Center
    ) {
        if (mirrorState.isMirroring && frame != null) {
            var dragStart by remember { mutableStateOf(Offset.Zero) }
            var dragEnd by remember { mutableStateOf(Offset.Zero) }

            fun toNormalized(offset: Offset): Pair<Float, Float>? {
                if (containerSize.width <= 0 || containerSize.height <= 0) return null
                val srcW = frame.width.coerceAtLeast(1).toFloat()
                val srcH = frame.height.coerceAtLeast(1).toFloat()
                val dstW = containerSize.width.toFloat()
                val dstH = containerSize.height.toFloat()
                val scale = minOf(dstW / srcW, dstH / srcH)
                val drawnW = srcW * scale
                val drawnH = srcH * scale
                val left = (dstW - drawnW) / 2f
                val top = (dstH - drawnH) / 2f
                val nx = ((offset.x - left) / drawnW).coerceIn(0f, 1f)
                val ny = ((offset.y - top) / drawnH).coerceIn(0f, 1f)
                return nx to ny
            }

            Image(
                bitmap = frame,
                contentDescription = "Yansıtılan Telefon Ekranı",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(frame.width, frame.height, containerSize) {
                        detectTapGestures { offset ->
                            toNormalized(offset)?.let { (nx, ny) ->
                                onTap(nx, ny)
                            }
                        }
                    }
                    .pointerInput(frame.width, frame.height, containerSize) {
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                dragStart = startOffset
                                dragEnd = startOffset
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                dragEnd += dragAmount
                            },
                            onDragEnd = {
                                val s = toNormalized(dragStart)
                                val e = toNormalized(dragEnd)
                                if (s != null && e != null) {
                                    onSwipe(s.first, s.second, e.first, e.second)
                                }
                            }
                        )
                    }
            )

            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = if (isAccessibilityReady) accents.emerald else accents.amber,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = mirrorState.activeAppLabel ?: "İzleme Modu",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }

            if (mirrorState.isScreenLocked) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.80f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = accents.amber,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Telefon Ekranı Kilitli",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "YolDostu arka planda bağlı kalmaya devam ediyor. Telefonun kilidini açınca yansıtma kaldığı yerden sürer.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Cast,
                    contentDescription = null,
                    tint = accents.cyan,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = "Telefon Ekranını Android Auto'ya Yansıt",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Aşağıdaki butondan veya telefonunuzdan Ekran Yansıtma iznini başlatarak telefon ekranınızı burada görüntüleyebilirsiniz.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onRequestStart,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Telefondan Yansıtmayı Başlat")
                    }
                    OutlinedButton(
                        onClick = onSwitchToApps,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Uygulama Listesi", color = Color.White)
                    }
                }
            }
        }
    }
}

private fun autoWmoIcon(code: Int): ImageVector = when (code) {
    0, 1 -> Icons.Rounded.WbSunny
    2, 3, 45, 48 -> Icons.Rounded.Cloud
    71, 73, 75, 77, 85, 86 -> Icons.Rounded.AcUnit
    95, 96, 99 -> Icons.Rounded.Thunderstorm
    else -> Icons.Rounded.Grain
}

fun formatCompass(bearingDegrees: Float?): String {
    if (bearingDegrees == null) return "--"
    val dirs = listOf("K", "KD", "D", "GD", "G", "GB", "B", "KB")
    val normalized = ((bearingDegrees % 360f) + 360f) % 360f
    val index = ((normalized + 22.5f) / 45f).toInt() % 8
    return "${dirs[index]} (${normalized.roundToInt()}°)"
}
