package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auto.AutoDashboardScreen
import com.example.data.local.MapTileStyle
import com.example.data.local.RoutePinEntity
import com.example.data.local.TrackPointEntity
import com.example.data.local.TripEntity
import com.example.data.local.UserPreferences
import com.example.location.GpxExporter
import com.example.location.TripAnalyticsCalculator
import com.example.ui.components.RoutePathCanvas
import com.example.ui.components.SpeedAltitudeChart
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun TripDetailScreen(
    trip: TripEntity?,
    points: List<TrackPointEntity>,
    pins: List<RoutePinEntity> = emptyList(),
    allTrips: List<TripEntity>,
    speedLimitKmh: Int,
    userPreferences: UserPreferences,
    observeTripPoints: (Long) -> Flow<List<TrackPointEntity>>,
    onSetMapStyle: (MapTileStyle) -> Unit,
    onBackfillAddresses: (TripEntity, List<TrackPointEntity>) -> Unit,
    onBack: () -> Unit,
    onDeleteTrip: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val accents = LocalCockpitAccents.current

    var selectedPointIndex by remember(points.size) {
        mutableStateOf<Int?>(if (points.isNotEmpty()) points.lastIndex else null)
    }
    var isReplaying by remember { mutableStateOf(false) }
    var replaySpeed by remember { mutableIntStateOf(2) }
    var compareTripId by remember { mutableStateOf<Long?>(null) }
    var comparePoints by remember { mutableStateOf<List<TrackPointEntity>>(emptyList()) }

    val similarTrips = remember(trip, allTrips) {
        if (trip != null) TripAnalyticsCalculator.findSimilarTrips(trip, allTrips) else emptyList()
    }

    LaunchedEffect(trip?.id, points.size) {
        if (trip != null && points.isNotEmpty() && (trip.startAddress.isNullOrBlank() || trip.endAddress.isNullOrBlank())) {
            onBackfillAddresses(trip, points)
        }
    }

    LaunchedEffect(compareTripId) {
        val cid = compareTripId
        if (cid != null) {
            observeTripPoints(cid).collect { comparePoints = it }
        } else {
            comparePoints = emptyList()
        }
    }

    LaunchedEffect(isReplaying, replaySpeed, points.size) {
        if (!isReplaying || points.size < 2) return@LaunchedEffect
        var idx = selectedPointIndex ?: 0
        if (idx >= points.lastIndex) idx = 0
        while (isReplaying && idx <= points.lastIndex) {
            selectedPointIndex = idx
            if (idx == points.lastIndex) {
                isReplaying = false
                break
            }
            val delayMs = (320L / replaySpeed).coerceAtLeast(45L)
            delay(delayMs)
            idx++
        }
    }

    val analysis = remember(points, speedLimitKmh) {
        TripAnalyticsCalculator.analyze(points, speedLimitKmh)
    }
    val displayScore = if (points.size >= 2) analysis.drivingScore else (trip?.drivingScore ?: 100)
    val displayMoving = if (points.size >= 2) analysis.movingSeconds else (trip?.movingSeconds ?: 0L)
    val displayIdle = if (points.size >= 2) analysis.idleSeconds else (trip?.idleSeconds ?: 0L)
    val displayElevationGain = if (points.size >= 2) analysis.elevationGainMeters else (trip?.elevationGainMeters ?: 0.0)
    val displayCost = trip?.let {
        if (it.estimatedFuelCost > 0.0) it.estimatedFuelCost else userPreferences.vehicleProfile.estimateCost(it.distanceMeters)
    } ?: 0.0

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("trip_detail_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = trip?.title ?: stringResource(R.string.trip_detail_title),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (trip != null && (!trip.startAddress.isNullOrBlank() || !trip.endAddress.isNullOrBlank())) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Place,
                                contentDescription = null,
                                tint = accents.emerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${trip.startAddress ?: "Başlangıç"} → ${trip.endAddress ?: "Bitiş"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = accents.cyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (trip != null) {
                    IconButton(
                        onClick = { GpxExporter.shareTripGpx(context, trip, points) },
                        modifier = Modifier.testTag("trip_export_gpx_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileDownload,
                            contentDescription = "GPX Dışa Aktar",
                            tint = accents.cyan
                        )
                    }
                    IconButton(
                        onClick = { GpxExporter.shareTripSummaryText(context, trip) },
                        modifier = Modifier.testTag("trip_share_summary_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Özeti Paylaş",
                            tint = accents.emerald
                        )
                    }
                    IconButton(
                        onClick = {
                            onDeleteTrip(trip.id)
                            onBack()
                        },
                        modifier = Modifier.testTag("trip_detail_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.delete_trip),
                            tint = accents.coral
                        )
                    }
                }
            }

            // Map Style Selector
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MapTileStyle.entries) { style ->
                    FilterChip(
                        selected = userPreferences.mapTileStyle == style,
                        onClick = { onSetMapStyle(style) },
                        label = { Text(style.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accents.cyan.copy(alpha = 0.22f),
                            selectedLabelColor = accents.cyan
                        )
                    )
                }
            }

            // Interactive OSM Route Map
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, accents.cardBorder),
                shape = MaterialTheme.shapes.large
            ) {
                RoutePathCanvas(
                    points = points,
                    tileStyle = userPreferences.mapTileStyle,
                    interactive = true,
                    selectedIndex = selectedPointIndex,
                    comparisonPoints = comparePoints,
                    speedLimitKmh = speedLimitKmh,
                    routePins = pins,
                    emptyMessage = "Bu yolculukta GPS koordinat noktası kaydedilmemiş.",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(290.dp)
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.7f))
                )
            }

            if (pins.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, accents.cardBorder),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Yolculuk İğneleri (${pins.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(pins, key = { it.id }) { pin ->
                                FilterChip(
                                    selected = true,
                                    onClick = {},
                                    label = { Text(pin.label) }
                                )
                            }
                        }
                    }
                }
            }

            // Trip Replay Controls
            if (points.size >= 2) {
                val activeIdx = (selectedPointIndex ?: points.lastIndex).coerceIn(0, points.lastIndex)
                val activePt = points[activeIdx]

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, accents.cardBorder),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledIconButton(
                                onClick = { isReplaying = !isReplaying },
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = accents.cyan,
                                    contentColor = Color(0xFF042229)
                                ),
                                modifier = Modifier.testTag("trip_replay_play_pause")
                            ) {
                                Icon(
                                    imageVector = if (isReplaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isReplaying) "Tekrarı Duraklat" else "Yolculuğu Oynat"
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Yolculuk Tekrar Oynatma",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${activePt.speedKmh.roundToInt()} km/s • ${activePt.altitudeMeters.roundToInt()} m (${activeIdx + 1}/${points.size})",
                                    fontFamily = MonoFontFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accents.cyan
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(1, 2, 5).forEach { speedMult ->
                                    FilterChip(
                                        selected = replaySpeed == speedMult,
                                        onClick = { replaySpeed = speedMult },
                                        label = { Text("${speedMult}x") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = accents.amber.copy(alpha = 0.24f),
                                            selectedLabelColor = accents.amber
                                        )
                                    )
                                }
                            }
                        }

                        Slider(
                            value = activeIdx.toFloat(),
                            onValueChange = {
                                isReplaying = false
                                selectedPointIndex = it.roundToInt().coerceIn(0, points.lastIndex)
                            },
                            valueRange = 0f..points.lastIndex.toFloat()
                        )
                    }
                }

                // Interactive Speed & Altitude Chart
                SpeedAltitudeChart(
                    points = points,
                    selectedIndex = selectedPointIndex,
                    speedLimitKmh = speedLimitKmh,
                    onSelectPointIndex = {
                        isReplaying = false
                        selectedPointIndex = it
                    }
                )
            }

            // Driving Behavior Score Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, accents.cardBorder),
                shape = MaterialTheme.shapes.medium
            ) {
                val scoreColor = when {
                    displayScore >= 85 -> accents.emerald
                    displayScore >= 65 -> accents.amber
                    else -> accents.coral
                }
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = scoreColor
                            )
                            Text(
                                text = "Sürüş Puanı & Analizi",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            color = scoreColor.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "$displayScore / 100",
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = scoreColor,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnalysisBadge(
                            label = "Sert Fren",
                            value = "${analysis.harshBrakingCount}",
                            color = if (analysis.harshBrakingCount == 0) accents.emerald else accents.coral,
                            modifier = Modifier.weight(1f)
                        )
                        AnalysisBadge(
                            label = "Ani Gaz",
                            value = "${analysis.rapidAccelCount}",
                            color = if (analysis.rapidAccelCount == 0) accents.emerald else accents.amber,
                            modifier = Modifier.weight(1f)
                        )
                        AnalysisBadge(
                            label = "Limit Aşımı",
                            value = "${analysis.speedLimitExceedCount}",
                            color = if (analysis.speedLimitExceedCount == 0) accents.emerald else accents.coral,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnalysisBadge(
                            label = "Net Sürüş",
                            value = AutoDashboardScreen.formatDuration(displayMoving),
                            color = accents.cyan,
                            modifier = Modifier.weight(1f)
                        )
                        AnalysisBadge(
                            label = "Bekleme / Mola",
                            value = AutoDashboardScreen.formatDuration(displayIdle),
                            color = accents.amber,
                            modifier = Modifier.weight(1f)
                        )
                        AnalysisBadge(
                            label = "Tırmanış",
                            value = "${displayElevationGain.roundToInt()} m",
                            color = accents.emerald,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (trip != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DetailStatBox(
                        icon = Icons.Rounded.Speed,
                        title = stringResource(R.string.average_speed_label),
                        value = "${trip.avgSpeedKmh.roundToInt()} km/s",
                        color = accents.cyan,
                        modifier = Modifier.weight(1f)
                    )
                    DetailStatBox(
                        icon = Icons.Rounded.TrendingUp,
                        title = stringResource(R.string.max_speed_label),
                        value = "${trip.maxSpeedKmh.roundToInt()} km/s",
                        color = accents.coral,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DetailStatBox(
                        icon = Icons.Rounded.Route,
                        title = stringResource(R.string.distance_label),
                        value = AutoDashboardScreen.formatDistance(trip.distanceMeters),
                        color = accents.emerald,
                        modifier = Modifier.weight(1f)
                    )
                    DetailStatBox(
                        icon = Icons.Rounded.Timer,
                        title = stringResource(R.string.duration_label),
                        value = AutoDashboardScreen.formatDuration(trip.durationSeconds),
                        color = accents.amber,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DetailStatBox(
                        icon = Icons.Rounded.LocalGasStation,
                        title = "Yakıt / Enerji Maliyeti",
                        value = String.format(Locale.forLanguageTag("tr-TR"), "%.1f ₺", displayCost),
                        color = accents.amber,
                        modifier = Modifier.weight(1f)
                    )
                    val altText = if (analysis.minAltitudeMeters != null && analysis.maxAltitudeMeters != null) {
                        "${analysis.minAltitudeMeters.roundToInt()}–${analysis.maxAltitudeMeters.roundToInt()} m"
                    } else "--"
                    DetailStatBox(
                        icon = Icons.Rounded.Terrain,
                        title = "Rakım Aralığı",
                        value = altText,
                        color = accents.cyan,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Similar Routes Overlay Picker
                if (similarTrips.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, accents.cardBorder),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CompareArrows,
                                    contentDescription = null,
                                    tint = Color(0xFFA78BFA)
                                )
                                Text(
                                    text = "Aynı Güzergahta Önceki Sürüşler",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = compareTripId == null,
                                        onClick = { compareTripId = null },
                                        label = { Text("Karşılaştırmayı Kapat") }
                                    )
                                }
                                items(similarTrips, key = { it.id }) { sim ->
                                    FilterChip(
                                        selected = compareTripId == sim.id,
                                        onClick = { compareTripId = sim.id },
                                        label = {
                                            Text("${sim.title.removeSuffix(" Sürüşü")} (${AutoDashboardScreen.formatDuration(sim.durationSeconds)})")
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFFA78BFA).copy(alpha = 0.22f),
                                            selectedLabelColor = Color(0xFFA78BFA)
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = { GpxExporter.shareTripGpx(context, trip, points) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("GPX Dosyası Olarak Dışa Aktar ve Paylaş")
                }
            }
        }
    }
}

@Composable
private fun AnalysisBadge(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = color,
                maxLines = 1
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
private fun DetailStatBox(
    icon: ImageVector,
    title: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accents.cardBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(imageVector = icon, contentDescription = title, tint = color, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
