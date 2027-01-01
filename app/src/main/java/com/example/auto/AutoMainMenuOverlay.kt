package com.example.auto

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AutoHomeLayout
import com.example.data.local.CockpitThemePreset
import com.example.data.local.MapTileStyle
import com.example.data.local.UserPreferences
import com.example.data.navigation.InAppNavigationState
import com.example.data.radio.RadioStation
import com.example.data.weather.WeatherUiState
import com.example.location.TelemetryState
import com.example.ui.components.TrafficTileStatus
import com.example.ui.theme.BronzeCardBorder
import com.example.ui.theme.BronzeDarkInk
import com.example.ui.theme.BronzeGold
import com.example.ui.theme.BronzeMutedText
import com.example.ui.theme.BronzeObsidianBg
import com.example.ui.theme.BronzeWarmWhite
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.swatchColor
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AutoMainMenuCategory(
    val label: String,
    val icon: ImageVector
) {
    SURUS("Sürüş", Icons.Rounded.DirectionsCar),
    MEDYA("Medya", Icons.Rounded.PlayCircle),
    GORUNUM("Görünüm", Icons.Rounded.Palette),
    SISTEM("Sistem", Icons.Rounded.Settings)
}

/**
 * Clean, zero-scroll 4-button bottom dock shared across all 4 Android Auto home layouts.
 * Keeps generous right clearance for Android Auto floating system icons.
 */
@Composable
internal fun AutoCleanBottomDock(
    actions: AutoSurfaceActions?,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val gold = if (accents.cyan == Color(0xFF22D3EE)) BronzeGold else accents.cyan

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(end = 76.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = Color(0xFF171310).copy(alpha = 0.94f),
            border = BorderStroke(1.dp, gold.copy(alpha = 0.24f)),
            shadowElevation = 8.dp,
            modifier = Modifier
                .weight(1f)
                .height(54.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 6.dp, end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { actions?.onToggleMainMenu(true) },
                    color = Color(0xFF5A4535).copy(alpha = 0.85f),
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("auto_dock_menu_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GridView,
                            contentDescription = "Ana Menü",
                            tint = BronzeWarmWhite,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Menü",
                            color = BronzeWarmWhite,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    onClick = { actions?.onToggleNavigationSearch(true) },
                    color = Color.Transparent,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("auto_dock_route_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Navigation,
                            contentDescription = "Rota ve Adres Ara",
                            tint = gold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Rota",
                            color = BronzeWarmWhite,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    onClick = { actions?.onToggleEmergencyOverlay(true) },
                    color = accents.coral.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accents.coral.copy(alpha = 0.55f)),
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(0.9f)
                        .height(44.dp)
                        .testTag("auto_dock_emergency_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Emergency,
                            contentDescription = "Acil Durum 112",
                            tint = accents.coral,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Acil",
                            color = accents.coral,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Prominent circular champagne-gold Microphone button
        Surface(
            onClick = { actions?.onTriggerVoiceAssistant() },
            color = gold,
            shape = CircleShape,
            shadowElevation = 8.dp,
            modifier = Modifier
                .size(54.dp)
                .testTag("auto_dock_voice_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = "Sesli Asistan",
                    tint = BronzeDarkInk,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

/**
 * Fullscreen big-card categorized Main Menu (1 + 3 Hybrid design):
 * Top 4 pill category tabs (Sürüş • Medya • Görünüm • Sistem),
 * Spacious glowing glass card grids in the center, and a clean quick strip at the bottom.
 */
@Composable
fun AutoMainMenuOverlay(
    visible: Boolean,
    userPrefs: UserPreferences,
    telemetry: TelemetryState,
    weatherState: WeatherUiState,
    activeStation: RadioStation?,
    isRadioPlaying: Boolean,
    headingUp: Boolean,
    pipMode: AutoPipMode,
    navState: InAppNavigationState,
    trafficStatus: TrafficTileStatus,
    actions: AutoSurfaceActions?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val accents = LocalCockpitAccents.current
        var selectedCategory by remember { mutableStateOf(AutoMainMenuCategory.SURUS) }
        var clockText by remember { mutableStateOf("") }

        LaunchedEffect(Unit) {
            val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
            while (true) {
                clockText = fmt.format(Date())
                delay(15_000L)
            }
        }

        val weatherShort = when (weatherState) {
            is WeatherUiState.Success -> "${weatherState.info.temperatureC}°C"
            WeatherUiState.Loading -> "..."
            is WeatherUiState.Error -> weatherState.cached?.let { "${it.temperatureC}°C" } ?: "--°C"
        }

        val closeAnd = { block: () -> Unit ->
            onDismiss()
            block()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xF8090706),
                            Color(0xF8130E0A),
                            BronzeObsidianBg.copy(alpha = 0.98f)
                        )
                    )
                )
                .clickable(enabled = true, onClick = {})
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Top category pill bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 64.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onDismiss,
                        color = Color(0xFF141E2C).copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, accents.cardBorder),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("auto_menu_close_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Ana Ekrana Dön",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AutoMainMenuCategory.entries.forEach { category ->
                            val isSelected = selectedCategory == category
                            val catAccent = when (category) {
                                AutoMainMenuCategory.SURUS -> accents.emerald
                                AutoMainMenuCategory.MEDYA -> accents.cyan
                                AutoMainMenuCategory.GORUNUM -> accents.amber
                                AutoMainMenuCategory.SISTEM -> Color(0xFFB39DDB)
                            }
                            Surface(
                                onClick = { selectedCategory = category },
                                color = if (isSelected) catAccent.copy(alpha = 0.24f) else Color(0xFF1A1511).copy(alpha = 0.90f),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) catAccent else BronzeCardBorder
                                ),
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("auto_menu_tab_${category.name.lowercase()}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = category.icon,
                                        contentDescription = category.label,
                                        tint = if (isSelected) catAccent else Color.White.copy(alpha = 0.72f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = category.label,
                                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.76f),
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Live clock & weather pill
                    Surface(
                        color = Color(0xFF111B29).copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                        shape = CircleShape,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 14.dp)
                        ) {
                            Text(
                                text = clockText,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "•",
                                color = Color.White.copy(alpha = 0.35f)
                            )
                            Text(
                                text = weatherShort,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                color = accents.cyan,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                // Center spacious big cards grid
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    AnimatedContent(
                        targetState = selectedCategory,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "autoMainMenuCategory"
                    ) { category ->
                        when (category) {
                            AutoMainMenuCategory.SURUS -> DrivingMenuGrid(
                                userPrefs = userPrefs,
                                telemetry = telemetry,
                                navState = navState,
                                trafficStatus = trafficStatus,
                                onOpenRouteSearch = { closeAnd { actions?.onToggleNavigationSearch(true) } },
                                onToggleTraffic = { actions?.onToggleTrafficLayer() },
                                onCycleMapStyle = { actions?.onCycleMapTileStyle() },
                                onOpenFullscreenMap = {
                                    closeAnd {
                                        actions?.onSetRightPanelContent(AutoRightPanelContent.MAP)
                                        actions?.onSelectTab(AutoDashboardScreen.TAB_SPEED)
                                        actions?.onToggleMapFullscreen()
                                    }
                                },
                                onToggleTrip = { actions?.onToggleTrip() },
                                onResetTrip = { actions?.onResetTrip() },
                                onOpenSport = { closeAnd { actions?.onSelectTab(AutoDashboardScreen.TAB_SPORT) } },
                                onCycleSpeedLimit = { actions?.onCycleSpeedLimit() }
                            )

                            AutoMainMenuCategory.MEDYA -> MediaMenuGrid(
                                activeStation = activeStation,
                                isRadioPlaying = isRadioPlaying,
                                pipMode = pipMode,
                                onOpenRadio = { closeAnd { actions?.onSelectTab(AutoDashboardScreen.TAB_RADIO) } },
                                onOpenYouTube = {
                                    closeAnd {
                                        actions?.onSetRightPanelContent(AutoRightPanelContent.YOUTUBE)
                                        actions?.onSelectTab(AutoDashboardScreen.TAB_SPEED)
                                    }
                                },
                                onOpenYtMusic = {
                                    closeAnd {
                                        actions?.onSetRightPanelContent(AutoRightPanelContent.YT_MUSIC)
                                        actions?.onSelectTab(AutoDashboardScreen.TAB_SPEED)
                                    }
                                },
                                onOpenTv = { closeAnd { actions?.onSelectTab(AutoDashboardScreen.TAB_TV) } },
                                onOpenApps = { closeAnd { actions?.onSelectTab(AutoDashboardScreen.TAB_APPS) } },
                                onCyclePip = {
                                    val nextPip = when (pipMode) {
                                        AutoPipMode.NONE -> AutoPipMode.RADIO
                                        AutoPipMode.RADIO -> AutoPipMode.TV
                                        AutoPipMode.TV -> AutoPipMode.NONE
                                    }
                                    actions?.onSetPipMode(nextPip)
                                }
                            )

                            AutoMainMenuCategory.GORUNUM -> AppearanceMenuGrid(
                                userPrefs = userPrefs,
                                onSelectLayout = { actions?.onSetAutoHomeLayout(it) },
                                onSelectTheme = { actions?.onSetThemePreset(it) },
                                onToggleNightMode = { actions?.onToggleCinemaNightMode() },
                                onToggleAmbientGlow = { actions?.onToggleAmbientEdgeGlow() },
                                onOpenAdvancedStyle = { closeAnd { actions?.onToggleStyleDialog(true) } }
                            )

                            AutoMainMenuCategory.SISTEM -> SystemMenuGrid(
                                userPrefs = userPrefs,
                                weatherState = weatherState,
                                headingUp = headingUp,
                                onTriggerVoice = { closeAnd { actions?.onTriggerVoiceAssistant() } },
                                onOpenWeather = { closeAnd { actions?.onSelectTab(AutoDashboardScreen.TAB_WEATHER) } },
                                onToggleHeadingUp = { actions?.onToggleHeadingUp() },
                                onOpenObd = { closeAnd { actions?.onSelectTab(AutoDashboardScreen.TAB_OBD) } },
                                onOpenStyleDialog = { closeAnd { actions?.onToggleStyleDialog(true) } },
                                onOpenEmergency = { closeAnd { actions?.onToggleEmergencyOverlay(true) } }
                            )
                        }
                    }
                }

                // Bottom quick bar inside the menu
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 76.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onDismiss,
                        color = Color(0xFF1A1511).copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, BronzeGold.copy(alpha = 0.28f)),
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("auto_menu_home_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Home, contentDescription = "Ana Ekran", tint = BronzeWarmWhite, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ana Ekran", color = BronzeWarmWhite, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }

                    Surface(
                        onClick = { closeAnd { actions?.onToggleNavigationSearch(true) } },
                        color = Color(0xFF1A1511).copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, BronzeGold.copy(alpha = 0.36f)),
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = "Rota", tint = BronzeGold, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Rota", color = BronzeWarmWhite, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }

                    Button(
                        onClick = { closeAnd { actions?.onTriggerVoiceAssistant() } },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BronzeGold,
                            contentColor = BronzeDarkInk
                        ),
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = "Sesli", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Sesli", fontWeight = FontWeight.Bold, maxLines = 1)
                    }

                    Button(
                        onClick = { closeAnd { actions?.onToggleEmergencyOverlay(true) } },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accents.coral,
                            contentColor = Color.White
                        ),
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Emergency, contentDescription = "Acil 112", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Acil 112", fontWeight = FontWeight.Black, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun DrivingMenuGrid(
    userPrefs: UserPreferences,
    telemetry: TelemetryState,
    navState: InAppNavigationState,
    trafficStatus: TrafficTileStatus,
    onOpenRouteSearch: () -> Unit,
    onToggleTraffic: () -> Unit,
    onCycleMapStyle: () -> Unit,
    onOpenFullscreenMap: () -> Unit,
    onToggleTrip: () -> Unit,
    onResetTrip: () -> Unit,
    onOpenSport: () -> Unit,
    onCycleSpeedLimit: () -> Unit
) {
    val accents = LocalCockpitAccents.current
    val hasKey = userPrefs.tomtomApiKey.isNotBlank()
    val trafficSub = when {
        !userPrefs.trafficLayerEnabled -> "Kapalı"
        !hasKey -> "Açık • Anahtar yok"
        trafficStatus.authError -> "TomTom anahtar hatası"
        else -> "Canlı • TomTom"
    }
    val mapStyleSub = if (userPrefs.mapTileStyle == MapTileStyle.STANDARD) "Açık Harita" else "Koyu Harita"
    val limitText = if (telemetry.speedLimitKmh > 0) "${telemetry.speedLimitKmh} km/s" else "Kapalı"
    val activeDest = navState.activeRoute?.destinationName

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MenuBigCard(
                title = "Rota & Adres Ara",
                subtitle = activeDest?.let { "Aktif: $it" } ?: "Türkçe klavye ile ara",
                icon = Icons.Rounded.Navigation,
                accent = accents.emerald,
                badgeText = if (activeDest != null) "AKTİF" else null,
                onClick = onOpenRouteSearch,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_route")
            )
            MenuBigCard(
                title = "Canlı Trafik",
                subtitle = trafficSub,
                icon = Icons.Rounded.Traffic,
                accent = if (userPrefs.trafficLayerEnabled) accents.amber else Color(0xFF7B8FA6),
                badgeText = if (userPrefs.trafficLayerEnabled) "AÇIK" else "KAPALI",
                isActive = userPrefs.trafficLayerEnabled,
                onClick = onToggleTraffic,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_traffic")
            )
            MenuBigCard(
                title = "Harita Stili",
                subtitle = mapStyleSub,
                icon = if (userPrefs.mapTileStyle == MapTileStyle.STANDARD) Icons.Rounded.WbSunny else Icons.Rounded.Map,
                accent = accents.cyan,
                onClick = onCycleMapStyle,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_map_style")
            )
            MenuBigCard(
                title = "Tam Ekran Harita",
                subtitle = "Detaylı sokak görünümü",
                icon = Icons.Rounded.Fullscreen,
                accent = accents.cyan,
                onClick = onOpenFullscreenMap,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_fullscreen_map")
            )
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MenuBigCard(
                title = if (telemetry.isTracking) "Sürüşü Bitir" else "Sürüş Başlat",
                subtitle = "${AutoDashboardScreen.formatDistance(telemetry.distanceMeters)} • ${AutoDashboardScreen.formatDuration(telemetry.elapsedSeconds)}",
                icon = if (telemetry.isTracking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                accent = if (telemetry.isTracking) accents.coral else accents.emerald,
                badgeText = if (telemetry.isTracking) "KAYIT" else "HAZIR",
                isActive = telemetry.isTracking,
                onClick = onToggleTrip,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_trip")
            )
            MenuBigCard(
                title = "Sürüşü Sıfırla",
                subtitle = "Mesafe ve süreyi temizle",
                icon = Icons.Rounded.RestartAlt,
                accent = Color(0xFF90A4AE),
                onClick = onResetTrip,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_trip_reset")
            )
            MenuBigCard(
                title = "Spor & G-Force",
                subtitle = "0-100 & ivme ölçer",
                icon = Icons.Rounded.Speed,
                accent = accents.amber,
                onClick = onOpenSport,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_sport")
            )
            MenuBigCard(
                title = "Hız Limiti",
                subtitle = "Uyarı eşiği: $limitText",
                icon = Icons.Rounded.Speed,
                accent = if (telemetry.speedLimitKmh > 0) accents.coral else Color(0xFF7B8FA6),
                badgeText = limitText,
                onClick = onCycleSpeedLimit,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_speed_limit")
            )
        }
    }
}

@Composable
private fun MediaMenuGrid(
    activeStation: RadioStation?,
    isRadioPlaying: Boolean,
    pipMode: AutoPipMode,
    onOpenRadio: () -> Unit,
    onOpenYouTube: () -> Unit,
    onOpenYtMusic: () -> Unit,
    onOpenTv: () -> Unit,
    onOpenApps: () -> Unit,
    onCyclePip: () -> Unit
) {
    val accents = LocalCockpitAccents.current
    val pipLabel = when (pipMode) {
        AutoPipMode.NONE -> "Kapalı"
        AutoPipMode.RADIO -> "Radyo"
        AutoPipMode.TV -> "Canlı TV"
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MenuBigCard(
                title = "Canlı Radyo",
                subtitle = activeStation?.name ?: "İstasyon seç",
                icon = Icons.Rounded.Radio,
                accent = accents.emerald,
                badgeText = if (isRadioPlaying) "ÇALIYOR" else null,
                isActive = isRadioPlaying,
                onClick = onOpenRadio,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_radio")
            )
            MenuBigCard(
                title = "YouTube",
                subtitle = "Arka planda kesintisiz",
                icon = Icons.Rounded.PlayCircle,
                accent = accents.coral,
                onClick = onOpenYouTube,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_youtube")
            )
            MenuBigCard(
                title = "YT Music",
                subtitle = "Müzik & çalma listeleri",
                icon = Icons.Rounded.LibraryMusic,
                accent = accents.amber,
                onClick = onOpenYtMusic,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_ytmusic")
            )
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MenuBigCard(
                title = "Canlı TV",
                subtitle = "Ulusal kanallar",
                icon = Icons.Rounded.LiveTv,
                accent = accents.cyan,
                onClick = onOpenTv,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_tv")
            )
            MenuBigCard(
                title = "Uygulamalar",
                subtitle = "Telefon uygulamaları",
                icon = Icons.Rounded.Apps,
                accent = Color(0xFF90CAF9),
                onClick = onOpenApps,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_apps")
            )
            MenuBigCard(
                title = "PiP Penceresi",
                subtitle = "Köşe oynatıcı: $pipLabel",
                icon = Icons.Rounded.PictureInPictureAlt,
                accent = if (pipMode != AutoPipMode.NONE) accents.emerald else Color(0xFF7B8FA6),
                badgeText = pipLabel.uppercase(Locale.getDefault()),
                isActive = pipMode != AutoPipMode.NONE,
                onClick = onCyclePip,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_pip")
            )
        }
    }
}

@Composable
private fun AppearanceMenuGrid(
    userPrefs: UserPreferences,
    onSelectLayout: (AutoHomeLayout) -> Unit,
    onSelectTheme: (CockpitThemePreset) -> Unit,
    onToggleNightMode: () -> Unit,
    onToggleAmbientGlow: () -> Unit,
    onOpenAdvancedStyle: () -> Unit
) {
    val accents = LocalCockpitAccents.current
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Row 1: 4 big Home Layout cards
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AutoHomeLayout.entries.forEach { layout ->
                val isSelected = userPrefs.autoHomeLayout == layout
                val shortLabel = when (layout) {
                    AutoHomeLayout.CLASSIC_SPLIT -> "Klasik Kokpit"
                    AutoHomeLayout.MEDIA_FIRST -> "Multimedya"
                    AutoHomeLayout.TILE_LAUNCHER -> "Kartlı Menü"
                    AutoHomeLayout.MINIMAL_CLUSTER -> "Sade Gösterge"
                    AutoHomeLayout.MAP_OVERLAY -> "Harita + Medya"
                }
                val icon = when (layout) {
                    AutoHomeLayout.CLASSIC_SPLIT -> Icons.Rounded.ViewQuilt
                    AutoHomeLayout.MEDIA_FIRST -> Icons.Rounded.PlayCircle
                    AutoHomeLayout.TILE_LAUNCHER -> Icons.Rounded.GridView
                    AutoHomeLayout.MINIMAL_CLUSTER -> Icons.Rounded.Dashboard
                    AutoHomeLayout.MAP_OVERLAY -> Icons.Rounded.Map
                }
                MenuBigCard(
                    title = shortLabel,
                    subtitle = if (isSelected) "Seçili ana ekran" else "Dokun ve uygula",
                    icon = icon,
                    accent = if (isSelected) accents.cyan else Color(0xFF7B8FA6),
                    badgeText = if (isSelected) "AKTİF" else null,
                    isActive = isSelected,
                    onClick = { onSelectLayout(layout) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("auto_menu_layout_${layout.name.lowercase()}")
                )
            }
        }

        // Row 2: Theme swatches card + Night Mode + Ambient Edge Glow + Advanced Style
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Wide theme colors card
            Surface(
                color = Color(0xFF101926).copy(alpha = 0.90f),
                border = BorderStroke(1.dp, accents.cyan.copy(alpha = 0.42f)),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .weight(1.7f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.SpaceBetween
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
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = accents.cyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Tema Renkleri",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                        Text(
                            text = userPrefs.themePreset.label,
                            color = accents.cyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CockpitThemePreset.entries.forEach { preset ->
                            val isSelected = userPrefs.themePreset == preset
                            val color = preset.swatchColor()
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { onSelectTheme(preset) }
                                    .testTag("auto_menu_theme_${preset.name.lowercase()}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(if (isSelected) 38.dp else 30.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (isSelected) 3.dp else 1.dp,
                                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.28f),
                                            shape = CircleShape
                                        )
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = preset.label,
                                            tint = Color.Black.copy(alpha = 0.72f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            MenuBigCard(
                title = "Gece Modu",
                subtitle = if (userPrefs.cinemaNightMode) "Yumuşak sinema ışığı" else "Standart parlaklık",
                icon = Icons.Rounded.DarkMode,
                accent = if (userPrefs.cinemaNightMode) accents.cyan else Color(0xFF7B8FA6),
                badgeText = if (userPrefs.cinemaNightMode) "AÇIK" else "KAPALI",
                isActive = userPrefs.cinemaNightMode,
                onClick = onToggleNightMode,
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_night")
            )

            MenuBigCard(
                title = "Kenar Işığı",
                subtitle = if (userPrefs.ambientEdgeGlowEnabled) "Hız & G-Force LED" else "Kapalı",
                icon = Icons.Rounded.AutoAwesome,
                accent = if (userPrefs.ambientEdgeGlowEnabled) accents.amber else Color(0xFF7B8FA6),
                badgeText = if (userPrefs.ambientEdgeGlowEnabled) "AÇIK" else "KAPALI",
                isActive = userPrefs.ambientEdgeGlowEnabled,
                onClick = onToggleAmbientGlow,
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_edge_glow")
            )

            MenuBigCard(
                title = "Gelişmiş Stil",
                subtitle = "Duvar kağıdı & marka",
                icon = Icons.Rounded.Tune,
                accent = Color(0xFFB39DDB),
                onClick = onOpenAdvancedStyle,
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_advanced_style")
            )
        }
    }
}

@Composable
private fun SystemMenuGrid(
    userPrefs: UserPreferences,
    weatherState: WeatherUiState,
    headingUp: Boolean,
    onTriggerVoice: () -> Unit,
    onOpenWeather: () -> Unit,
    onToggleHeadingUp: () -> Unit,
    onOpenObd: () -> Unit,
    onOpenStyleDialog: () -> Unit,
    onOpenEmergency: () -> Unit
) {
    val accents = LocalCockpitAccents.current
    val weatherDetail = when (weatherState) {
        is WeatherUiState.Success -> "${weatherState.info.temperatureC}°C • ${weatherState.info.conditionText}"
        WeatherUiState.Loading -> "Güncelleniyor..."
        is WeatherUiState.Error -> weatherState.cached?.let { "${it.temperatureC}°C • ${it.conditionText}" } ?: "Veri yok"
    }
    val plateLabel = userPrefs.licensePlate.ifBlank { "Plaka eklenmedi" }
    val carLabel = userPrefs.carModelLabel.ifBlank { userPrefs.carBrandBadge.label }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MenuBigCard(
                title = "Sesli Asistan",
                subtitle = "Rota, radyo, müzik komutu",
                icon = Icons.Rounded.Mic,
                accent = accents.cyan,
                onClick = onTriggerVoice,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_voice")
            )
            MenuBigCard(
                title = "Hava Durumu",
                subtitle = weatherDetail,
                icon = Icons.Rounded.WbCloudy,
                accent = accents.amber,
                onClick = onOpenWeather,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_weather")
            )
            MenuBigCard(
                title = "Harita Yönü",
                subtitle = if (headingUp) "Gidiş yönü yukarıda" else "Kuzey sabit yukarıda",
                icon = Icons.Rounded.Explore,
                accent = accents.emerald,
                badgeText = if (headingUp) "GİDİŞ" else "KUZEY",
                onClick = onToggleHeadingUp,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_heading")
            )
            MenuBigCard(
                title = "OBD / Araç",
                subtitle = "RPM, hararet, arıza & eko",
                icon = Icons.Rounded.Speed,
                accent = accents.emerald,
                badgeText = "ELM327",
                onClick = onOpenObd,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_obd")
            )
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MenuBigCard(
                title = carLabel,
                subtitle = plateLabel,
                icon = Icons.Rounded.DirectionsCar,
                accent = Color(0xFF90CAF9),
                badgeText = userPrefs.carBrandBadge.monogram,
                onClick = onOpenStyleDialog,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_vehicle")
            )
            MenuBigCard(
                title = "Gelişmiş Stil",
                subtitle = "Arka plan, marka, panel",
                icon = Icons.Rounded.Tune,
                accent = Color(0xFFB39DDB),
                onClick = onOpenStyleDialog,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_system_style")
            )
            MenuBigCard(
                title = "Acil Durum 112",
                subtitle = "Konum & hızlı destek",
                icon = Icons.Rounded.Emergency,
                accent = accents.coral,
                badgeText = "112",
                isActive = true,
                highlightContainer = true,
                onClick = onOpenEmergency,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("auto_menu_card_emergency")
            )
        }
    }
}

@Composable
private fun MenuBigCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    isActive: Boolean = false,
    highlightContainer: Boolean = false
) {
    val bgBrush = when {
        highlightContainer -> Brush.linearGradient(
            listOf(
                accent.copy(alpha = 0.34f),
                Color(0xFF1E0D0D).copy(alpha = 0.95f)
            )
        )
        isActive -> Brush.linearGradient(
            listOf(
                accent.copy(alpha = 0.20f),
                Color(0xFF17120E).copy(alpha = 0.95f)
            )
        )
        else -> Brush.linearGradient(
            listOf(
                Color(0xFF1C1713).copy(alpha = 0.92f),
                Color(0xFF100D0B).copy(alpha = 0.96f)
            )
        )
    }

    val borderColor = if (isActive || highlightContainer) {
        accent.copy(alpha = 0.82f)
    } else {
        accent.copy(alpha = 0.28f)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(bgBrush)
            .border(
                width = if (isActive || highlightContainer) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(22.dp)
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = if (highlightContainer) 0.30f else 0.18f))
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = if (highlightContainer) Color.White else accent,
                        modifier = Modifier.size(25.dp)
                    )
                }

                if (badgeText != null) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (isActive || highlightContainer) accent.copy(alpha = 0.28f)
                                else Color.White.copy(alpha = 0.10f)
                            )
                            .border(
                                1.dp,
                                if (isActive || highlightContainer) accent.copy(alpha = 0.72f)
                                else Color.White.copy(alpha = 0.18f),
                                CircleShape
                            )
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = badgeText,
                            color = if (highlightContainer) Color.White else if (isActive) accent else Color.White.copy(alpha = 0.85f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = if (highlightContainer) 0.86f else 0.68f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
