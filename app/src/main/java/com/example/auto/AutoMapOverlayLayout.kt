package com.example.auto

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EvStation
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsOff
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.LocalPharmacy
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.YolDostuApplication
import com.example.data.local.AutoHomeLayout
import com.example.data.local.MapTileStyle
import com.example.data.local.RoutePinEntity
import com.example.data.navigation.InAppNavigationState
import com.example.data.poi.NearbyPoi
import com.example.data.poi.PoiCategory
import com.example.data.radio.RadioStation
import com.example.location.SolarCalculator
import com.example.location.TelemetryState
import com.example.media.ActiveMediaTarget
import com.example.media.AutoWebMediaBridge
import com.example.media.WebMediaAction
import com.example.media.WebMediaState
import com.example.ui.components.RoutePathCanvas
import com.example.ui.components.TrafficTileCache
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.BronzeCopper
import com.example.ui.theme.BronzeCopperGlow
import com.example.ui.theme.BronzeDarkInk
import com.example.ui.theme.BronzeGold
import com.example.ui.theme.BronzeGoldSoft
import com.example.ui.theme.BronzeMutedText
import com.example.ui.theme.BronzeWarmWhite
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 5. Harita + Medya Ana Ekranı (MAP_OVERLAY)
 * Full-bleed live navigation 3D map with:
 * - Automatic NOAA solar Day/Night switching (manual cinemaNightMode forces night)
 * - Top-left translucent "Nereye?" route builder pill + 6s auto-hiding quick menu with POI pins & parking saver
 * - Live road name & OSM maxspeed pill
 * - Left frosted scrim with source tabs, interactive seek bar & round media controls
 * - Bottom-right enlarged translucent circular obsidian-glass speedometer gauge + GPS/tunnel quality indicator
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AutoMapOverlayHomeLayout(
    telemetry: TelemetryState,
    activeStation: RadioStation?,
    isRadioPlaying: Boolean,
    webMediaState: WebMediaState,
    tileStyle: MapTileStyle,
    headingUp: Boolean,
    pois: List<NearbyPoi>,
    pins: List<RoutePinEntity>,
    navState: InAppNavigationState,
    trafficEnabled: Boolean,
    tomtomApiKey: String,
    cinemaNightMode: Boolean = false,
    actions: AutoSurfaceActions?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext as? YolDostuApplication }
    val accents = LocalCockpitAccents.current
    val gold = if (accents.cyan == Color(0xFF22D3EE)) BronzeGold else accents.cyan
    val coralAlert = Color(0xFFFF6B57)

    // Automatic solar Day/Night theme (cinemaNightMode forces night mode)
    var solarTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(5 * 60_000L)
            solarTick++
        }
    }
    // Map theme override: 0 = Oto (NOAA solar), 1 = Gündüz (Liberty 3D), 2 = Gece (Fiord 3D)
    var mapThemeMode by remember { mutableIntStateOf(0) }
    val isNightTheme = remember(telemetry.lastLatitude, telemetry.lastLongitude, cinemaNightMode, solarTick, mapThemeMode) {
        when (mapThemeMode) {
            1 -> false
            2 -> true
            else -> if (cinemaNightMode) true else !SolarCalculator.isDaytime(telemetry.lastLatitude, telemetry.lastLongitude)
        }
    }

    // Throttled live road name & maxspeed fetch via Overpass API
    LaunchedEffect(telemetry.lastLatitude, telemetry.lastLongitude) {
        val lat = telemetry.lastLatitude ?: return@LaunchedEffect
        val lon = telemetry.lastLongitude ?: return@LaunchedEffect
        if (!lat.isFinite() || !lon.isFinite()) return@LaunchedEffect
        val application = app ?: return@LaunchedEffect
        val info = application.poiRepository.fetchRoadInfo(lat, lon)
        if (info != null) {
            application.telemetryHolder.updateRoadInfo(info.roadName, info.maxSpeedKmh)
        }
    }

    val useWebMedia = webMediaState.target == ActiveMediaTarget.WEB_BROWSER &&
        (webMediaState.hasLoadedSession || webMediaState.isPlaying || webMediaState.title.isNotBlank())

    val mediaSourceLabel = when {
        useWebMedia && webMediaState.isMusic -> "MÜZİK"
        useWebMedia -> "YOUTUBE"
        else -> activeStation?.category?.ifBlank { "RADYO" }?.uppercase() ?: "RADYO"
    }
    val mediaTitle = when {
        useWebMedia -> webMediaState.title.ifBlank { if (webMediaState.isMusic) "YouTube Music" else "YouTube" }
        else -> activeStation?.name ?: "Canlı Radyo"
    }
    val isMediaPlaying = if (useWebMedia) webMediaState.isPlaying else isRadioPlaying
    val statusText = when {
        isMediaPlaying -> "ÇALIYOR"
        useWebMedia && webMediaState.hasLoadedSession -> "DURAKLATILDI"
        else -> "HAZIR"
    }

    // Smoothly interpolate elapsed playback position between WebView JS polls
    var displayPositionMs by remember(webMediaState.title, webMediaState.positionMs) {
        mutableLongStateOf(webMediaState.positionMs.coerceAtLeast(0L))
    }
    LaunchedEffect(useWebMedia, isMediaPlaying, webMediaState.positionMs, webMediaState.durationMs, webMediaState.title) {
        displayPositionMs = webMediaState.positionMs.coerceAtLeast(0L)
        if (useWebMedia && isMediaPlaying && webMediaState.durationMs > 0L) {
            while (displayPositionMs < webMediaState.durationMs) {
                delay(1_000L)
                displayPositionMs = (displayPositionMs + 1_000L).coerceAtMost(webMediaState.durationMs)
            }
        }
    }

    val liveSpeed = telemetry.currentSpeedKmh
    val obdState = app?.obdManager?.state?.collectAsStateWithLifecycle()?.value
    val trafficStatus by TrafficTileCache.status.collectAsStateWithLifecycle()
    val hasTrafficKey = tomtomApiKey.isNotBlank()
    val goldHex = remember(gold) { String.format(Locale.US, "#%06X", 0xFFFFFF and gold.toArgb()) }
    var useFallbackMap by remember { mutableStateOf(false) }
    var is3DMapReady by remember { mutableStateOf(false) }
    var mapRetryCount by remember { mutableIntStateOf(0) }
    var recenterTick by remember { mutableIntStateOf(0) }
    var menuExpanded by remember { mutableStateOf(false) }
    var menuInteractionTick by remember { mutableIntStateOf(0) }
    var activePoiCategory by remember { mutableStateOf<PoiCategory?>(null) }

    val filteredPois = remember(pois, activePoiCategory) {
        val cat = activePoiCategory ?: return@remember emptyList()
        pois.filter { it.category == cat }.take(20)
    }

    LaunchedEffect(menuExpanded, menuInteractionTick) {
        if (menuExpanded) {
            delay(6_000L)
            menuExpanded = false
        }
    }

    // If 3D WebGL map hasn't reported ready within 10s, show the cached OSM map seamlessly
    LaunchedEffect(useFallbackMap, is3DMapReady, mapRetryCount) {
        if (!useFallbackMap && !is3DMapReady) {
            delay(10_000L)
            if (!is3DMapReady) {
                useFallbackMap = true
            }
        }
    }

    // Progressively retry OpenFreeMap 3D when connection returns (30s -> 60s -> 120s, max 3 retries)
    LaunchedEffect(useFallbackMap, mapRetryCount) {
        if (useFallbackMap && mapRetryCount < 3) {
            val backoffMs = 30_000L shl mapRetryCount
            delay(backoffMs)
            mapRetryCount++
            is3DMapReady = false
            useFallbackMap = false
        }
    }

    val map3DAlpha by animateFloatAsState(
        targetValue = if (!useFallbackMap && is3DMapReady) 1f else 0.01f,
        animationSpec = tween(durationMillis = 360),
        label = "auto_3d_map_alpha"
    )

    val togglePoiFilter: (PoiCategory) -> Unit = { cat ->
        menuInteractionTick++
        activePoiCategory = if (activePoiCategory == cat) {
            null
        } else {
            actions?.onRefreshPois(false)
            cat
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(if (isNightTheme) Color(0xFF141317) else Color(0xFFE6EDF5))
            .testTag("auto_map_overlay_layout")
    ) {
        val gaugeDiameter = (minOf(maxWidth.value, maxHeight.value) * 0.68f).coerceIn(205f, 276f).dp
        val leftOverlayMaxWidth = (maxWidth * 0.40f).coerceIn(220.dp, 360.dp)
        val isCompactHeight = maxHeight < 300.dp

        // Layer 1a: Instant zero-key native OpenStreetMap canvas underneath (always visible while 3D loads or on fallback)
        if (useFallbackMap || !is3DMapReady) {
            RoutePathCanvas(
                points = telemetry.livePoints,
                tileStyle = if (isNightTheme) MapTileStyle.DARK else MapTileStyle.STANDARD,
                interactive = true,
                speedLimitKmh = telemetry.speedLimitKmh,
                currentLat = telemetry.lastLatitude,
                currentLon = telemetry.lastLongitude,
                bearingDegrees = telemetry.bearingDegrees,
                headingUp = headingUp,
                onToggleHeadingUp = null,
                onToggleFullscreen = null,
                isFullscreen = true,
                pois = if (activePoiCategory != null) filteredPois else pois,
                routePins = pins,
                navigationRoute = navState.activeRoute?.points.orEmpty(),
                showTrafficLayer = trafficEnabled,
                tomtomApiKey = tomtomApiKey,
                showOverlays = false,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Layer 1b: Free, zero-API-key 3D OpenFreeMap vector map fading in cleanly over the OSM underlay once rendered
        if (!useFallbackMap) {
            AutoOpenFreeMap3DView(
                currentLat = telemetry.lastLatitude,
                currentLon = telemetry.lastLongitude,
                bearingDegrees = telemetry.bearingDegrees,
                headingUp = headingUp,
                navigationRoute = navState.activeRoute?.points.orEmpty(),
                accentHex = goldHex,
                isNightTheme = isNightTheme,
                pois = filteredPois,
                onPoiSelected = { poi ->
                    actions?.onStartNavigationToPoi(poi)
                },
                recenterTick = recenterTick,
                showTrafficLayer = trafficEnabled,
                tomtomApiKey = tomtomApiKey,
                onTrafficStatus = { code -> TrafficTileCache.reportExternalStatus(code) },
                onMapReady = { is3DMapReady = true },
                onMapError = {
                    is3DMapReady = false
                    useFallbackMap = true
                },
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(map3DAlpha)
            )
        }

        if (useFallbackMap || !is3DMapReady) {
            Text(
                text = "© OpenStreetMap",
                fontSize = 9.sp,
                color = if (isNightTheme) Color.White.copy(alpha = 0.50f) else Color.Black.copy(alpha = 0.55f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
            )
        }

        // Layer 2: Seamless warm obsidian-espresso horizontal scrim on left + whisper-thin top vignette
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFF0E0C0B).copy(alpha = if (isNightTheme) 0.90f else 0.78f),
                            0.24f to Color(0xFF110F0E).copy(alpha = if (isNightTheme) 0.62f else 0.44f),
                            0.42f to Color(0xFF12100F).copy(alpha = 0.22f),
                            0.58f to Color.Transparent
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.24f)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF090807).copy(alpha = if (isNightTheme) 0.48f else 0.30f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Layer 3: Top-left "Nereye?" route pill + collapsible auto-hiding (6s) menu cluster + live road/maxspeed pill
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    onClick = { actions?.onToggleNavigationSearch(true) },
                    shape = CircleShape,
                    color = Color(0xFF1A1613).copy(alpha = 0.84f),
                    border = BorderStroke(1.dp, gold.copy(alpha = 0.38f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("auto_map_overlay_where_to_button")
                ) {
                    Row(
                        modifier = Modifier.padding(start = 7.dp, end = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(gold)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = BronzeDarkInk,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = if (navState.activeRoute != null) "Rota" else "Nereye?",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = BronzeWarmWhite,
                            maxLines = 1
                        )
                    }
                }

                // Minimal icon-only auto-hiding menu toggle button
                Surface(
                    onClick = {
                        menuExpanded = !menuExpanded
                        menuInteractionTick++
                    },
                    shape = CircleShape,
                    color = if (menuExpanded) gold.copy(alpha = 0.22f) else Color(0xFF1A1613).copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, if (menuExpanded) gold.copy(alpha = 0.72f) else gold.copy(alpha = 0.28f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("auto_map_overlay_menu_toggle")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (menuExpanded) Icons.Rounded.Close else Icons.Rounded.Menu,
                            contentDescription = if (menuExpanded) "Menüyü kapat" else "Ana menüyü aç",
                            tint = if (menuExpanded) gold else BronzeWarmWhite.copy(alpha = 0.90f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Collapsible horizontal quick-menu bar (auto-hides after 6s)
                AnimatedVisibility(
                    visible = menuExpanded,
                    enter = fadeIn(tween(180)) + expandHorizontally(tween(220)),
                    exit = fadeOut(tween(220)) + shrinkHorizontally(tween(220)),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF14110E).copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, gold.copy(alpha = 0.34f)),
                        shadowElevation = 8.dp,
                        modifier = Modifier.padding(end = 56.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AutoMenuQuickChip(
                                icon = Icons.Rounded.LocalGasStation,
                                label = "Yakıt",
                                tint = Color(0xFFF59E0B),
                                selected = activePoiCategory == PoiCategory.FUEL,
                                testTag = "auto_menu_poi_fuel",
                                onClick = { togglePoiFilter(PoiCategory.FUEL) }
                            )
                            AutoMenuQuickChip(
                                icon = Icons.Rounded.LocalPharmacy,
                                label = "Eczane",
                                tint = Color(0xFF22C55E),
                                selected = activePoiCategory == PoiCategory.PHARMACY,
                                testTag = "auto_menu_poi_pharmacy",
                                onClick = { togglePoiFilter(PoiCategory.PHARMACY) }
                            )
                            AutoMenuQuickChip(
                                icon = Icons.Rounded.LocalParking,
                                label = "Otopark",
                                tint = Color(0xFF38BDF8),
                                selected = activePoiCategory == PoiCategory.PARKING,
                                testTag = "auto_menu_poi_parking",
                                onClick = { togglePoiFilter(PoiCategory.PARKING) }
                            )
                            AutoMenuQuickChip(
                                icon = Icons.Rounded.EvStation,
                                label = "Şarj",
                                tint = Color(0xFF10B981),
                                selected = activePoiCategory == PoiCategory.CHARGING,
                                testTag = "auto_menu_poi_ev",
                                onClick = { togglePoiFilter(PoiCategory.CHARGING) }
                            )
                            AutoMenuQuickChip(
                                icon = Icons.Rounded.LocationOn,
                                label = "Park Kaydet",
                                tint = BronzeGoldSoft,
                                selected = false,
                                testTag = "auto_menu_save_park",
                                onClick = {
                                    menuInteractionTick++
                                    menuExpanded = false
                                    actions?.onSaveParkedCar()
                                }
                            )
                            AutoMenuQuickChip(
                                icon = Icons.Rounded.Radio,
                                label = "Radyo",
                                tint = BronzeWarmWhite,
                                selected = false,
                                testTag = "auto_menu_chip_radio",
                                onClick = {
                                    menuInteractionTick++
                                    menuExpanded = false
                                    actions?.onSelectTab(AutoDashboardScreen.TAB_RADIO)
                                }
                            )
                            AutoMenuQuickChip(
                                icon = Icons.Rounded.MusicNote,
                                label = "YT Müzik",
                                tint = Color(0xFFFF6E73),
                                selected = useWebMedia && webMediaState.isMusic,
                                testTag = "auto_menu_chip_yt_music",
                                onClick = {
                                    menuInteractionTick++
                                    menuExpanded = false
                                    actions?.onOpenBrowserFullscreen(true)
                                }
                            )
                            AutoMenuQuickChip(
                                icon = Icons.Rounded.PlayCircle,
                                label = "YouTube",
                                tint = Color(0xFFFF5A5F),
                                selected = useWebMedia && !webMediaState.isMusic,
                                testTag = "auto_menu_chip_youtube",
                                onClick = {
                                    menuInteractionTick++
                                    menuExpanded = false
                                    actions?.onOpenBrowserFullscreen(false)
                                }
                            )
                            AutoMenuQuickChip(
                                icon = Icons.Rounded.Tv,
                                label = "TV",
                                tint = BronzeWarmWhite,
                                selected = false,
                                testTag = "auto_menu_chip_tv",
                                onClick = {
                                    menuInteractionTick++
                                    menuExpanded = false
                                    actions?.onSelectTab(AutoDashboardScreen.TAB_TV)
                                }
                            )
                            AutoMenuQuickChip(
                                icon = Icons.Rounded.Cloud,
                                label = "Hava",
                                tint = Color(0xFFFFD166),
                                selected = false,
                                testTag = "auto_menu_chip_weather",
                                onClick = {
                                    menuInteractionTick++
                                    menuExpanded = false
                                    actions?.onSelectTab(AutoDashboardScreen.TAB_WEATHER)
                                }
                            )
                            AutoMenuQuickChip(
                                icon = Icons.Rounded.Speed,
                                label = if (obdState?.isConnected == true) "OBD✓" else "OBD",
                                tint = if (obdState?.isConnected == true) Color(0xFF10B981) else BronzeWarmWhite,
                                selected = obdState?.isConnected == true,
                                testTag = "auto_menu_chip_obd",
                                onClick = {
                                    menuInteractionTick++
                                    menuExpanded = false
                                    actions?.onSelectTab(AutoDashboardScreen.TAB_OBD)
                                }
                            )
                            AutoMenuQuickChip(
                                icon = Icons.Rounded.Traffic,
                                label = if (trafficEnabled && hasTrafficKey) "Trafik✓" else "Trafik",
                                tint = when {
                                    trafficEnabled && hasTrafficKey && !trafficStatus.authError -> Color(0xFF10B981)
                                    trafficEnabled && (!hasTrafficKey || trafficStatus.authError) -> Color(0xFFF59E0B)
                                    else -> BronzeWarmWhite
                                },
                                selected = trafficEnabled && hasTrafficKey,
                                testTag = "auto_map_overlay_traffic_chip",
                                onClick = {
                                    menuInteractionTick++
                                    actions?.onToggleTrafficLayer()
                                }
                            )
                            AutoMenuQuickChip(
                                icon = if (headingUp) Icons.Rounded.Explore else Icons.Rounded.MyLocation,
                                label = if (headingUp) "Yön↑" else "Kuzey",
                                tint = if (headingUp) gold else BronzeWarmWhite,
                                selected = headingUp,
                                testTag = "auto_map_overlay_compass_button",
                                onClick = {
                                    menuInteractionTick++
                                    recenterTick += 1
                                    actions?.onToggleHeadingUp()
                                }
                            )
                            AutoMenuQuickChip(
                                icon = when (mapThemeMode) {
                                    1 -> Icons.Rounded.LightMode
                                    2 -> Icons.Rounded.DarkMode
                                    else -> Icons.Rounded.BrightnessAuto
                                },
                                label = when (mapThemeMode) {
                                    1 -> "Gündüz"
                                    2 -> "Gece"
                                    else -> "Oto"
                                },
                                tint = when (mapThemeMode) {
                                    1 -> Color(0xFFFFD166)
                                    2 -> Color(0xFF93C5FD)
                                    else -> gold
                                },
                                selected = mapThemeMode != 0,
                                testTag = "auto_map_overlay_theme_toggle",
                                onClick = {
                                    menuInteractionTick++
                                    mapThemeMode = (mapThemeMode + 1) % 3
                                }
                            )
                            AutoMenuQuickChip(
                                icon = Icons.Rounded.GridView,
                                label = "Düzen",
                                tint = gold,
                                selected = false,
                                testTag = "auto_map_overlay_menu_button",
                                onClick = {
                                    menuInteractionTick++
                                    menuExpanded = false
                                    actions?.onToggleMainMenu(true)
                                }
                            )
                        }
                    }
                }
            }

            // Live road name + active POI filter indicator row
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                telemetry.currentRoadName?.takeIf { it.isNotBlank() }?.let { road ->
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF14110E).copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, BronzeWarmWhite.copy(alpha = 0.18f)),
                        modifier = Modifier.testTag("auto_map_overlay_road_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Navigation,
                                contentDescription = null,
                                tint = gold,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = road,
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = BronzeWarmWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 220.dp)
                            )
                            telemetry.autoDetectedSpeedLimitKmh?.let { autoLimit ->
                                Text(
                                    text = "• $autoLimit",
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = gold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                activePoiCategory?.let { cat ->
                    Surface(
                        onClick = { activePoiCategory = null },
                        shape = CircleShape,
                        color = gold.copy(alpha = 0.24f),
                        border = BorderStroke(1.dp, gold.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("auto_map_overlay_active_poi_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${cat.label} (${filteredPois.size})",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = BronzeWarmWhite,
                                maxLines = 1
                            )
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Filtreyi kaldır",
                                tint = BronzeWarmWhite,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                if (trafficEnabled && (!hasTrafficKey || trafficStatus.authError)) {
                    Surface(
                        onClick = { actions?.onToggleTrafficLayer() },
                        shape = CircleShape,
                        color = Color(0xFF14110E).copy(alpha = 0.80f),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.55f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("auto_map_overlay_traffic_status_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Traffic,
                                contentDescription = null,
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (trafficStatus.authError) "TomTom anahtar hatası" else "Trafik için TomTom anahtarı gerekli",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                color = BronzeWarmWhite,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (navState.activeRoute != null) {
                AutoTurnGuidanceBanner(
                    navState = navState,
                    compact = true,
                    onCancelRoute = { actions?.onCancelNavigationRoute() },
                    modifier = Modifier.widthIn(max = 420.dp)
                )
            }
        }

        // Layer 4: Minimal floating left Now-Playing overlay (source selector lives in auto-hiding menu)
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .widthIn(max = leftOverlayMaxWidth)
                .padding(
                    start = 24.dp,
                    end = 16.dp,
                    bottom = if (isCompactHeight) 18.dp else 26.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 10.dp)
        ) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        if (useWebMedia) {
                            actions?.onOpenBrowserFullscreen(webMediaState.isMusic)
                        } else {
                            actions?.onSelectTab(AutoDashboardScreen.TAB_RADIO)
                        }
                    }
                    .padding(vertical = 2.dp)
                    .testTag("auto_map_overlay_media_info"),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = mediaSourceLabel,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = gold.copy(alpha = 0.92f),
                    letterSpacing = 1.6.sp,
                    maxLines = 1
                )

                Text(
                    text = mediaTitle,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isCompactHeight) 22.sp else 27.sp,
                    lineHeight = if (isCompactHeight) 26.sp else 31.sp,
                    color = BronzeWarmWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    val dotColor by animateColorAsState(
                        targetValue = if (isMediaPlaying) Color(0xFFFF5A5F) else Color(0xFF9C938B),
                        animationSpec = tween(220),
                        label = "map_overlay_media_dot"
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = statusText,
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = if (isMediaPlaying) Color(0xFFFF6E73) else BronzeMutedText,
                        letterSpacing = 1.3.sp,
                        maxLines = 1
                    )
                }
            }

            // Interactive seekable progress bar for YouTube / YT Music; subtle shimmer for Radio
            if (useWebMedia && webMediaState.durationMs > 0L) {
                MapOverlayMediaProgressBar(
                    positionMs = displayPositionMs,
                    durationMs = webMediaState.durationMs,
                    accent = gold,
                    onSeekToMs = { targetMs ->
                        displayPositionMs = targetMs
                        AutoWebMediaBridge.seekToMs(targetMs)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                MapOverlayLiveStreamBar(
                    isPlaying = isMediaPlaying,
                    accent = gold,
                    modifier = Modifier.fillMaxWidth(0.78f)
                )
            }

            Spacer(modifier = Modifier.height(if (isCompactHeight) 2.dp else 6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OverlayRoundMediaButton(
                    icon = Icons.Rounded.SkipPrevious,
                    contentDescription = "Önceki",
                    containerColor = Color(0xFF28221D).copy(alpha = 0.72f),
                    borderColor = BronzeWarmWhite.copy(alpha = 0.16f),
                    iconTint = BronzeWarmWhite,
                    diameter = if (isCompactHeight) 50.dp else 54.dp,
                    iconSize = 26.dp,
                    onClick = {
                        if (useWebMedia) {
                            AutoWebMediaBridge.executeAction(WebMediaAction.PREVIOUS)
                        } else {
                            actions?.onStepRadio(-1)
                        }
                    },
                    testTag = "auto_map_overlay_prev_button"
                )
                OverlayRoundMediaButton(
                    icon = if (isMediaPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isMediaPlaying) "Duraklat" else "Oynat",
                    containerColor = gold,
                    borderColor = BronzeGoldSoft.copy(alpha = 0.50f),
                    iconTint = BronzeDarkInk,
                    diameter = if (isCompactHeight) 62.dp else 68.dp,
                    iconSize = 32.dp,
                    onClick = {
                        if (useWebMedia) {
                            AutoWebMediaBridge.executeAction(WebMediaAction.PLAY_PAUSE)
                        } else {
                            actions?.onToggleRadioPlayPause()
                        }
                    },
                    testTag = "auto_map_overlay_play_pause_button"
                )
                OverlayRoundMediaButton(
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = "Sonraki",
                    containerColor = Color(0xFF28221D).copy(alpha = 0.72f),
                    borderColor = BronzeWarmWhite.copy(alpha = 0.16f),
                    iconTint = BronzeWarmWhite,
                    diameter = if (isCompactHeight) 50.dp else 54.dp,
                    iconSize = 26.dp,
                    onClick = {
                        if (useWebMedia) {
                            AutoWebMediaBridge.executeAction(WebMediaAction.NEXT)
                        } else {
                            actions?.onStepRadio(1)
                        }
                    },
                    testTag = "auto_map_overlay_next_button"
                )
            }
        }

        // Layer 5: Bottom-right GPS/tunnel quality pill + larger translucent circular obsidian-glass speedometer gauge
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (telemetry.isTunnelHold || telemetry.isGpsSignalWeak) {
                val badgeColor = when {
                    telemetry.isTunnelHold -> Color(0xFFF59E0B)
                    else -> coralAlert
                }
                val badgeText = when {
                    telemetry.isTunnelHold -> "Tünel Modu"
                    else -> "GPS Zayıf"
                }
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF14110E).copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("auto_map_overlay_gps_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (telemetry.isTunnelHold || telemetry.isGpsSignalWeak) Icons.Rounded.GpsOff else Icons.Rounded.GpsFixed,
                            contentDescription = badgeText,
                            tint = badgeColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = badgeText,
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = BronzeWarmWhite,
                            maxLines = 1
                        )
                    }
                }
            }

            MapOverlayCircularSpeedGauge(
                speedKmh = liveSpeed,
                speedLimitKmh = telemetry.speedLimitKmh,
                accent = gold,
                alertColor = coralAlert,
                rpm = if (obdState?.isConnected == true) obdState.snapshot.rpm else null,
                shiftAdvice = if (obdState?.isConnected == true) obdState.ecoMetrics.shiftAdvice else com.example.obd.ObdShiftAdvice.NONE,
                coolantTempC = if (obdState?.isConnected == true) obdState.snapshot.coolantTempC else null,
                batteryVoltage = if (obdState?.isConnected == true) obdState.snapshot.batteryVoltage else null,
                onClick = { actions?.onSetAutoHomeLayout(AutoHomeLayout.CLASSIC_SPLIT) },
                modifier = Modifier.size(gaugeDiameter)
            )
        }
    }
}

@Composable
private fun MapOverlayMediaProgressBar(
    positionMs: Long,
    durationMs: Long,
    accent: Color,
    onSeekToMs: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val progress = if (isDragging) {
        dragFraction
    } else {
        (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = if (isDragging) 0 else 320),
        label = "map_overlay_progress"
    )
    val shownPosMs = if (isDragging) (dragFraction * safeDuration).toLong() else positionMs

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .testTag("auto_map_overlay_seek_bar")
                .pointerInput(safeDuration) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onSeekToMs((frac * safeDuration).toLong())
                    }
                }
                .pointerInput(safeDuration) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            dragFraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragFraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            isDragging = false
                            onSeekToMs((dragFraction * safeDuration).toLong())
                        },
                        onDragCancel = {
                            isDragging = false
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
            ) {
                val y = size.height * 0.5f
                val xEnd = size.width * animatedProgress
                drawLine(
                    color = BronzeWarmWhite.copy(alpha = 0.22f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 3.2f,
                    cap = StrokeCap.Round
                )
                if (xEnd > 0.5f) {
                    drawLine(
                        brush = Brush.horizontalGradient(listOf(BronzeCopper, accent, BronzeGoldSoft)),
                        start = Offset(0f, y),
                        end = Offset(xEnd, y),
                        strokeWidth = 3.8f,
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(
                    color = accent.copy(alpha = if (isDragging) 0.52f else 0.30f),
                    radius = if (isDragging) 11f else 8f,
                    center = Offset(xEnd, y)
                )
                drawCircle(
                    color = BronzeGoldSoft,
                    radius = if (isDragging) 6f else 4.8f,
                    center = Offset(xEnd, y)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatShortTimeMs(shownPosMs),
                style = TextStyle(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp,
                    color = BronzeWarmWhite.copy(alpha = 0.80f),
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1
            )
            Text(
                text = formatShortTimeMs(durationMs),
                style = TextStyle(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp,
                    color = BronzeWarmWhite.copy(alpha = 0.62f),
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MapOverlayLiveStreamBar(
    isPlaying: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "live_radio_shimmer")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "live_radio_phase"
    )

    Canvas(modifier = modifier.height(6.dp)) {
        val y = size.height * 0.5f
        drawLine(
            color = BronzeWarmWhite.copy(alpha = 0.20f),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 3.2f,
            cap = StrokeCap.Round
        )
        if (isPlaying) {
            val segW = size.width * 0.32f
            val startX = (size.width + segW) * phase - segW
            val clampedStart = startX.coerceIn(0f, size.width)
            val clampedEnd = (startX + segW).coerceIn(0f, size.width)
            if (clampedEnd > clampedStart) {
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, accent, Color.Transparent),
                        startX = startX,
                        endX = startX + segW
                    ),
                    start = Offset(clampedStart, y),
                    end = Offset(clampedEnd, y),
                    strokeWidth = 4.2f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun OverlayRoundMediaButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    borderColor: Color,
    iconTint: Color,
    diameter: Dp,
    iconSize: Dp,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 6.dp,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(diameter)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
private fun MapOverlayCircularSpeedGauge(
    speedKmh: Float,
    speedLimitKmh: Int,
    accent: Color,
    alertColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    maxScaleKmh: Float = 220f,
    rpm: Int? = null,
    shiftAdvice: com.example.obd.ObdShiftAdvice = com.example.obd.ObdShiftAdvice.NONE,
    coolantTempC: Int? = null,
    batteryVoltage: Float? = null
) {
    val clampedSpeed = speedKmh.coerceAtLeast(0f)
    val roundedSpeed = clampedSpeed.roundToInt()
    val isOverLimit = speedLimitKmh > 0 && clampedSpeed > speedLimitKmh
    val animatedSpeed by animateFloatAsState(
        targetValue = clampedSpeed.coerceAtMost(maxScaleKmh),
        animationSpec = tween(durationMillis = 220),
        label = "map_overlay_speed_arc"
    )
    val animatedRpm by animateFloatAsState(
        targetValue = (rpm ?: 0).coerceIn(0, 7000).toFloat(),
        animationSpec = tween(durationMillis = 160),
        label = "map_overlay_rpm_arc"
    )
    val shiftColor = when (shiftAdvice) {
        com.example.obd.ObdShiftAdvice.REDLINE -> Color(0xFFFF4D4F)
        com.example.obd.ObdShiftAdvice.SHIFT_UP -> Color(0xFFF59E0B)
        com.example.obd.ObdShiftAdvice.OPTIMAL -> Color(0xFF10B981)
        com.example.obd.ObdShiftAdvice.NONE -> accent.copy(alpha = 0.72f)
    }
    val activeColor by animateColorAsState(
        targetValue = if (isOverLimit) alertColor else accent,
        animationSpec = tween(durationMillis = 240),
        label = "map_overlay_speed_color"
    )

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = "Hız $roundedSpeed kilometre saat. Klasik kokpit için dokunun."
            }
            .testTag("auto_map_overlay_speed_gauge")
    ) {
        val dialSize = minOf(maxWidth.value, maxHeight.value)
        val speedSp = (dialSize * 0.31f).coerceIn(58f, 86f).sp
        val unitSp = (dialSize * 0.082f).coerceIn(14f, 20f).sp
        val badgeSize = (dialSize * 0.17f).coerceIn(32f, 42f).dp

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val outerR = minOf(w, h) * 0.49f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF14110E).copy(alpha = 0.66f),
                        Color(0xFF0E0C0A).copy(alpha = 0.50f),
                        (if (isOverLimit) alertColor else BronzeCopperGlow).copy(alpha = if (isOverLimit) 0.28f else 0.16f)
                    ),
                    center = Offset(cx, cy),
                    radius = outerR
                ),
                radius = outerR,
                center = Offset(cx, cy)
            )

            drawCircle(
                color = if (isOverLimit) alertColor.copy(alpha = 0.62f) else BronzeWarmWhite.copy(alpha = 0.28f),
                radius = outerR,
                center = Offset(cx, cy),
                style = Stroke(width = 2f)
            )

            val startAngle = 140f
            val sweepTotal = 260f
            val progress = (animatedSpeed / maxScaleKmh).coerceIn(0f, 1f)
            val activeSweep = sweepTotal * progress
            val arcRadius = outerR * 0.85f
            val trackStroke = (outerR * 0.088f).coerceIn(5f, 10f)
            val arcTopLeft = Offset(cx - arcRadius, cy - arcRadius)
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)

            drawArc(
                color = BronzeWarmWhite.copy(alpha = 0.18f),
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = trackStroke, cap = StrokeCap.Round)
            )

            val tickCount = 20
            val innerBase = arcRadius - trackStroke * 0.9f
            for (i in 0..tickCount) {
                val frac = i / tickCount.toFloat()
                val angleRad = (startAngle + sweepTotal * frac) * (PI / 180.0)
                val isMajor = i % 2 == 0
                val tickLen = if (isMajor) outerR * 0.115f else outerR * 0.062f
                val isLit = frac <= progress && progress > 0.005f
                val isOverTick = speedLimitKmh > 0 && (frac * maxScaleKmh) > speedLimitKmh
                val tickColor = when {
                    isLit && isOverTick -> alertColor
                    isLit -> accent
                    isOverTick -> alertColor.copy(alpha = 0.36f)
                    isMajor -> BronzeWarmWhite.copy(alpha = 0.58f)
                    else -> BronzeWarmWhite.copy(alpha = 0.30f)
                }
                val x1 = cx + (innerBase * cos(angleRad)).toFloat()
                val y1 = cy + (innerBase * sin(angleRad)).toFloat()
                val x2 = cx + ((innerBase - tickLen) * cos(angleRad)).toFloat()
                val y2 = cy + ((innerBase - tickLen) * sin(angleRad)).toFloat()
                drawLine(
                    color = tickColor,
                    start = Offset(x1, y1),
                    end = Offset(x2, y2),
                    strokeWidth = if (isMajor) 2.6f else 1.5f,
                    cap = StrokeCap.Round
                )
            }

            if (activeSweep > 0.6f) {
                drawArc(
                    brush = Brush.linearGradient(
                        colors = if (isOverLimit) listOf(accent, alertColor) else listOf(BronzeCopper, accent, BronzeGoldSoft),
                        start = Offset(cx - arcRadius, cy + arcRadius * 0.3f),
                        end = Offset(cx + arcRadius, cy - arcRadius * 0.3f)
                    ),
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = trackStroke, cap = StrokeCap.Round)
                )
            }

            // Concentric outer RPM & shift-light arc (shown only when real OBD RPM is connected)
            if (rpm != null) {
                val rpmRadius = outerR * 0.945f
                val rpmTopLeft = Offset(cx - rpmRadius, cy - rpmRadius)
                val rpmSize = Size(rpmRadius * 2f, rpmRadius * 2f)
                val rpmStroke = (outerR * 0.036f).coerceIn(2.5f, 5f)
                val rpmSweep = sweepTotal * (animatedRpm / 7000f).coerceIn(0f, 1f)
                drawArc(
                    color = BronzeWarmWhite.copy(alpha = 0.14f),
                    startAngle = startAngle,
                    sweepAngle = sweepTotal,
                    useCenter = false,
                    topLeft = rpmTopLeft,
                    size = rpmSize,
                    style = Stroke(width = rpmStroke, cap = StrokeCap.Round)
                )
                if (rpmSweep > 0.5f) {
                    drawArc(
                        color = shiftColor,
                        startAngle = startAngle,
                        sweepAngle = rpmSweep,
                        useCenter = false,
                        topLeft = rpmTopLeft,
                        size = rpmSize,
                        style = Stroke(width = rpmStroke, cap = StrokeCap.Round)
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(bottom = 8.dp)
        ) {
            if (rpm != null) {
                Text(
                    text = if (shiftAdvice == com.example.obd.ObdShiftAdvice.SHIFT_UP || shiftAdvice == com.example.obd.ObdShiftAdvice.REDLINE) {
                        "VİTES↑ $rpm"
                    } else {
                        "$rpm RPM"
                    },
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = shiftColor,
                    maxLines = 1
                )
            }
            Text(
                text = "$roundedSpeed",
                style = TextStyle(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = speedSp,
                    lineHeight = speedSp,
                    color = if (isOverLimit) alertColor else BronzeWarmWhite,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1
            )
            Text(
                text = "km/s",
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = unitSp,
                color = activeColor,
                letterSpacing = 1.2.sp,
                maxLines = 1
            )
            if (coolantTempC != null || batteryVoltage != null) {
                val extra = buildString {
                    coolantTempC?.let { append("${it}°") }
                    if (coolantTempC != null && batteryVoltage != null) append(" • ")
                    batteryVoltage?.let { append(String.format(Locale.US, "%.1fV", it)) }
                }
                Text(
                    text = extra,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 9.sp,
                    color = if ((coolantTempC ?: 0) >= 100) alertColor else BronzeWarmWhite.copy(alpha = 0.78f),
                    maxLines = 1
                )
            }
        }

        if (speedLimitKmh > 0) {
            Surface(
                shape = CircleShape,
                color = Color(0xFFF6F2EC).copy(alpha = 0.94f),
                border = BorderStroke(
                    width = 2.8.dp,
                    color = if (isOverLimit) alertColor else Color(0xFFD94A38)
                ),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp)
                    .size(badgeSize)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "$speedLimitKmh",
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = if (speedLimitKmh >= 100) 11.sp else 13.sp,
                        color = Color(0xFF191410),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun AutoMenuQuickChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) tint.copy(alpha = 0.20f) else Color.Transparent,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(42.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                fontFamily = DisplayFontFamily,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 12.sp,
                color = BronzeWarmWhite,
                maxLines = 1
            )
        }
    }
}

private fun formatShortTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%d:%02d", mins, secs)
    }
}
