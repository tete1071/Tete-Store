package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.auto.AutoDashboardScreen
import com.example.data.local.MapTileStyle
import com.example.data.local.TrackPointEntity
import com.example.data.local.TripEntity
import com.example.data.local.VehicleProfile
import com.example.location.TripAnalyticsCalculator
import com.example.ui.components.RoutePathCanvas
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.platform.LocalContext
import com.example.location.GpxExporter

private enum class StatsRange(val label: String, val days: Int?) {
    TODAY("Bugün", 1),
    WEEK("Son 7 Gün", 7),
    MONTH("Son 30 Gün", 30),
    ALL("Tümü", null)
}

@Composable
fun TripSummaryDashboard(
    trips: List<TripEntity>,
    vehicleProfile: VehicleProfile,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    var selectedRange by rememberSaveable { mutableStateOf(StatsRange.WEEK) }

    val filteredTrips = remember(trips, selectedRange) {
        val days = selectedRange.days
        if (days == null) {
            trips
        } else {
            val cutoff = System.currentTimeMillis() - days * 86_400_000L
            trips.filter { it.startTimeMillis >= cutoff }
        }
    }

    val context = LocalContext.current
    val totalDistance = filteredTrips.sumOf { it.distanceMeters }
    val totalDuration = filteredTrips.sumOf { it.durationSeconds }
    val avgScore = if (filteredTrips.isNotEmpty()) {
        filteredTrips.map { it.drivingScore }.average().roundToInt()
    } else 100
    val avgSpeedOverall = if (filteredTrips.isNotEmpty()) {
        filteredTrips.map { it.avgSpeedKmh.toDouble() }.average().toFloat()
    } else 0f
    val longestDist = filteredTrips.maxOfOrNull { it.distanceMeters } ?: 0.0
    val maxSpeed = filteredTrips.maxOfOrNull { it.maxSpeedKmh } ?: 0f
    val totalFuelCost = filteredTrips.sumOf {
        if (it.estimatedFuelCost > 0.0) it.estimatedFuelCost else vehicleProfile.estimateCost(it.distanceMeters)
    }

    // Last 7 days daily distances for bar chart
    val dailyBars = remember(trips) {
        val dayFmt = SimpleDateFormat("EEE", Locale.forLanguageTag("tr-TR"))
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)

        (6 downTo 0).map { daysAgo ->
            val dayStart = cal.timeInMillis - daysAgo * 86_400_000L
            val dayEnd = dayStart + 86_400_000L
            val km = trips
                .filter { it.startTimeMillis in dayStart until dayEnd }
                .sumOf { it.distanceMeters } / 1000.0
            dayFmt.format(Date(dayStart)).take(3) to km.toFloat()
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(StatsRange.entries) { range ->
                FilterChip(
                    selected = selectedRange == range,
                    onClick = { selectedRange = range },
                    label = { Text(range.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accents.cyan.copy(alpha = 0.22f),
                        selectedLabelColor = accents.cyan
                    )
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SummaryStatCard(
                icon = Icons.Rounded.Route,
                label = "Toplam Mesafe",
                value = AutoDashboardScreen.formatDistance(totalDistance),
                subValue = "${filteredTrips.size} yolculuk",
                accent = accents.emerald,
                modifier = Modifier.weight(1f)
            )
            SummaryStatCard(
                icon = Icons.Rounded.Timer,
                label = "Direksiyon Süresi",
                value = AutoDashboardScreen.formatDuration(totalDuration),
                subValue = "En uzun: ${AutoDashboardScreen.formatDistance(longestDist)}",
                accent = accents.cyan,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SummaryStatCard(
                icon = Icons.Rounded.EmojiEvents,
                label = "Ort. Sürüş Puanı",
                value = "$avgScore / 100",
                subValue = "Rekor: ${maxSpeed.roundToInt()} km/s",
                accent = if (avgScore >= 85) accents.emerald else accents.amber,
                modifier = Modifier.weight(1f)
            )
            SummaryStatCard(
                icon = Icons.Rounded.LocalGasStation,
                label = "Tahmini Maliyet",
                value = String.format(Locale.forLanguageTag("tr-TR"), "%.0f ₺", totalFuelCost),
                subValue = "${vehicleProfile.fuelType.label} • ${vehicleProfile.consumptionPer100Km} ${vehicleProfile.fuelType.unitLabel}/100km",
                accent = accents.amber,
                modifier = Modifier.weight(1f)
            )
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, accents.cardBorder),
            shape = MaterialTheme.shapes.medium
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Son 7 Günlük Mesafe (km)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                val maxKm = max(1f, dailyBars.maxOfOrNull { it.second } ?: 1f)
                val emptyBarColor = MaterialTheme.colorScheme.surfaceVariant
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                ) {
                    val slotW = size.width / dailyBars.size
                    val barW = slotW * 0.52f
                    dailyBars.forEachIndexed { index, (_, km) ->
                        val ratio = (km / maxKm).coerceIn(0f, 1f)
                        val barH = max(6.dp.toPx(), ratio * (size.height - 12.dp.toPx()))
                        val left = index * slotW + (slotW - barW) / 2f
                        val top = size.height - barH
                        drawRoundRect(
                            color = if (km > 0f) accents.cyan else emptyBarColor,
                            topLeft = Offset(left, top),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    dailyBars.forEach { (dayLabel, km) ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = dayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (km >= 10f) "${km.roundToInt()}" else String.format(Locale.US, "%.1f", km),
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (km > 0f) accents.cyan else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        }
                    }
                }
            }
        }

        if (filteredTrips.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, accents.cardBorder),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Hız & Süre Özeti (${selectedRange.label})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedButton(
                            onClick = {
                                GpxExporter.shareTripsReport(context, filteredTrips, selectedRange.label)
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileDownload,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("CSV Rapor")
                        }
                    }
                    val scaleMax = max(60f, maxSpeed)
                    val barTrackColor = MaterialTheme.colorScheme.surfaceVariant
                    SpeedComparisonBarRow(
                        label = "Ortalama Hız",
                        valueText = "${avgSpeedOverall.roundToInt()} km/s",
                        ratio = (avgSpeedOverall / scaleMax).coerceIn(0f, 1f),
                        color = accents.cyan,
                        trackColor = barTrackColor
                    )
                    SpeedComparisonBarRow(
                        label = "Maksimum Hız",
                        valueText = "${maxSpeed.roundToInt()} km/s",
                        ratio = (maxSpeed / scaleMax).coerceIn(0f, 1f),
                        color = accents.coral,
                        trackColor = barTrackColor
                    )
                    val avgDurationSec = (totalDuration / filteredTrips.size.coerceAtLeast(1))
                    Text(
                        text = "Yolculuk başına ort. süre: ${AutoDashboardScreen.formatDuration(avgDurationSec)} • Toplam: ${AutoDashboardScreen.formatDistance(totalDistance)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeedComparisonBarRow(
    label: String,
    valueText: String,
    ratio: Float,
    color: Color,
    trackColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valueText, fontFamily = MonoFontFamily, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = color)
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
        ) {
            drawRoundRect(
                color = trackColor,
                size = size,
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            val fillW = (size.width * ratio).coerceAtLeast(if (ratio > 0f) 6.dp.toPx() else 0f)
            if (fillW > 0f) {
                drawRoundRect(
                    color = color,
                    size = Size(fillW, size.height),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }
    }
}

@Composable
fun TripComparisonSection(
    trips: List<TripEntity>,
    primaryTrip: TripEntity?,
    secondaryTrip: TripEntity?,
    primaryPoints: List<TrackPointEntity>,
    secondaryPoints: List<TrackPointEntity>,
    mapStyle: MapTileStyle,
    onSelectPrimary: (Long) -> Unit,
    onSelectSecondary: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current

    if (trips.size < 2) {
        Card(
            modifier = modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, accents.cardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.CompareArrows,
                    contentDescription = null,
                    tint = accents.cyan,
                    modifier = Modifier.size(36.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Rota karşılaştırmak için en az 2 kaydedilmiş yolculuk gereklidir.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    val similarList = remember(primaryTrip, trips) {
        if (primaryTrip != null) TripAnalyticsCalculator.findSimilarTrips(primaryTrip, trips) else emptyList()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "1. Yolculuğu Seçin",
            style = MaterialTheme.typography.labelLarge,
            color = accents.cyan
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(trips, key = { "p_${it.id}" }) { trip ->
                FilterChip(
                    selected = primaryTrip?.id == trip.id,
                    onClick = { onSelectPrimary(trip.id) },
                    label = {
                        Text(
                            text = trip.shortRouteTitle(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = accents.cyan.copy(alpha = 0.22f),
                        selectedLabelColor = accents.cyan
                    )
                )
            }
        }

        Text(
            text = if (similarList.isNotEmpty()) {
                "2. Yolculuğu Seçin (${similarList.size} benzer güzergah bulundu)"
            } else {
                "2. Yolculuğu Seçin"
            },
            style = MaterialTheme.typography.labelLarge,
            color = Color(0xFFA78BFA)
        )
        val candidates = trips.filter { it.id != primaryTrip?.id }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(candidates, key = { "s_${it.id}" }) { trip ->
                val isSimilar = similarList.any { it.id == trip.id }
                FilterChip(
                    selected = secondaryTrip?.id == trip.id,
                    onClick = { onSelectSecondary(trip.id) },
                    label = {
                        Text(
                            text = (if (isSimilar) "★ " else "") + trip.shortRouteTitle(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFFA78BFA).copy(alpha = 0.24f),
                        selectedLabelColor = Color(0xFFA78BFA)
                    )
                )
            }
        }

        if (primaryTrip != null && secondaryTrip != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, accents.cardBorder),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("● ${primaryTrip.shortRouteTitle()}", style = MaterialTheme.typography.labelSmall, color = accents.cyan)
                        Text("-- ${secondaryTrip.shortRouteTitle()}", style = MaterialTheme.typography.labelSmall, color = Color(0xFFA78BFA))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    RoutePathCanvas(
                        points = primaryPoints,
                        comparisonPoints = secondaryPoints,
                        tileStyle = mapStyle,
                        interactive = true,
                        showHighlights = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.7f))
                    )
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, accents.cardBorder),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ComparisonMetricRow(
                        label = "Süre",
                        firstVal = AutoDashboardScreen.formatDuration(primaryTrip.durationSeconds),
                        secondVal = AutoDashboardScreen.formatDuration(secondaryTrip.durationSeconds),
                        diffText = formatDurationDiff(primaryTrip.durationSeconds - secondaryTrip.durationSeconds),
                        favorable = primaryTrip.durationSeconds <= secondaryTrip.durationSeconds
                    )
                    ComparisonMetricRow(
                        label = "Mesafe",
                        firstVal = AutoDashboardScreen.formatDistance(primaryTrip.distanceMeters),
                        secondVal = AutoDashboardScreen.formatDistance(secondaryTrip.distanceMeters),
                        diffText = formatDistanceDiff(primaryTrip.distanceMeters - secondaryTrip.distanceMeters),
                        favorable = primaryTrip.distanceMeters <= secondaryTrip.distanceMeters
                    )
                    ComparisonMetricRow(
                        label = "Ort. Hız",
                        firstVal = "${primaryTrip.avgSpeedKmh.roundToInt()} km/s",
                        secondVal = "${secondaryTrip.avgSpeedKmh.roundToInt()} km/s",
                        diffText = "${if (primaryTrip.avgSpeedKmh >= secondaryTrip.avgSpeedKmh) "+" else ""}${(primaryTrip.avgSpeedKmh - secondaryTrip.avgSpeedKmh).roundToInt()} km/s",
                        favorable = primaryTrip.avgSpeedKmh >= secondaryTrip.avgSpeedKmh
                    )
                    ComparisonMetricRow(
                        label = "Sürüş Puanı",
                        firstVal = "${primaryTrip.drivingScore}",
                        secondVal = "${secondaryTrip.drivingScore}",
                        diffText = "${if (primaryTrip.drivingScore >= secondaryTrip.drivingScore) "+" else ""}${primaryTrip.drivingScore - secondaryTrip.drivingScore} puan",
                        favorable = primaryTrip.drivingScore >= secondaryTrip.drivingScore
                    )
                    ComparisonMetricRow(
                        label = "Bekleme Süresi",
                        firstVal = AutoDashboardScreen.formatDuration(primaryTrip.idleSeconds),
                        secondVal = AutoDashboardScreen.formatDuration(secondaryTrip.idleSeconds),
                        diffText = formatDurationDiff(primaryTrip.idleSeconds - secondaryTrip.idleSeconds),
                        favorable = primaryTrip.idleSeconds <= secondaryTrip.idleSeconds
                    )
                }
            }
        }
    }
}

@Composable
private fun ComparisonMetricRow(
    label: String,
    firstVal: String,
    secondVal: String,
    diffText: String,
    favorable: Boolean
) {
    val accents = LocalCockpitAccents.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1.1f)
        )
        Text(
            text = firstVal,
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.labelLarge,
            color = accents.cyan,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = secondVal,
            fontFamily = MonoFontFamily,
            style = MaterialTheme.typography.labelLarge,
            color = Color(0xFFA78BFA),
            modifier = Modifier.weight(1f)
        )
        Surface(
            color = (if (favorable) accents.emerald else accents.coral).copy(alpha = 0.16f),
            shape = RoundedCornerShape(50)
        ) {
            Text(
                text = diffText,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = if (favorable) accents.emerald else accents.coral,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
private fun SummaryStatCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    subValue: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accents.cardBorder),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(imageVector = icon, contentDescription = label, tint = accent, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                text = subValue,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

fun TripEntity.shortRouteTitle(): String {
    if (!startAddress.isNullOrBlank() && !endAddress.isNullOrBlank()) {
        val s = startAddress.substringBefore(",")
        val e = endAddress.substringBefore(",")
        return "$s → $e"
    }
    return title.removeSuffix(" Sürüşü")
}

private fun formatDurationDiff(diffSec: Long): String {
    val sign = if (diffSec > 0) "+" else if (diffSec < 0) "-" else ""
    return "$sign${AutoDashboardScreen.formatDuration(abs(diffSec))}"
}

private fun formatDistanceDiff(diffMeters: Double): String {
    val sign = if (diffMeters > 0) "+" else if (diffMeters < 0) "-" else ""
    return "$sign${AutoDashboardScreen.formatDistance(abs(diffMeters))}"
}
