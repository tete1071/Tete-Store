package com.example.auto

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AutoHomeLayout
import com.example.data.local.CarBrandBadge
import com.example.data.local.CockpitThemePreset
import com.example.data.local.MapTileStyle
import com.example.data.local.RoutePinEntity
import com.example.data.poi.NearbyPoi
import com.example.data.radio.RadioStation
import com.example.data.weather.WeatherUiState
import com.example.location.TelemetryState
import com.example.data.navigation.InAppNavigationState
import com.example.ui.components.RoutePathCanvas
import com.example.ui.components.SpeedometerGauge
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.swatchColor
import kotlinx.coroutines.flow.SharedFlow
import kotlin.math.roundToInt

private enum class MediaStageMode {
    YOUTUBE,
    YT_MUSIC,
    RADIO,
    MAP
}

@Composable
internal fun AutoInlineThemeSwatches(
    activeTheme: CockpitThemePreset,
    onSelectTheme: (CockpitThemePreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, accents.cardBorder),
        shape = CircleShape,
        modifier = modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            CockpitThemePreset.entries.forEach { preset ->
                val isSelected = preset == activeTheme
                val dotColor = preset.swatchColor()
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(if (isSelected) 30.dp else 26.dp)
                        .clip(CircleShape)
                        .clickable { onSelectTheme(preset) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isSelected) 22.dp else 16.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.3f),
                                shape = CircleShape
                            )
                    )
                }
            }
        }
    }
}

@Composable
internal fun AutoQuickLayoutCyclePill(
    activeLayout: AutoHomeLayout,
    onOpenCustomizer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    Surface(
        onClick = onOpenCustomizer,
        color = accents.cyan.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accents.cyan.copy(alpha = 0.55f)),
        shape = CircleShape,
        modifier = modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ViewQuilt,
                contentDescription = "Ana Ekran Düzeni",
                tint = accents.cyan,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = activeLayout.label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

private fun formatStationSubtitle(station: RadioStation): String {
    return listOf(station.country, station.category)
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString(" • ")
}

private fun formatWeatherShort(weatherState: WeatherUiState): String = when (weatherState) {
    is WeatherUiState.Success -> "${weatherState.info.temperatureC}°C • ${weatherState.info.conditionText}"
    WeatherUiState.Loading -> "Yükleniyor..."
    is WeatherUiState.Error -> weatherState.cached?.let { "${it.temperatureC}°C" } ?: "--°C"
}

@Composable
internal fun AnimatedMediaBars(
    isPlaying: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "eq_bars")
    val p1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "b1"
    )
    val p2 by transition.animateFloat(
        initialValue = 0.8f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(360, easing = LinearEasing), RepeatMode.Reverse),
        label = "b2"
    )
    val p3 by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(510, easing = LinearEasing), RepeatMode.Reverse),
        label = "b3"
    )
    val p4 by transition.animateFloat(
        initialValue = 0.7f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(390, easing = LinearEasing), RepeatMode.Reverse),
        label = "b4"
    )
    val heights = if (isPlaying) listOf(p1, p2, p3, p4) else listOf(0.22f, 0.32f, 0.26f, 0.18f)
    Row(
        modifier = modifier.height(26.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        heights.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight(frac.coerceIn(0.15f, 1f))
                    .clip(CircleShape)
                    .background(accent)
            )
        }
    }
}

/**
 * 2. Multimedya Odaklı Ana Ekran (MEDIA_FIRST)
 * Big 72% media stage (YouTube, YT Music, inline Radyo Deck, Harita, TV shortcut) + sleek left speed sidebar.
 */
@Composable
fun AutoMediaFirstHomeLayout(
    telemetry: TelemetryState,
    weatherState: WeatherUiState,
    radioStations: List<RadioStation>,
    activeStation: RadioStation?,
    isRadioPlaying: Boolean,
    tileStyle: MapTileStyle,
    headingUp: Boolean,
    activeTheme: CockpitThemePreset,
    activeLayout: AutoHomeLayout,
    carBrandBadge: CarBrandBadge,
    licensePlate: String,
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
    var stageMode by remember(rightPanelOverride) {
        mutableStateOf(
            when (rightPanelOverride) {
                AutoRightPanelContent.YOUTUBE -> MediaStageMode.YOUTUBE
                AutoRightPanelContent.YT_MUSIC -> MediaStageMode.YT_MUSIC
                AutoRightPanelContent.MAP -> MediaStageMode.MAP
                AutoRightPanelContent.DEFAULT -> MediaStageMode.YOUTUBE
            }
        )
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left sleek telemetry & quick media sidebar
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                border = BorderStroke(
                    width = if (isOverLimit) 2.dp else 1.2.dp,
                    color = if (isOverLimit) accents.coral else accents.cardBorder
                ),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .weight(0.30f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                    Color(0xFF060B11).copy(alpha = 0.96f)
                                )
                            )
                        )
                        .padding(12.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Brand & plate header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AutoBrandBadgeEmblem(badge = carBrandBadge, accent = accents.cyan, size = 26.dp)
                        if (licensePlate.isNotBlank()) {
                            Surface(
                                color = Color.White.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = licensePlate,
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    // Digital Speed focal readout
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${telemetry.currentSpeedKmh.roundToInt()}",
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 64.sp,
                            lineHeight = 64.sp,
                            color = if (isOverLimit) accents.coral else Color.White
                        )
                        Text(
                            text = if (telemetry.speedLimitKmh > 0) "km/s • Limit ${telemetry.speedLimitKmh}" else "km/s",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isOverLimit) accents.coral else accents.cyan
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${AutoDashboardScreen.formatDistance(telemetry.distanceMeters)} • ${AutoDashboardScreen.formatDuration(telemetry.elapsedSeconds)}",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = accents.emerald,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatWeatherShort(weatherState),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Compact Trip controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = { actions?.onToggleTrip() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (telemetry.isTracking) accents.coral else accents.cyan,
                                contentColor = if (telemetry.isTracking) Color.White else Color(0xFF042229)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(
                                if (telemetry.isTracking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (telemetry.isTracking) "Bitir" else "Başlat", maxLines = 1, fontWeight = FontWeight.Bold)
                        }
                        FilledIconButton(
                            onClick = { actions?.onResetTrip() },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = "Sıfırla")
                        }
                    }

                    // Mini Radio Status Widget
                    activeStation?.let { station ->
                        Surface(
                            onClick = { stageMode = MediaStageMode.RADIO },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(
                                1.dp,
                                if (isRadioPlaying) accents.emerald.copy(alpha = 0.7f) else accents.cardBorder
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 8.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AnimatedMediaBars(
                                    isPlaying = isRadioPlaying,
                                    accent = if (isRadioPlaying) accents.emerald else accents.cyan
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = station.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = formatStationSubtitle(station)
                                    if (sub.isNotBlank()) {
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                IconButton(onClick = { actions?.onToggleRadioPlayPause() }) {
                                    Icon(
                                        imageVector = if (isRadioPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isRadioPlaying) "Duraklat" else "Oynat",
                                        tint = if (isRadioPlaying) accents.emerald else accents.cyan
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Right large multimedia stage
            Column(
                modifier = Modifier
                    .weight(0.70f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Big Multimedia Selector Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MediaStageTabButton(
                        label = "YouTube",
                        icon = Icons.Rounded.PlayCircle,
                        selected = stageMode == MediaStageMode.YOUTUBE,
                        accent = accents.coral,
                        onClick = { stageMode = MediaStageMode.YOUTUBE }
                    )
                    MediaStageTabButton(
                        label = "YT Music",
                        icon = Icons.Rounded.LibraryMusic,
                        selected = stageMode == MediaStageMode.YT_MUSIC,
                        accent = accents.amber,
                        onClick = { stageMode = MediaStageMode.YT_MUSIC }
                    )
                    MediaStageTabButton(
                        label = "Canlı Radyo",
                        icon = Icons.Rounded.Radio,
                        selected = stageMode == MediaStageMode.RADIO,
                        accent = accents.emerald,
                        onClick = { stageMode = MediaStageMode.RADIO }
                    )
                    MediaStageTabButton(
                        label = "Canlı TV",
                        icon = Icons.Rounded.LiveTv,
                        selected = false,
                        accent = accents.coral,
                        onClick = { actions?.onSelectTab(AutoDashboardScreen.TAB_TV) }
                    )
                    MediaStageTabButton(
                        label = "Harita",
                        icon = Icons.Rounded.Map,
                        selected = stageMode == MediaStageMode.MAP,
                        accent = accents.cyan,
                        onClick = { stageMode = MediaStageMode.MAP }
                    )
                }

                // Active Stage Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        width = 1.4.dp,
                        color = when (stageMode) {
                            MediaStageMode.YOUTUBE -> accents.coral.copy(alpha = 0.6f)
                            MediaStageMode.YT_MUSIC -> accents.amber.copy(alpha = 0.6f)
                            MediaStageMode.RADIO -> accents.emerald.copy(alpha = 0.6f)
                            MediaStageMode.MAP -> accents.cardBorder
                        }
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    when (stageMode) {
                        MediaStageMode.YOUTUBE, MediaStageMode.YT_MUSIC -> {
                            val isMusic = stageMode == MediaStageMode.YT_MUSIC
                            AutoInAppBrowserPane(
                                isMusic = isMusic,
                                speedKmh = telemetry.currentSpeedKmh,
                                scrollEvents = scrollEvents,
                                compact = true,
                                onSwitchMode = { targetMusic ->
                                    stageMode = if (targetMusic) MediaStageMode.YT_MUSIC else MediaStageMode.YOUTUBE
                                },
                                onShowMap = { stageMode = MediaStageMode.MAP },
                                onExpand = { actions?.onOpenBrowserFullscreen(isMusic) },
                                onExitToApps = { stageMode = MediaStageMode.RADIO },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        MediaStageMode.RADIO -> {
                            AutoInlineRadioStage(
                                stations = radioStations,
                                activeStation = activeStation,
                                isPlaying = isRadioPlaying,
                                onSelectStation = { actions?.onSelectRadioStation(it) },
                                onTogglePlay = { actions?.onToggleRadioPlayPause() },
                                onStep = { actions?.onStepRadio(it) },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        MediaStageMode.MAP -> {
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
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (navState.activeRoute != null) {
                                    AutoTurnGuidanceBanner(
                                        navState = navState,
                                        compact = true,
                                        onCancelRoute = { actions?.onCancelNavigationRoute() },
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom dock with live theme swatches + layout switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 76.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AutoQuickLayoutCyclePill(
                activeLayout = activeLayout,
                onOpenCustomizer = { actions?.onToggleStyleDialog(true) }
            )
            AutoInlineThemeSwatches(
                activeTheme = activeTheme,
                onSelectTheme = { actions?.onSetThemePreset(it) }
            )
            OutlinedButton(
                onClick = { actions?.onSelectTab(AutoDashboardScreen.TAB_SPORT) },
                border = BorderStroke(1.dp, accents.amber.copy(alpha = 0.65f)),
                shape = CircleShape,
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Rounded.Speed, contentDescription = null, tint = accents.amber, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Spor", color = accents.amber, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            OutlinedButton(
                onClick = { actions?.onToggleNavigationSearch(true) },
                border = BorderStroke(1.dp, accents.emerald.copy(alpha = 0.7f)),
                shape = CircleShape,
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Rounded.Search, contentDescription = "Adres Ara", tint = accents.emerald, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Rota", color = accents.emerald, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Button(
                onClick = { actions?.onTriggerVoiceAssistant() },
                colors = ButtonDefaults.buttonColors(containerColor = accents.cyan, contentColor = Color(0xFF042229)),
                shape = CircleShape,
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = "Sesli Asistan", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Sesli", fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Button(
                onClick = { actions?.onToggleEmergencyOverlay(true) },
                colors = ButtonDefaults.buttonColors(containerColor = accents.coral, contentColor = Color.White),
                shape = CircleShape,
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Rounded.Emergency, contentDescription = "Acil Durum 112", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Acil", fontWeight = FontWeight.Black, maxLines = 1)
            }
            Button(
                onClick = { actions?.onSelectTab(AutoDashboardScreen.TAB_APPS) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = accents.cyan.copy(alpha = 0.18f),
                    contentColor = Color.White
                ),
                border = BorderStroke(1.dp, accents.cyan.copy(alpha = 0.6f)),
                shape = CircleShape,
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Rounded.Apps, contentDescription = null, tint = accents.cyan, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Uygulamalar", fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

@Composable
private fun MediaStageTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (selected) accent else MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, if (selected) accent else accent.copy(alpha = 0.4f)),
        shape = CircleShape,
        modifier = Modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.Black else accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.Black else Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AutoInlineRadioStage(
    stations: List<RadioStation>,
    activeStation: RadioStation?,
    isPlaying: Boolean,
    onSelectStation: (RadioStation) -> Unit,
    onTogglePlay: () -> Unit,
    onStep: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        accents.emerald.copy(alpha = 0.14f),
                        MaterialTheme.colorScheme.surface
                    )
                )
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Now playing hero card
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = accents.emerald.copy(alpha = 0.18f),
                border = BorderStroke(1.5.dp, accents.emerald.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AnimatedMediaBars(isPlaying = isPlaying, accent = accents.emerald)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isPlaying) "CANLI YAYIN" else "RADYO HAZIR",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accents.emerald
                )
                Text(
                    text = activeStation?.name ?: "İstasyon Seçin",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                activeStation?.let { st ->
                    val sub = formatStationSubtitle(st)
                    if (sub.isNotBlank()) {
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledIconButton(
                    onClick = { onStep(-1) },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Önceki")
                }
                FilledIconButton(
                    onClick = onTogglePlay,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = accents.emerald,
                        contentColor = Color(0xFF042219)
                    ),
                    modifier = Modifier.size(54.dp)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Duraklat" else "Oynat",
                        modifier = Modifier.size(28.dp)
                    )
                }
                FilledIconButton(
                    onClick = { onStep(1) },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Sonraki")
                }
            }
        }

        // Quick station tiles grid
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 156.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            items(stations.take(18), key = { it.id }) { st ->
                val selected = st.id == activeStation?.id
                Surface(
                    onClick = { onSelectStation(st) },
                    color = if (selected) accents.emerald.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, if (selected) accents.emerald else accents.cardBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(58.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (selected && isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Radio,
                            contentDescription = null,
                            tint = if (selected) accents.emerald else accents.cyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = st.name,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sub = formatStationSubtitle(st)
                            if (sub.isNotBlank()) {
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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

private data class LauncherTileItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val onClick: () -> Unit
)

/**
 * 3. Kartlı Ana Ekran (TILE_LAUNCHER)
 * Glove-friendly modern infotainment launcher with bold tiles, live subtitles, and bottom Now Playing bar.
 */
@Composable
fun AutoTileLauncherHomeLayout(
    telemetry: TelemetryState,
    weatherState: WeatherUiState,
    activeStation: RadioStation?,
    isRadioPlaying: Boolean,
    tvChannelCount: Int,
    phoneAppCount: Int,
    activeTheme: CockpitThemePreset,
    activeLayout: AutoHomeLayout,
    carBrandBadge: CarBrandBadge,
    carModelLabel: String,
    licensePlate: String,
    actions: AutoSurfaceActions?,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val tiles = listOf(
        LauncherTileItem(
            id = "speed",
            title = "Hız Kokpiti",
            subtitle = "${telemetry.currentSpeedKmh.roundToInt()} km/s • ${if (telemetry.isTracking) "Kayıtta" else "Hazır"}",
            icon = Icons.Rounded.Speed,
            accent = accents.cyan,
            onClick = { actions?.onSetAutoHomeLayout(AutoHomeLayout.CLASSIC_SPLIT) }
        ),
        LauncherTileItem(
            id = "map",
            title = "Canlı Harita",
            subtitle = if (telemetry.isTracking) "${telemetry.pointCount} nokta çizildi" else "Tam ekran harita",
            icon = Icons.Rounded.Map,
            accent = accents.emerald,
            onClick = { actions?.onToggleMapFullscreen() }
        ),
        LauncherTileItem(
            id = "youtube",
            title = "YouTube",
            subtitle = "Uygulama içi tarayıcı",
            icon = Icons.Rounded.PlayCircle,
            accent = accents.coral,
            onClick = {
                actions?.onSetRightPanelContent(AutoRightPanelContent.YOUTUBE)
                actions?.onSetAutoHomeLayout(AutoHomeLayout.MEDIA_FIRST)
            }
        ),
        LauncherTileItem(
            id = "yt_music",
            title = "YT Music",
            subtitle = "Müzik & çalma listeleri",
            icon = Icons.Rounded.LibraryMusic,
            accent = accents.amber,
            onClick = {
                actions?.onSetRightPanelContent(AutoRightPanelContent.YT_MUSIC)
                actions?.onSetAutoHomeLayout(AutoHomeLayout.MEDIA_FIRST)
            }
        ),
        LauncherTileItem(
            id = "radio",
            title = "Canlı Radyo",
            subtitle = activeStation?.name ?: "İstasyon seç",
            icon = Icons.Rounded.Radio,
            accent = accents.emerald,
            onClick = { actions?.onSelectTab(AutoDashboardScreen.TAB_RADIO) }
        ),
        LauncherTileItem(
            id = "tv",
            title = "Canlı TV",
            subtitle = "$tvChannelCount kanal hazır",
            icon = Icons.Rounded.LiveTv,
            accent = accents.coral,
            onClick = { actions?.onSelectTab(AutoDashboardScreen.TAB_TV) }
        ),
        LauncherTileItem(
            id = "sport",
            title = "Spor & G-Force",
            subtitle = "0–100 & viraj ölçer",
            icon = Icons.Rounded.Dashboard,
            accent = accents.amber,
            onClick = { actions?.onSelectTab(AutoDashboardScreen.TAB_SPORT) }
        ),
        LauncherTileItem(
            id = "apps",
            title = "Uygulamalar",
            subtitle = if (phoneAppCount > 0) "$phoneAppCount uygulama" else "Telefon uygulamaları",
            icon = Icons.Rounded.Apps,
            accent = accents.cyan,
            onClick = { actions?.onSelectTab(AutoDashboardScreen.TAB_APPS) }
        )
    )

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top status bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, accents.cardBorder),
                shape = CircleShape,
                modifier = Modifier.height(48.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AutoBrandBadgeEmblem(badge = carBrandBadge, accent = accents.cyan, size = 24.dp)
                    Text(
                        text = carModelLabel.ifBlank { carBrandBadge.label },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1
                    )
                    if (licensePlate.isNotBlank()) {
                        Text(
                            text = "• $licensePlate",
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = accents.cyan,
                            maxLines = 1
                        )
                    }
                }
            }

            Surface(
                color = accents.emerald.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, accents.emerald.copy(alpha = 0.45f)),
                shape = CircleShape,
                modifier = Modifier.height(48.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.WbCloudy, contentDescription = null, tint = accents.emerald, modifier = Modifier.size(16.dp))
                    Text(
                        text = formatWeatherShort(weatherState),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }

            AutoQuickLayoutCyclePill(
                activeLayout = activeLayout,
                onOpenCustomizer = { actions?.onToggleStyleDialog(true) }
            )

            AutoInlineThemeSwatches(
                activeTheme = activeTheme,
                onSelectTheme = { actions?.onSetThemePreset(it) }
            )
        }

        // Bold 4-column launcher grid
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            items(tiles, key = { it.id }) { tile ->
                Card(
                    onClick = tile.onClick,
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    border = BorderStroke(1.2.dp, tile.accent.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        tile.accent.copy(alpha = 0.22f),
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                                    )
                                )
                            )
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = tile.accent.copy(alpha = 0.22f),
                                shape = CircleShape,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = tile.icon,
                                        contentDescription = tile.title,
                                        tint = tile.accent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(tile.accent)
                            )
                        }
                        Column {
                            Text(
                                text = tile.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = tile.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Bottom Now Playing + Theme pill bar (safe right clearance)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 76.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            activeStation?.let { station ->
                Surface(
                    onClick = { actions?.onSelectTab(AutoDashboardScreen.TAB_RADIO) },
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    border = BorderStroke(
                        1.dp,
                        if (isRadioPlaying) accents.emerald.copy(alpha = 0.72f) else accents.cardBorder
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 14.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AnimatedMediaBars(
                            isPlaying = isRadioPlaying,
                            accent = if (isRadioPlaying) accents.emerald else accents.cyan
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = station.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sub = formatStationSubtitle(station)
                            if (sub.isNotBlank()) {
                                Text(
                                    text = if (isRadioPlaying) "Canlı • $sub" else sub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isRadioPlaying) accents.emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                        IconButton(onClick = { actions?.onStepRadio(-1) }) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Önceki", tint = Color.White)
                        }
                        FilledIconButton(
                            onClick = { actions?.onToggleRadioPlayPause() },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (isRadioPlaying) accents.emerald else accents.cyan,
                                contentColor = Color(0xFF042229)
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                if (isRadioPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isRadioPlaying) "Duraklat" else "Oynat"
                            )
                        }
                        IconButton(onClick = { actions?.onStepRadio(1) }) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Sonraki", tint = Color.White)
                        }
                    }
                }
            }

            Button(
                onClick = { actions?.onTriggerVoiceAssistant() },
                colors = ButtonDefaults.buttonColors(containerColor = accents.cyan, contentColor = Color(0xFF042229)),
                shape = CircleShape,
                modifier = Modifier.height(52.dp)
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = "Sesli Asistan")
            }

            Button(
                onClick = { actions?.onToggleEmergencyOverlay(true) },
                colors = ButtonDefaults.buttonColors(containerColor = accents.coral, contentColor = Color.White),
                shape = CircleShape,
                modifier = Modifier.height(52.dp)
            ) {
                Icon(Icons.Rounded.Emergency, contentDescription = "Acil Durum 112")
                Spacer(modifier = Modifier.width(4.dp))
                Text("Acil", fontWeight = FontWeight.Black, maxLines = 1)
            }

            Button(
                onClick = { actions?.onToggleTrip() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (telemetry.isTracking) accents.coral else accents.cyan,
                    contentColor = if (telemetry.isTracking) Color.White else Color(0xFF042229)
                ),
                shape = CircleShape,
                modifier = Modifier.height(52.dp)
            ) {
                Icon(
                    if (telemetry.isTracking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (telemetry.isTracking) "Bitir" else "Başlat", fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * 4. Sade Gösterge Ana Ekranı (MINIMAL_CLUSTER)
 * Luxury centered SpeedometerGauge flanked by clean stat wings and floating bottom multimedia bar.
 */
@Composable
fun AutoMinimalClusterHomeLayout(
    telemetry: TelemetryState,
    weatherState: WeatherUiState,
    activeStation: RadioStation?,
    isRadioPlaying: Boolean,
    activeTheme: CockpitThemePreset,
    activeLayout: AutoHomeLayout,
    carBrandBadge: CarBrandBadge,
    carModelLabel: String,
    licensePlate: String,
    actions: AutoSurfaceActions?,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val isOverLimit = telemetry.speedLimitKmh > 0 && telemetry.currentSpeedKmh > telemetry.speedLimitKmh

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Minimal top identity bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AutoBrandBadgeEmblem(badge = carBrandBadge, accent = accents.cyan, size = 26.dp)
            Text(
                text = carModelLabel.ifBlank { carBrandBadge.label },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1
            )
            if (licensePlate.isNotBlank()) {
                Surface(
                    color = Color.White.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = licensePlate,
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accents.cyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            AutoQuickLayoutCyclePill(
                activeLayout = activeLayout,
                onOpenCustomizer = { actions?.onToggleStyleDialog(true) }
            )
            AutoInlineThemeSwatches(
                activeTheme = activeTheme,
                onSelectTheme = { actions?.onSetThemePreset(it) }
            )
        }

        // Centered dial + flanking wings
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Wing
            Column(
                modifier = Modifier.weight(0.28f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ClusterWingStat(
                    label = "ORTALAMA / MAKS",
                    value = "${telemetry.avgSpeedKmh.roundToInt()} / ${telemetry.maxSpeedKmh.roundToInt()}",
                    unit = "km/s",
                    accent = accents.cyan
                )
                ClusterWingStat(
                    label = "MESAFE",
                    value = AutoDashboardScreen.formatDistance(telemetry.distanceMeters),
                    unit = AutoDashboardScreen.formatDuration(telemetry.elapsedSeconds),
                    accent = accents.emerald
                )
            }

            // Center giant SpeedometerGauge
            Box(
                modifier = Modifier
                    .weight(0.44f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                SpeedometerGauge(
                    speedKmh = telemetry.currentSpeedKmh,
                    isTracking = telemetry.isTracking,
                    isAutoSpeed = telemetry.carHardwareSpeedKmh != null,
                    speedLimitKmh = telemetry.speedLimitKmh,
                    modifier = Modifier.fillMaxHeight()
                )
            }

            // Right Wing
            Column(
                modifier = Modifier.weight(0.28f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ClusterWingStat(
                    label = "YÖN / RAKIM",
                    value = formatCompass(telemetry.bearingDegrees),
                    unit = telemetry.lastAltitudeMeters?.roundToInt()?.let { "$it m" } ?: "--",
                    accent = accents.amber
                )
                ClusterWingStat(
                    label = "HAVA DURUMU",
                    value = when (val w = weatherState) {
                        is WeatherUiState.Success -> "${w.info.temperatureC}°C"
                        WeatherUiState.Loading -> "..."
                        is WeatherUiState.Error -> w.cached?.let { "${it.temperatureC}°C" } ?: "--°C"
                    },
                    unit = when (val w = weatherState) {
                        is WeatherUiState.Success -> w.info.conditionText
                        else -> "Güncel"
                    },
                    accent = accents.cyan
                )
            }
        }

        // Bottom Multimedia & Trip bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 76.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { actions?.onToggleTrip() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (telemetry.isTracking) accents.coral else accents.cyan,
                    contentColor = if (telemetry.isTracking) Color.White else Color(0xFF042229)
                ),
                shape = CircleShape,
                modifier = Modifier.height(48.dp)
            ) {
                Icon(if (telemetry.isTracking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (telemetry.isTracking) "Bitir" else "Başlat", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = { actions?.onCycleSpeedLimit() },
                border = BorderStroke(1.dp, if (isOverLimit) accents.coral else accents.cyan.copy(alpha = 0.5f)),
                shape = CircleShape,
                modifier = Modifier.height(48.dp)
            ) {
                Text(
                    text = if (telemetry.speedLimitKmh > 0) "Limit ${telemetry.speedLimitKmh}" else "Limit Yok",
                    fontFamily = MonoFontFamily,
                    color = if (isOverLimit) accents.coral else accents.cyan,
                    maxLines = 1
                )
            }

            activeStation?.let { station ->
                Surface(
                    onClick = { actions?.onToggleRadioPlayPause() },
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, if (isRadioPlaying) accents.emerald else accents.cardBorder),
                    shape = CircleShape,
                    modifier = Modifier.height(48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            if (isRadioPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Radyo",
                            tint = if (isRadioPlaying) accents.emerald else accents.cyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = station.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    actions?.onSetRightPanelContent(AutoRightPanelContent.YOUTUBE)
                    actions?.onSetAutoHomeLayout(AutoHomeLayout.MEDIA_FIRST)
                },
                border = BorderStroke(1.dp, accents.coral.copy(alpha = 0.7f)),
                shape = CircleShape,
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Rounded.PlayCircle, contentDescription = null, tint = accents.coral, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("YouTube", color = Color.White, maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    actions?.onSetRightPanelContent(AutoRightPanelContent.YT_MUSIC)
                    actions?.onSetAutoHomeLayout(AutoHomeLayout.MEDIA_FIRST)
                },
                border = BorderStroke(1.dp, accents.amber.copy(alpha = 0.7f)),
                shape = CircleShape,
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = accents.amber, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("YT Music", color = Color.White, maxLines = 1)
            }

            OutlinedButton(
                onClick = { actions?.onToggleNavigationSearch(true) },
                border = BorderStroke(1.dp, accents.emerald.copy(alpha = 0.7f)),
                shape = CircleShape,
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Rounded.Search, contentDescription = "Adres Ara", tint = accents.emerald, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Rota", color = accents.emerald, fontWeight = FontWeight.Bold, maxLines = 1)
            }

            Button(
                onClick = { actions?.onTriggerVoiceAssistant() },
                colors = ButtonDefaults.buttonColors(containerColor = accents.cyan, contentColor = Color(0xFF042229)),
                shape = CircleShape,
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = "Sesli Asistan", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Sesli", fontWeight = FontWeight.Bold, maxLines = 1)
            }

            Button(
                onClick = { actions?.onToggleEmergencyOverlay(true) },
                colors = ButtonDefaults.buttonColors(containerColor = accents.coral, contentColor = Color.White),
                shape = CircleShape,
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Rounded.Emergency, contentDescription = "Acil Durum 112", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Acil", fontWeight = FontWeight.Black, maxLines = 1)
            }

            OutlinedButton(
                onClick = { actions?.onToggleStyleDialog(true) },
                border = BorderStroke(1.dp, accents.cardBorder),
                shape = CircleShape,
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Rounded.Palette, contentDescription = null, tint = accents.cyan, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("Tema", color = Color.White, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ClusterWingStat(
    label: String,
    value: String,
    unit: String,
    accent: Color
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
