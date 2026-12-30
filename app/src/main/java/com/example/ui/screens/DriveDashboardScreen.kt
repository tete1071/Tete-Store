package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.VoiceOverOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.EvStation
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Work
import com.example.R
import com.example.auto.AutoDashboardScreen
import com.example.auto.formatCompass
import com.example.data.local.FuelType
import com.example.data.local.MapTileStyle
import com.example.data.local.ParkedCarLocation
import com.example.data.local.RoutePinEntity
import com.example.data.local.SavedPlace
import com.example.data.local.SpeedometerStyle
import com.example.data.local.UserPreferences
import com.example.data.local.VehicleProfile
import com.example.data.poi.NearbyPoi
import com.example.data.radio.RadioStation
import com.example.data.weather.WeatherUiState
import com.example.location.TelemetryState
import com.example.location.TripAnalyticsCalculator
import com.example.data.cloud.GoogleUserProfile
import com.example.ui.components.BronzeArtworkKind
import com.example.ui.components.BronzeHeroPlayerCard
import com.example.ui.components.BronzeQuickAccessCard
import com.example.ui.components.CompactGoogleSignInBanner
import com.example.ui.components.RoutePathCanvas
import com.example.ui.components.SpeedometerGauge
import com.example.ui.components.timeOfDayGreeting
import com.example.ui.theme.BronzeCardBorder
import com.example.ui.theme.BronzeCopperGlow
import com.example.ui.theme.BronzeGold
import com.example.ui.theme.BronzeMutedText
import com.example.ui.theme.BronzeObsidianBg
import com.example.ui.theme.BronzeWarmWhite
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily
import com.example.update.AppUpdateChecker
import com.example.update.AppUpdateUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.sp

private val SpeedLimitPresets = listOf(0, 50, 80, 90, 110, 130)

@Composable
fun DriveDashboardScreen(
    telemetry: TelemetryState,
    weatherState: WeatherUiState,
    userPreferences: UserPreferences,
    hasLocationPermission: Boolean,
    activeRadioStation: RadioStation?,
    isRadioPlaying: Boolean,
    pois: List<NearbyPoi> = emptyList(),
    pins: List<RoutePinEntity> = emptyList(),
    overdueReminderCount: Int = 0,
    isFullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {},
    onToggleVoiceAlerts: () -> Unit = {},
    onSaveVehicleProfile: (FuelType, Double, Double) -> Unit = { _, _, _ -> },
    onSetMapStyle: (MapTileStyle) -> Unit = {},
    onToggleMapFollowHeading: () -> Unit = {},
    onOpenFullscreenMap: () -> Unit = {},
    onDropPin: (category: String, label: String) -> Unit = { _, _ -> },
    onAcknowledgeBreak: () -> Unit = {},
    onOpenGarage: () -> Unit = {},
    onOpenSettings: () -> Unit = onOpenGarage,
    onOpenPerformance: () -> Unit = {},
    onOpenPois: () -> Unit = {},
    onOpenHud: () -> Unit = {},
    onOpenEmergency: () -> Unit = {},
    onOpenYouTubeMedia: () -> Unit = {},
    onOpenYtMusic: () -> Unit = onOpenYouTubeMedia,
    onOpenTv: () -> Unit = {},
    onOpenTrips: () -> Unit = {},
    onSaveParkedCar: () -> Unit = {},
    onClearParkedCar: () -> Unit = {},
    onRequestLocationPermission: () -> Unit,
    onToggleTrip: () -> Unit,
    onResetMetrics: () -> Unit,
    onSelectSpeedLimit: (Int) -> Unit,
    onOpenWeather: () -> Unit,
    onToggleRadioPlayPause: () -> Unit,
    onPrevRadio: () -> Unit = {},
    onNextRadio: () -> Unit,
    onOpenRadio: () -> Unit,
    updateUiState: AppUpdateUiState = AppUpdateUiState.Idle,
    updateBannerDismissed: Boolean = false,
    onDismissUpdateBanner: () -> Unit = {},
    googleUser: GoogleUserProfile? = null,
    onAuthError: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val gold = if (accents.cyan == Color(0xFF22D3EE)) BronzeGold else accents.cyan
    val scrollState = rememberScrollState()
    val isOverLimit = telemetry.speedLimitKmh > 0 && telemetry.currentSpeedKmh > telemetry.speedLimitKmh
    var showFuelDialog by rememberSaveable { mutableStateOf(false) }
    var showCarModeDialog by rememberSaveable { mutableStateOf(false) }
    val greeting = remember { timeOfDayGreeting() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(BronzeObsidianBg),
        contentAlignment = Alignment.TopCenter
    ) {
        // Ambient obsidian-bronze radial spotlight glow behind hero section
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            BronzeCopperGlow.copy(alpha = 0.24f),
                            Color(0xFF1A110A).copy(alpha = 0.42f),
                            Color.Transparent
                        ),
                        center = Offset(540f, 340f),
                        radius = 860f
                    )
                )
        )

        val isLandscapeCockpit = maxWidth >= 660.dp

        Column(
            modifier = Modifier
                .widthIn(max = if (isFullscreen || isLandscapeCockpit) 1200.dp else 680.dp)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Luxury Greeting Header + "Arabada aç" Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = greeting,
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 31.sp,
                        lineHeight = 34.sp,
                        color = BronzeWarmWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    val weatherLabel = when (weatherState) {
                        WeatherUiState.Loading -> "..."
                        is WeatherUiState.Error -> weatherState.cached?.let { "${it.temperatureC}°C" } ?: "--°C"
                        is WeatherUiState.Success -> "${weatherState.info.temperatureC}°C"
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(
                                    if (telemetry.isAutoConnected) accents.emerald else gold.copy(alpha = 0.7f),
                                    CircleShape
                                )
                        )
                        Text(
                            text = if (telemetry.isAutoConnected) {
                                "Android Auto bağlı • $weatherLabel"
                            } else {
                                "YolDostu • $weatherLabel"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = BronzeMutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    onClick = { showCarModeDialog = true },
                    shape = CircleShape,
                    color = Color(0xFF1A1511).copy(alpha = 0.90f),
                    border = BorderStroke(1.dp, gold.copy(alpha = 0.34f)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("open_in_car_pill_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsCar,
                            contentDescription = "Arabada aç",
                            tint = gold,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Arabada aç",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = BronzeWarmWhite,
                            maxLines = 1
                        )
                    }
                }
            }

            // Hero Now-Playing Card with original YolDostu bronze emblem
            BronzeHeroPlayerCard(
                categoryLabel = activeRadioStation?.category?.ifBlank { "RADYO" } ?: "RADYO",
                title = activeRadioStation?.name ?: "Canlı Radyo",
                statusLabel = if (isRadioPlaying) "CANLI ÇALIYOR" else "HAZIR",
                isPlaying = isRadioPlaying,
                onPrev = onPrevRadio,
                onPlayPause = onToggleRadioPlayPause,
                onNext = onNextRadio,
                onCardClick = onOpenRadio,
                trailingBadge = if (telemetry.currentSpeedKmh >= 1f || telemetry.isTracking) {
                    {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF18130F).copy(alpha = 0.84f),
                            border = BorderStroke(1.dp, gold.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = "${telemetry.currentSpeedKmh.roundToInt()} km/s",
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = gold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                } else {
                    null
                }
            )

            // Quick Access 2x3 Illustrated Bronze Grid
            Text(
                text = "Hızlı erişim",
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 21.sp,
                color = BronzeWarmWhite,
                modifier = Modifier.padding(top = 2.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BronzeQuickAccessCard(
                        eyebrow = "Video",
                        title = "YouTube",
                        icon = Icons.Rounded.PlayArrow,
                        artwork = BronzeArtworkKind.YOUTUBE,
                        onClick = onOpenYouTubeMedia,
                        testTag = "quick_card_youtube",
                        modifier = Modifier.weight(1f)
                    )
                    BronzeQuickAccessCard(
                        eyebrow = "Türkçe",
                        title = "Müzik",
                        icon = Icons.Rounded.MusicNote,
                        artwork = BronzeArtworkKind.MUSIC,
                        onClick = onOpenYtMusic,
                        testTag = "quick_card_music",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BronzeQuickAccessCard(
                        eyebrow = "Ulusal",
                        title = "Canlı TV",
                        icon = Icons.Rounded.LiveTv,
                        artwork = BronzeArtworkKind.TV,
                        onClick = onOpenTv,
                        testTag = "quick_card_tv",
                        modifier = Modifier.weight(1f)
                    )
                    BronzeQuickAccessCard(
                        eyebrow = "İnternet",
                        title = "Radyo",
                        icon = Icons.Rounded.GraphicEq,
                        artwork = BronzeArtworkKind.RADIO,
                        badgeActive = isRadioPlaying,
                        onClick = onOpenRadio,
                        testTag = "quick_card_radio",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BronzeQuickAccessCard(
                        eyebrow = "Yol arkadaşı",
                        title = "Yolculuk",
                        icon = Icons.Rounded.Route,
                        artwork = BronzeArtworkKind.TRIP,
                        onClick = onOpenTrips,
                        testTag = "quick_card_trips",
                        modifier = Modifier.weight(1f)
                    )
                    BronzeQuickAccessCard(
                        eyebrow = "Araç & Bakım",
                        title = "Garaj",
                        icon = Icons.Rounded.Build,
                        artwork = BronzeArtworkKind.WEB,
                        badgeActive = overdueReminderCount > 0,
                        onClick = onOpenGarage,
                        testTag = "quick_card_garage",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val availableUpdate = (updateUiState as? AppUpdateUiState.UpdateAvailable)?.info
            if (availableUpdate != null && !updateBannerDismissed) {
                val context = LocalContext.current
                val isPlayInstall = remember(context) { AppUpdateChecker.isInstalledFromPlayStore(context) }
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = accents.emerald.copy(alpha = 0.14f)
                    ),
                    border = BorderStroke(1.dp, accents.emerald.copy(alpha = 0.6f)),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.testTag("home_update_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = accents.emerald,
                            modifier = Modifier.size(26.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Yeni sürüm hazır: v${availableUpdate.latestVersion}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isPlayInstall) {
                                    "Google Play'den güncelleyin — ayarlarınız korunur."
                                } else {
                                    "İndirip üzerine kurun — ayarlarınız korunur."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = onDismissUpdateBanner,
                            modifier = Modifier.testTag("update_banner_dismiss_button")
                        ) {
                            Text("Sonra")
                        }
                        Button(
                            onClick = { AppUpdateChecker.openUpdateTarget(context, availableUpdate) },
                            modifier = Modifier.testTag("update_banner_action_button"),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text("Güncelle", maxLines = 1)
                        }
                    }
                }
            }

            if (!hasLocationPermission) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = accents.amber.copy(alpha = 0.14f)
                    ),
                    border = BorderStroke(1.dp, accents.amber.copy(alpha = 0.5f)),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = accents.amber,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.location_permission_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.location_permission_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onRequestLocationPermission,
                            modifier = Modifier.testTag("grant_location_button"),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(stringResource(R.string.grant_permission))
                        }
                    }
                }
            }

            if (telemetry.breakReminderTriggered) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = accents.coral.copy(alpha = 0.16f)),
                    border = BorderStroke(1.dp, accents.coral),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Coffee, contentDescription = null, tint = accents.coral)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Uzun Sürüş Mola Uyarısı",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = accents.coral
                            )
                            Text(
                                text = "${telemetry.continuousDrivingSeconds / 60} dk aralıksız sürüş. Kısa bir mola önerilir.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Button(onClick = onAcknowledgeBreak) {
                            Text("Mola Verdim")
                        }
                    }
                }
            }

            // Cockpit Quick Tools Strip
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    FilterChip(
                        selected = false,
                        onClick = onOpenWeather,
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.WbSunny,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = gold
                            )
                        },
                        label = { Text("Hava Durumu") },
                        modifier = Modifier.testTag("quick_tool_weather")
                    )
                }
                item {
                    FilterChip(
                        selected = userPreferences.voiceAlertsEnabled,
                        onClick = onToggleVoiceAlerts,
                        leadingIcon = {
                            Icon(
                                if (userPreferences.voiceAlertsEnabled) {
                                    Icons.Rounded.RecordVoiceOver
                                } else {
                                    Icons.Rounded.VoiceOverOff
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = if (userPreferences.voiceAlertsEnabled) accents.emerald else BronzeMutedText
                            )
                        },
                        label = { Text("Sesli Uyarı") },
                        modifier = Modifier.testTag("drive_voice_alert_button")
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = { showFuelDialog = true },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.LocalGasStation,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = accents.amber
                            )
                        },
                        label = { Text("Yakıt") },
                        modifier = Modifier.testTag("drive_fuel_settings_button")
                    )
                }
                item {
                    FilterChip(
                        selected = isFullscreen,
                        onClick = onToggleFullscreen,
                        leadingIcon = {
                            Icon(
                                if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = gold
                            )
                        },
                        label = { Text(if (isFullscreen) "Normal" else "Tam Ekran") },
                        modifier = Modifier.testTag("drive_fullscreen_button")
                    )
                }
                item {
                    FilterChip(
                        selected = overdueReminderCount > 0,
                        onClick = onOpenGarage,
                        leadingIcon = { Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = {
                            Text(
                                if (overdueReminderCount > 0) "Garaj ($overdueReminderCount!)" else "Garaj & Bakım"
                            )
                        },
                        modifier = Modifier.testTag("quick_tool_garage")
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = onOpenPois,
                        leadingIcon = { Icon(Icons.Rounded.EvStation, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = {
                            Text(if (pois.isNotEmpty()) "Yakın Nokta (${pois.size})" else "Yakın İstasyon")
                        },
                        modifier = Modifier.testTag("quick_tool_pois")
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = onOpenPerformance,
                        leadingIcon = { Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("0–100 & G") },
                        modifier = Modifier.testTag("quick_tool_perf")
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = onOpenHud,
                        leadingIcon = { Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("HUD Modu") },
                        modifier = Modifier.testTag("quick_tool_hud")
                    )
                }
                item {
                    FilterChip(
                        selected = false,
                        onClick = onOpenEmergency,
                        leadingIcon = { Icon(Icons.Rounded.Emergency, contentDescription = null, modifier = Modifier.size(16.dp), tint = accents.coral) },
                        label = { Text("Acil 112") },
                        modifier = Modifier.testTag("quick_tool_emergency")
                    )
                }
            }

            if (isLandscapeCockpit) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SpeedGaugeSection(
                            telemetry = telemetry,
                            isOverLimit = isOverLimit,
                            speedometerStyle = userPreferences.speedometerStyle,
                            hasLocationPermission = hasLocationPermission,
                            onRequestLocationPermission = onRequestLocationPermission,
                            onToggleTrip = onToggleTrip,
                            onResetMetrics = onResetMetrics,
                            onSelectSpeedLimit = onSelectSpeedLimit
                        )
                        HomeWorkQuickCard(
                            homePlace = userPreferences.homePlace,
                            workPlace = userPreferences.workPlace,
                            currentLat = telemetry.lastLatitude,
                            currentLon = telemetry.lastLongitude
                        )
                        ParkedCarCard(
                            parkedCar = userPreferences.parkedCar,
                            currentLat = telemetry.lastLatitude,
                            currentLon = telemetry.lastLongitude,
                            onSaveParkedCar = onSaveParkedCar,
                            onClearParkedCar = onClearParkedCar
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TelemetryMetricsSection(telemetry = telemetry)
                        MiniRadioControlCard(
                            station = activeRadioStation,
                            isPlaying = isRadioPlaying,
                            onTogglePlayPause = onToggleRadioPlayPause,
                            onNext = onNextRadio,
                            onOpenRadio = onOpenRadio
                        )
                        LiveRouteCanvasCard(
                            telemetry = telemetry,
                            userPreferences = userPreferences,
                            pois = pois,
                            pins = pins,
                            onSetMapStyle = onSetMapStyle,
                            onToggleHeadingUp = onToggleMapFollowHeading,
                            onOpenFullscreenMap = onOpenFullscreenMap,
                            onDropPin = onDropPin
                        )
                    }
                }
            } else {
                SpeedGaugeSection(
                    telemetry = telemetry,
                    isOverLimit = isOverLimit,
                    speedometerStyle = userPreferences.speedometerStyle,
                    hasLocationPermission = hasLocationPermission,
                    onRequestLocationPermission = onRequestLocationPermission,
                    onToggleTrip = onToggleTrip,
                    onResetMetrics = onResetMetrics,
                    onSelectSpeedLimit = onSelectSpeedLimit
                )
                TelemetryMetricsSection(telemetry = telemetry)
                HomeWorkQuickCard(
                    homePlace = userPreferences.homePlace,
                    workPlace = userPreferences.workPlace,
                    currentLat = telemetry.lastLatitude,
                    currentLon = telemetry.lastLongitude
                )
                ParkedCarCard(
                    parkedCar = userPreferences.parkedCar,
                    currentLat = telemetry.lastLatitude,
                    currentLon = telemetry.lastLongitude,
                    onSaveParkedCar = onSaveParkedCar,
                    onClearParkedCar = onClearParkedCar
                )
                MiniRadioControlCard(
                    station = activeRadioStation,
                    isPlaying = isRadioPlaying,
                    onTogglePlayPause = onToggleRadioPlayPause,
                    onNext = onNextRadio,
                    onOpenRadio = onOpenRadio
                )
                LiveRouteCanvasCard(
                    telemetry = telemetry,
                    userPreferences = userPreferences,
                    pois = pois,
                    pins = pins,
                    onSetMapStyle = onSetMapStyle,
                    onToggleHeadingUp = onToggleMapFollowHeading,
                    onOpenFullscreenMap = onOpenFullscreenMap,
                    onDropPin = onDropPin
                )
            }

            // Generous clearance for the floating obsidian-bronze bottom dock
            Spacer(modifier = Modifier.height(84.dp))
        }
    }

    if (showCarModeDialog) {
        AlertDialog(
            onDismissRequest = { showCarModeDialog = false },
            containerColor = Color(0xFF15120F),
            titleContentColor = BronzeWarmWhite,
            textContentColor = BronzeMutedText,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.DirectionsCar, contentDescription = null, tint = gold)
                    Text("Araç Modu • Android Auto", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (telemetry.isAutoConnected) {
                            "Android Auto aktif olarak bağlı. Telefon ve araç ekranı eş zamanlı senkronize çalışıyor."
                        } else {
                            "Telefonunu aracına bağladığında YolDostu bronz kokpit otomatik olarak açılır. Aşağıdan hızlı araç modlarını başlatabilirsin."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = BronzeWarmWhite.copy(alpha = 0.86f)
                    )
                    Button(
                        onClick = {
                            showCarModeDialog = false
                            onOpenHud()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = gold,
                            contentColor = Color(0xFF16110D)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("car_dialog_hud_button")
                    ) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Cam Yansıtma (HUD) Aç", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            showCarModeDialog = false
                            onToggleTrip()
                        },
                        border = BorderStroke(1.dp, gold.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("car_dialog_trip_button")
                    ) {
                        Icon(
                            if (telemetry.isTracking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = gold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (telemetry.isTracking) "Sürüş Kaydını Durdur" else "Sürüş Kaydını Başlat",
                            color = BronzeWarmWhite
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            showCarModeDialog = false
                            onOpenSettings()
                        },
                        border = BorderStroke(1.dp, BronzeCardBorder),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("car_dialog_settings_button")
                    ) {
                        Text("Kokpit & Tema Ayarları", color = BronzeMutedText)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCarModeDialog = false }) {
                    Text("Kapat", color = gold)
                }
            }
        )
    }

    if (showFuelDialog) {
        VehicleFuelSettingsDialog(
            initialProfile = userPreferences.vehicleProfile,
            onDismiss = { showFuelDialog = false },
            onSave = { fuelType, consumption, price ->
                onSaveVehicleProfile(fuelType, consumption, price)
                showFuelDialog = false
            }
        )
    }
}

@Composable
private fun ParkedCarCard(
    parkedCar: ParkedCarLocation?,
    currentLat: Double?,
    currentLon: Double?,
    onSaveParkedCar: () -> Unit,
    onClearParkedCar: () -> Unit
) {
    val context = LocalContext.current
    val accents = LocalCockpitAccents.current
    val timeFmt = remember { SimpleDateFormat("dd MMM • HH:mm", Locale.forLanguageTag("tr-TR")) }

    if (parkedCar == null) {
        if (currentLat != null && currentLon != null) {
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalParking,
                            contentDescription = null,
                            tint = accents.emerald
                        )
                        Column {
                            Text(
                                text = "Aracım Burada",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Android Auto kesilince otomatik veya buradan manuel kaydedilir",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onSaveParkedCar,
                        modifier = Modifier.testTag("save_parked_car_button")
                    ) {
                        Text("Kaydet")
                    }
                }
            }
        }
        return
    }

    val distanceText = if (currentLat != null && currentLon != null) {
        val dist = TripAnalyticsCalculator.haversineMeters(currentLat, currentLon, parkedCar.latitude, parkedCar.longitude)
        val bearing = TripAnalyticsCalculator.bearingDegrees(currentLat, currentLon, parkedCar.latitude, parkedCar.longitude)
        "${AutoDashboardScreen.formatDistance(dist)} • ${formatCompass(bearing)}"
    } else {
        "Konum kaydedildi"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = accents.emerald.copy(alpha = 0.1f)),
        border = BorderStroke(1.dp, accents.emerald.copy(alpha = 0.55f)),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.testTag("parked_car_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = accents.emerald.copy(alpha = 0.2f),
                shape = CircleShape,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.LocalParking,
                        contentDescription = null,
                        tint = accents.emerald
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Aracım Burada • $distanceText",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accents.emerald
                )
                Text(
                    text = buildString {
                        append(parkedCar.address ?: "${String.format(Locale.US, "%.4f, %.4f", parkedCar.latitude, parkedCar.longitude)}")
                        append(" • ")
                        append(timeFmt.format(Date(parkedCar.savedAtMillis)))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FilledIconButton(
                onClick = {
                    val walkIntent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("google.navigation:q=${parkedCar.latitude},${parkedCar.longitude}&mode=w")
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    val startedWalk = runCatching { context.startActivity(walkIntent) }.isSuccess
                    if (!startedWalk) {
                        val fallbackUri = Uri.parse(
                            "geo:${parkedCar.latitude},${parkedCar.longitude}?q=${parkedCar.latitude},${parkedCar.longitude}(Aracım)"
                        )
                        val mapIntent = Intent(Intent.ACTION_VIEW, fallbackUri).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(mapIntent) }
                    }
                },
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = accents.emerald,
                    contentColor = Color(0xFF042219)
                ),
                modifier = Modifier.testTag("navigate_parked_car_button")
            ) {
                Icon(Icons.Rounded.DirectionsWalk, contentDescription = "Araca Yürü")
            }
            IconButton(
                onClick = onClearParkedCar,
                modifier = Modifier.testTag("clear_parked_car_button")
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Park Yerini Temizle")
            }
        }
    }
}

@Composable
private fun SpeedGaugeSection(
    telemetry: TelemetryState,
    isOverLimit: Boolean,
    speedometerStyle: SpeedometerStyle = SpeedometerStyle.CLASSIC,
    hasLocationPermission: Boolean,
    onRequestLocationPermission: () -> Unit,
    onToggleTrip: () -> Unit,
    onResetMetrics: () -> Unit,
    onSelectSpeedLimit: (Int) -> Unit
) {
    val accents = LocalCockpitAccents.current

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (isOverLimit) accents.coral else accents.cardBorder),
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SpeedometerGauge(
                speedKmh = telemetry.currentSpeedKmh,
                isTracking = telemetry.isTracking,
                isAutoSpeed = telemetry.carHardwareSpeedKmh != null,
                speedLimitKmh = telemetry.speedLimitKmh,
                style = speedometerStyle,
                modifier = Modifier.widthIn(max = 310.dp)
            )

            // Speed Limit Selector Row
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = if (isOverLimit) accents.coral else accents.amber,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Hız Limiti Uyarısı",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = if (telemetry.speedLimitKmh > 0) "${telemetry.speedLimitKmh} km/s" else "Kapalı",
                        fontFamily = MonoFontFamily,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isOverLimit) accents.coral else accents.cyan
                    )
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(SpeedLimitPresets, key = { it }) { preset ->
                        val selected = telemetry.speedLimitKmh == preset
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectSpeedLimit(preset) },
                            label = {
                                Text(if (preset == 0) "Kapalı" else "$preset")
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (preset > 0 && isOverLimit) {
                                    accents.coral.copy(alpha = 0.24f)
                                } else {
                                    accents.cyan.copy(alpha = 0.22f)
                                },
                                selectedLabelColor = if (preset > 0 && isOverLimit) accents.coral else accents.cyan
                            ),
                            modifier = Modifier.testTag("speed_limit_chip_$preset")
                        )
                    }
                }
            }

            // Start/Stop + Reset Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        if (!hasLocationPermission) {
                            onRequestLocationPermission()
                        } else {
                            onToggleTrip()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (telemetry.isTracking) accents.coral else accents.emerald,
                        contentColor = if (telemetry.isTracking) Color.White else Color(0xFF032218)
                    ),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("toggle_trip_button")
                ) {
                    Icon(
                        imageVector = if (telemetry.isTracking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (telemetry.isTracking) {
                            stringResource(R.string.stop_trip)
                        } else {
                            stringResource(R.string.start_trip)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!telemetry.isTracking && (telemetry.distanceMeters > 0.0 || telemetry.maxSpeedKmh > 0f)) {
                    OutlinedButton(
                        onClick = onResetMetrics,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("reset_metrics_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Sıfırla",
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sıfırla")
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryMetricsSection(telemetry: TelemetryState) {
    val accents = LocalCockpitAccents.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TelemetryMetricTile(
                icon = Icons.Rounded.Speed,
                label = stringResource(R.string.average_speed_label),
                value = "${telemetry.avgSpeedKmh.roundToInt()}",
                unit = "km/s",
                accentColor = accents.cyan,
                modifier = Modifier.weight(1f)
            )
            TelemetryMetricTile(
                icon = Icons.Rounded.TrendingUp,
                label = stringResource(R.string.max_speed_label),
                value = "${telemetry.maxSpeedKmh.roundToInt()}",
                unit = "km/s",
                accentColor = accents.coral,
                modifier = Modifier.weight(1f)
            )
            TelemetryMetricTile(
                icon = Icons.Rounded.Timer,
                label = stringResource(R.string.distance_label),
                value = AutoDashboardScreen.formatDistance(telemetry.distanceMeters),
                unit = AutoDashboardScreen.formatDuration(telemetry.elapsedSeconds),
                accentColor = accents.emerald,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TelemetryMetricTile(
                icon = Icons.Rounded.Explore,
                label = "Yön",
                value = formatCompass(telemetry.bearingDegrees).substringBefore(" "),
                unit = telemetry.bearingDegrees?.let { "${(((it % 360f) + 360f) % 360f).roundToInt()}°" } ?: "Bekleniyor",
                accentColor = accents.amber,
                modifier = Modifier.weight(1f)
            )
            TelemetryMetricTile(
                icon = Icons.Rounded.Terrain,
                label = "Rakım",
                value = telemetry.lastAltitudeMeters?.roundToInt()?.let { "$it" } ?: "--",
                unit = "metre",
                accentColor = accents.cyan,
                modifier = Modifier.weight(1f)
            )
            val acc = telemetry.accuracyMeters
            val gpsQuality = when {
                acc == null -> "Sinyal Yok" to MaterialTheme.colorScheme.onSurfaceVariant
                acc <= 10f -> "Güçlü • m" to accents.emerald
                acc <= 25f -> "İyi • m" to accents.cyan
                acc <= 45f -> "Orta • m" to accents.amber
                else -> "Zayıf • m" to accents.coral
            }
            TelemetryMetricTile(
                icon = Icons.Rounded.GpsFixed,
                label = "GPS Sinyal",
                value = acc?.roundToInt()?.let { "±$it" } ?: "--",
                unit = gpsQuality.first,
                accentColor = gpsQuality.second,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MiniRadioControlCard(
    station: RadioStation?,
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenRadio: () -> Unit
) {
    val accents = LocalCockpitAccents.current
    if (station == null) return

    Card(
        onClick = onOpenRadio,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (isPlaying) accents.emerald else accents.cardBorder),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("drive_mini_radio_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = (if (isPlaying) accents.emerald else accents.cyan).copy(alpha = 0.16f),
                shape = CircleShape,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Radio,
                        contentDescription = null,
                        tint = if (isPlaying) accents.emerald else accents.cyan,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = station.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${station.category} • ${if (isPlaying) "Canlı çalıyor" else "Radyoyu açmak için dokun"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FilledIconButton(
                onClick = onTogglePlayPause,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = accents.cyan,
                    contentColor = Color(0xFF042229)
                ),
                modifier = Modifier.testTag("drive_mini_radio_play_pause")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Radyoyu duraklat" else "Radyoyu oynat"
                )
            }

            IconButton(
                onClick = onNext,
                modifier = Modifier.testTag("drive_mini_radio_next")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Sonraki radyo"
                )
            }
        }
    }
}

@Composable
private fun HomeWorkQuickCard(
    homePlace: SavedPlace?,
    workPlace: SavedPlace?,
    currentLat: Double?,
    currentLon: Double?
) {
    if (homePlace == null && workPlace == null) return
    val context = LocalContext.current
    val accents = LocalCockpitAccents.current

    fun placeEtaLabel(place: SavedPlace): String {
        if (currentLat == null || currentLon == null) return place.address ?: "Kayıtlı"
        val distMeters = TripAnalyticsCalculator.haversineMeters(currentLat, currentLon, place.latitude, place.longitude)
        val etaMin = ((distMeters / 1000.0) / 45.0 * 60.0).roundToInt().coerceAtLeast(1)
        return "${AutoDashboardScreen.formatDistance(distMeters)} • ~$etaMin dk"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        homePlace?.let { home ->
            Card(
                onClick = {
                    val uri = Uri.parse("geo:${home.latitude},${home.longitude}?q=${home.latitude},${home.longitude}(Ev)")
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, accents.emerald.copy(alpha = 0.5f)),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Home, contentDescription = "Ev", tint = accents.emerald)
                    Column {
                        Text("Ev", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(placeEtaLabel(home), style = MaterialTheme.typography.labelSmall, color = accents.emerald, maxLines = 1)
                    }
                }
            }
        }
        workPlace?.let { work ->
            Card(
                onClick = {
                    val uri = Uri.parse("geo:${work.latitude},${work.longitude}?q=${work.latitude},${work.longitude}(İş)")
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, accents.cyan.copy(alpha = 0.5f)),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Work, contentDescription = "İş", tint = accents.cyan)
                    Column {
                        Text("İş", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(placeEtaLabel(work), style = MaterialTheme.typography.labelSmall, color = accents.cyan, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveRouteCanvasCard(
    telemetry: TelemetryState,
    userPreferences: UserPreferences,
    pois: List<NearbyPoi>,
    pins: List<RoutePinEntity>,
    onSetMapStyle: (MapTileStyle) -> Unit,
    onToggleHeadingUp: () -> Unit,
    onOpenFullscreenMap: () -> Unit,
    onDropPin: (category: String, label: String) -> Unit
) {
    val accents = LocalCockpitAccents.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accents.cardBorder),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (userPreferences.mapFollowHeading) {
                            "Canlı Harita (Gidiş Yönü)"
                        } else {
                            "Canlı Harita (Kuzey Yukarı)"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (telemetry.isTracking) {
                        Text(
                            text = "Puan: ${telemetry.liveDrivingScore} • ~${String.format(Locale.forLanguageTag("tr-TR"), "%.1f ₺", telemetry.liveEstimatedCost)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = accents.emerald
                        )
                    }
                }
                Text(
                    text = "${telemetry.pointCount} ${stringResource(R.string.points_label)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = accents.cyan
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(MapTileStyle.entries) { style ->
                    FilterChip(
                        selected = userPreferences.mapTileStyle == style,
                        onClick = { onSetMapStyle(style) },
                        label = { Text(style.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accents.cyan.copy(alpha = 0.2f),
                            selectedLabelColor = accents.cyan
                        )
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            RoutePathCanvas(
                points = telemetry.livePoints,
                tileStyle = userPreferences.mapTileStyle,
                interactive = true,
                speedLimitKmh = telemetry.speedLimitKmh,
                parkedCar = userPreferences.parkedCar,
                currentLat = telemetry.lastLatitude,
                currentLon = telemetry.lastLongitude,
                bearingDegrees = telemetry.bearingDegrees,
                headingUp = userPreferences.mapFollowHeading,
                onToggleHeadingUp = onToggleHeadingUp,
                onToggleFullscreen = onOpenFullscreenMap,
                pois = pois,
                routePins = pins,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.7f),
                        shape = MaterialTheme.shapes.small
                    )
            )
            if (telemetry.lastLatitude != null) {
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        Icon(
                            imageVector = Icons.Rounded.AddLocationAlt,
                            contentDescription = "İğne Bırak",
                            tint = accents.cyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    items(
                        listOf(
                            "BREAK" to "Mola İğnesi",
                            "RADAR" to "Radar",
                            "ROADWORK" to "Yol Çalışması",
                            "VIEW" to "Manzara"
                        )
                    ) { (cat, lbl) ->
                        FilterChip(
                            selected = false,
                            onClick = { onDropPin(cat, lbl) },
                            label = { Text(lbl) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VehicleFuelSettingsDialog(
    initialProfile: VehicleProfile,
    onDismiss: () -> Unit,
    onSave: (FuelType, Double, Double) -> Unit
) {
    var selectedFuel by remember { mutableStateOf(initialProfile.fuelType) }
    var consumptionText by remember { mutableStateOf(initialProfile.consumptionPer100Km.toString()) }
    var priceText by remember { mutableStateOf(initialProfile.pricePerUnit.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yakıt / Enerji Profili") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(FuelType.entries) { type ->
                        FilterChip(
                            selected = selectedFuel == type,
                            onClick = {
                                selectedFuel = type
                                consumptionText = type.defaultConsumption.toString()
                                priceText = type.defaultPricePerUnit.toString()
                            },
                            label = { Text(type.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = consumptionText,
                    onValueChange = { consumptionText = it },
                    label = { Text("Tüketim (${selectedFuel.unitLabel} / 100 km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Birim Fiyat (₺ / ${selectedFuel.unitLabel})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cons = consumptionText.replace(",", ".").toDoubleOrNull()
                        ?: selectedFuel.defaultConsumption
                    val price = priceText.replace(",", ".").toDoubleOrNull()
                        ?: selectedFuel.defaultPricePerUnit
                    onSave(selectedFuel, cons, price)
                }
            ) {
                Text(stringResource(R.string.tv_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.tv_cancel))
            }
        }
    )
}

@Composable
private fun TelemetryMetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    unit: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accents.cardBorder),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.labelMedium,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
