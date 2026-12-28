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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AutoHomeLayout
import com.example.data.local.MapTileStyle
import com.example.data.local.RoutePinEntity
import com.example.data.navigation.InAppNavigationState
import com.example.data.poi.NearbyPoi
import com.example.data.radio.RadioStation
import com.example.location.TelemetryState
import com.example.media.ActiveMediaTarget
import com.example.media.AutoWebMediaBridge
import com.example.media.WebMediaAction
import com.example.media.WebMediaState
import com.example.ui.components.RoutePathCanvas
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
 * Full-bleed live navigation map with:
 * - Top-left translucent "Nereye?" route builder pill
 * - Left frosted scrim with floating Now-Playing controls (YouTube / YT Music / Radio)
 * - Bottom-right translucent circular obsidian-glass speedometer gauge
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
    actions: AutoSurfaceActions?,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val gold = if (accents.cyan == Color(0xFF22D3EE)) BronzeGold else accents.cyan
    val coralAlert = Color(0xFFFF6B57)

    val useWebMedia = webMediaState.target == ActiveMediaTarget.WEB_BROWSER &&
        (webMediaState.hasLoadedSession || webMediaState.isPlaying || webMediaState.title.isNotBlank())

    val mediaSourceLabel = when {
        useWebMedia && webMediaState.isMusic -> "YT MUSIC"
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

    val liveSpeed = telemetry.carHardwareSpeedKmh ?: telemetry.currentSpeedKmh
    val goldHex = remember(gold) { String.format(Locale.US, "#%06X", 0xFFFFFF and gold.toArgb()) }
    var useFallbackMap by remember { mutableStateOf(false) }
    var is3DMapReady by remember { mutableStateOf(false) }
    var recenterTick by remember { mutableIntStateOf(0) }
    var menuExpanded by remember { mutableStateOf(false) }
    var menuInteractionTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(menuExpanded, menuInteractionTick) {
        if (menuExpanded) {
            delay(6_000L)
            menuExpanded = false
        }
    }

    LaunchedEffect(useFallbackMap, is3DMapReady) {
        if (!useFallbackMap && !is3DMapReady) {
            delay(8_000L)
            if (!is3DMapReady) {
                useFallbackMap = true
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF182030))
            .testTag("auto_map_overlay_layout")
    ) {
        val gaugeDiameter = (minOf(maxWidth.value, maxHeight.value) * 0.68f).coerceIn(205f, 276f).dp
        val leftOverlayMaxWidth = (maxWidth * 0.40f).coerceIn(220.dp, 360.dp)
        val isCompactHeight = maxHeight < 300.dp

        // Layer 1: Full-bleed 3D OpenFreeMap night navigation view (automatic fallback to fixed RoutePathCanvas)
        if (!useFallbackMap) {
            AutoOpenFreeMap3DView(
                currentLat = telemetry.lastLatitude,
                currentLon = telemetry.lastLongitude,
                bearingDegrees = telemetry.bearingDegrees,
                headingUp = headingUp,
                navigationRoute = navState.activeRoute?.points.orEmpty(),
                accentHex = goldHex,
                recenterTick = recenterTick,
                onMapReady = { is3DMapReady = true },
                onMapError = { useFallbackMap = true },
                modifier = Modifier.fillMaxSize()
            )
        }
        if (useFallbackMap || !is3DMapReady) {
            RoutePathCanvas(
                points = telemetry.livePoints,
                tileStyle = tileStyle,
                interactive = true,
                speedLimitKmh = telemetry.speedLimitKmh,
                currentLat = telemetry.lastLatitude,
                currentLon = telemetry.lastLongitude,
                bearingDegrees = telemetry.bearingDegrees,
                headingUp = headingUp,
                onToggleHeadingUp = null,
                onToggleFullscreen = null,
                isFullscreen = true,
                pois = pois,
                routePins = pins,
                navigationRoute = navState.activeRoute?.points.orEmpty(),
                showTrafficLayer = trafficEnabled,
                tomtomApiKey = tomtomApiKey,
                showOverlays = false,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Layer 2: Seamless frosted-obsidian horizontal scrim on left + whisper-thin top vignette
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFF0A0908).copy(alpha = 0.84f),
                            0.24f to Color(0xFF0C0B0A).copy(alpha = 0.50f),
                            0.40f to Color(0xFF0C0B0A).copy(alpha = 0.16f),
                            0.54f to Color.Transparent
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
                            Color(0xFF090807).copy(alpha = 0.48f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Layer 3: Top-left "Nereye?" route pill + collapsible auto-hiding (6s) menu cluster
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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

                // Auto-hiding left menu toggle button
                Surface(
                    onClick = {
                        menuExpanded = !menuExpanded
                        menuInteractionTick++
                    },
                    shape = CircleShape,
                    color = if (menuExpanded) gold.copy(alpha = 0.22f) else Color(0xFF1A1613).copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, if (menuExpanded) gold.copy(alpha = 0.72f) else gold.copy(alpha = 0.32f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("auto_map_overlay_menu_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (menuExpanded) Icons.Rounded.Close else Icons.Rounded.Menu,
                            contentDescription = if (menuExpanded) "Menüyü kapat" else "Ana menüyü aç",
                            tint = if (menuExpanded) gold else BronzeWarmWhite,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Menü",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = BronzeWarmWhite,
                            maxLines = 1
                        )
                    }
                }

                // Collapsible horizontal quick-menu bar (auto-hides after 6 seconds of inactivity)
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
                                icon = Icons.Rounded.Speed,
                                label = "Km",
                                tint = gold,
                                selected = true,
                                testTag = "auto_menu_chip_speed",
                                onClick = {
                                    menuInteractionTick++
                                    menuExpanded = false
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

            if (navState.activeRoute != null) {
                AutoTurnGuidanceBanner(
                    navState = navState,
                    compact = true,
                    onCancelRoute = { actions?.onCancelNavigationRoute() },
                    modifier = Modifier.widthIn(max = 420.dp)
                )
            }
        }

        // Layer 4: Left floating semi-transparent Now-Playing overlay with Radyo / YT Müzik / YouTube tabs
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .widthIn(max = leftOverlayMaxWidth)
                .padding(
                    start = 22.dp,
                    end = 16.dp,
                    bottom = if (isCompactHeight) 16.dp else 24.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 12.dp)
        ) {
            // Quick media source switcher pills
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OverlayMediaSourcePill(
                    label = "Radyo",
                    active = !useWebMedia,
                    activeColor = gold,
                    testTag = "auto_map_overlay_source_radio",
                    onClick = {
                        if (useWebMedia) {
                            AutoWebMediaBridge.stopAndHandOffToRadio()
                            actions?.onToggleRadioPlayPause()
                        } else {
                            actions?.onSelectTab(AutoDashboardScreen.TAB_RADIO)
                        }
                    }
                )
                OverlayMediaSourcePill(
                    label = "YT Müzik",
                    active = useWebMedia && webMediaState.isMusic,
                    activeColor = Color(0xFFFF5A5F),
                    testTag = "auto_map_overlay_source_ytmusic",
                    onClick = {
                        if (webMediaState.hasLoadedSession && webMediaState.isMusic && (!useWebMedia || !webMediaState.isPlaying)) {
                            AutoWebMediaBridge.executeAction(WebMediaAction.PLAY)
                        } else {
                            actions?.onOpenBrowserFullscreen(true)
                        }
                    }
                )
                OverlayMediaSourcePill(
                    label = "YouTube",
                    active = useWebMedia && !webMediaState.isMusic,
                    activeColor = Color(0xFFFF4D4F),
                    testTag = "auto_map_overlay_source_youtube",
                    onClick = {
                        if (webMediaState.hasLoadedSession && !webMediaState.isMusic && (!useWebMedia || !webMediaState.isPlaying)) {
                            AutoWebMediaBridge.executeAction(WebMediaAction.PLAY)
                        } else {
                            actions?.onOpenBrowserFullscreen(false)
                        }
                    }
                )
            }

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
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = BronzeWarmWhite.copy(alpha = 0.78f),
                    letterSpacing = 1.6.sp,
                    maxLines = 1
                )

                Text(
                    text = mediaTitle,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isCompactHeight) 22.sp else 26.sp,
                    lineHeight = if (isCompactHeight) 26.sp else 30.sp,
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
                        targetValue = when {
                            isMediaPlaying && useWebMedia -> Color(0xFFFF5A5F)
                            isMediaPlaying -> accents.emerald
                            else -> Color(0xFF9C938B)
                        },
                        animationSpec = tween(220),
                        label = "map_overlay_media_dot"
                    )
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = statusText,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = if (isMediaPlaying && useWebMedia) Color(0xFFFF6E73)
                        else if (isMediaPlaying) accents.emerald
                        else BronzeMutedText,
                        letterSpacing = 1.2.sp,
                        maxLines = 1
                    )
                }
            }

            // Progress bar (real time for YouTube / YT Music; subtle live indicator line for Radio)
            if (useWebMedia && webMediaState.durationMs > 0L) {
                MapOverlayMediaProgressBar(
                    positionMs = displayPositionMs,
                    durationMs = webMediaState.durationMs,
                    accent = gold,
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

            // Glove-friendly Prev / Play-Pause / Next round controls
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

        // Layer 5: Bottom-right larger translucent circular obsidian-glass speedometer gauge
        MapOverlayCircularSpeedGauge(
            speedKmh = liveSpeed,
            speedLimitKmh = telemetry.speedLimitKmh,
            accent = gold,
            alertColor = coralAlert,
            onClick = { actions?.onSetAutoHomeLayout(AutoHomeLayout.CLASSIC_SPLIT) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 14.dp)
                .size(gaugeDiameter)
        )
    }
}

@Composable
private fun MapOverlayMediaProgressBar(
    positionMs: Long,
    durationMs: Long,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    val progress = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 360),
        label = "map_overlay_progress"
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = formatShortTimeMs(positionMs),
            style = TextStyle(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                color = BronzeWarmWhite.copy(alpha = 0.85f),
                fontFeatureSettings = "tnum"
            ),
            maxLines = 1
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(14.dp)
        ) {
            val y = size.height * 0.5f
            val xEnd = size.width * animatedProgress
            drawLine(
                color = BronzeWarmWhite.copy(alpha = 0.24f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 3.5f,
                cap = StrokeCap.Round
            )
            if (xEnd > 0.5f) {
                drawLine(
                    brush = Brush.horizontalGradient(listOf(BronzeCopper, accent, BronzeGoldSoft)),
                    start = Offset(0f, y),
                    end = Offset(xEnd, y),
                    strokeWidth = 4.2f,
                    cap = StrokeCap.Round
                )
            }
            drawCircle(
                color = accent.copy(alpha = 0.34f),
                radius = 9f,
                center = Offset(xEnd, y)
            )
            drawCircle(
                color = BronzeWarmWhite,
                radius = 5f,
                center = Offset(xEnd, y)
            )
        }
        Text(
            text = formatShortTimeMs(durationMs),
            style = TextStyle(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                color = BronzeWarmWhite.copy(alpha = 0.65f),
                fontFeatureSettings = "tnum"
            ),
            maxLines = 1
        )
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
    maxScaleKmh: Float = 220f
) {
    val clampedSpeed = speedKmh.coerceAtLeast(0f)
    val roundedSpeed = clampedSpeed.roundToInt()
    val isOverLimit = speedLimitKmh > 0 && clampedSpeed > speedLimitKmh
    val animatedSpeed by animateFloatAsState(
        targetValue = clampedSpeed.coerceAtMost(maxScaleKmh),
        animationSpec = tween(durationMillis = 220),
        label = "map_overlay_speed_arc"
    )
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

        // Semi-transparent obsidian-glass dial backing & horology ticks
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val outerR = minOf(w, h) * 0.49f

            // Translucent circular dark glass face so the map peeks through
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

            // Crisp thin outer glass rim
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

            // Subtle base track
            drawArc(
                color = BronzeWarmWhite.copy(alpha = 0.18f),
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = trackStroke, cap = StrokeCap.Round)
            )

            // Delicate tick marks inside the ring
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

            // Glowing active speed sweep arc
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
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(bottom = 8.dp)
        ) {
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

@Composable
private fun OverlayMediaSourcePill(
    label: String,
    active: Boolean,
    activeColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) activeColor.copy(alpha = 0.26f) else Color(0xFF181410).copy(alpha = 0.62f),
        border = BorderStroke(
            width = 1.dp,
            color = if (active) activeColor.copy(alpha = 0.78f) else BronzeWarmWhite.copy(alpha = 0.20f)
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 11.dp)
        ) {
            Text(
                text = label,
                fontFamily = DisplayFontFamily,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.sp,
                color = if (active) BronzeWarmWhite else BronzeWarmWhite.copy(alpha = 0.78f),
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
