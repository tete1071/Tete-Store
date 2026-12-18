package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auto.AutoDashboardScreen
import com.example.data.local.MapTileStyle
import com.example.data.local.TrackPointEntity
import com.example.data.local.TripEntity
import com.example.data.local.UserPreferences
import com.example.location.TripAnalyticsCalculator
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.flow.Flow
import java.util.Locale
import kotlin.math.roundToInt

private enum class TripsTab(val label: String) {
    LIST("Rotalar"),
    SUMMARY("Özet & İstatistik"),
    COMPARE("Karşılaştır")
}

@Composable
fun TripsScreen(
    trips: List<TripEntity>,
    userPreferences: UserPreferences,
    observeTripPoints: (Long) -> Flow<List<TrackPointEntity>>,
    onOpenTrip: (Long) -> Unit,
    onDeleteTrip: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    var activeTab by rememberSaveable { mutableStateOf(TripsTab.LIST) }

    var primaryCompareId by rememberSaveable { mutableLongStateOf(0L) }
    var secondaryCompareId by rememberSaveable { mutableLongStateOf(0L) }

    LaunchedEffect(trips) {
        if (trips.isNotEmpty() && trips.none { it.id == primaryCompareId }) {
            primaryCompareId = trips.first().id
        }
        val primary = trips.firstOrNull { it.id == primaryCompareId }
        if (trips.size >= 2 && (secondaryCompareId == 0L || secondaryCompareId == primaryCompareId || trips.none { it.id == secondaryCompareId })) {
            val similar = primary?.let { TripAnalyticsCalculator.findSimilarTrips(it, trips) }.orEmpty()
            secondaryCompareId = similar.firstOrNull()?.id
                ?: trips.firstOrNull { it.id != primaryCompareId }?.id
                ?: 0L
        }
    }

    val totalDistance = trips.sumOf { it.distanceMeters }
    val allTimeMaxSpeed = trips.maxOfOrNull { it.maxSpeedKmh } ?: 0f

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = stringResource(R.string.trip_history_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TripsTab.entries) { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = { Text(tab.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accents.cyan.copy(alpha = 0.22f),
                            selectedLabelColor = accents.cyan
                        ),
                        modifier = Modifier.testTag("trips_tab_${tab.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (activeTab) {
                TripsTab.SUMMARY -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 24.dp)
                    ) {
                        TripSummaryDashboard(
                            trips = trips,
                            vehicleProfile = userPreferences.vehicleProfile
                        )
                    }
                }

                TripsTab.COMPARE -> {
                    val primaryTrip = trips.firstOrNull { it.id == primaryCompareId }
                    val secondaryTrip = trips.firstOrNull { it.id == secondaryCompareId }
                    var primaryPoints by remember(primaryCompareId) { mutableStateOf<List<TrackPointEntity>>(emptyList()) }
                    var secondaryPoints by remember(secondaryCompareId) { mutableStateOf<List<TrackPointEntity>>(emptyList()) }

                    LaunchedEffect(primaryCompareId) {
                        if (primaryCompareId > 0L) {
                            observeTripPoints(primaryCompareId).collect { primaryPoints = it }
                        } else {
                            primaryPoints = emptyList()
                        }
                    }
                    LaunchedEffect(secondaryCompareId) {
                        if (secondaryCompareId > 0L) {
                            observeTripPoints(secondaryCompareId).collect { secondaryPoints = it }
                        } else {
                            secondaryPoints = emptyList()
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 24.dp)
                    ) {
                        TripComparisonSection(
                            trips = trips,
                            primaryTrip = primaryTrip,
                            secondaryTrip = secondaryTrip,
                            primaryPoints = primaryPoints,
                            secondaryPoints = secondaryPoints,
                            mapStyle = userPreferences.mapTileStyle,
                            onSelectPrimary = { primaryCompareId = it },
                            onSelectSecondary = { secondaryCompareId = it }
                        )
                    }
                }

                TripsTab.LIST -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Card(
                            modifier = Modifier.weight(1f),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, accents.cardBorder)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Toplam Mesafe",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = AutoDashboardScreen.formatDistance(totalDistance),
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = accents.emerald
                                )
                            }
                        }
                        Card(
                            modifier = Modifier.weight(1f),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, accents.cardBorder)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Rekor Hız",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${allTimeMaxSpeed.roundToInt()} km/s",
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = accents.coral
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (trips.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Route,
                                    contentDescription = null,
                                    tint = accents.cyan.copy(alpha = 0.7f),
                                    modifier = Modifier.size(56.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = stringResource(R.string.trip_history_empty),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(trips, key = { it.id }) { trip ->
                                val cost = if (trip.estimatedFuelCost > 0.0) {
                                    trip.estimatedFuelCost
                                } else {
                                    userPreferences.vehicleProfile.estimateCost(trip.distanceMeters)
                                }
                                val scoreColor = when {
                                    trip.drivingScore >= 85 -> accents.emerald
                                    trip.drivingScore >= 65 -> accents.amber
                                    else -> accents.coral
                                }

                                Card(
                                    onClick = { onOpenTrip(trip.id) },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, accents.cardBorder),
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("trip_item_card_${trip.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = trip.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                Surface(
                                                    color = scoreColor.copy(alpha = 0.16f),
                                                    shape = RoundedCornerShape(50)
                                                ) {
                                                    Text(
                                                        text = "${trip.drivingScore}p",
                                                        fontFamily = MonoFontFamily,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = scoreColor,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }

                                            if (!trip.startAddress.isNullOrBlank() || !trip.endAddress.isNullOrBlank()) {
                                                Spacer(modifier = Modifier.height(4.dp))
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

                                            Spacer(modifier = Modifier.height(6.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Text(
                                                    text = "Ort ${trip.avgSpeedKmh.roundToInt()} km/s",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = accents.cyan
                                                )
                                                Text(
                                                    text = "Maks ${trip.maxSpeedKmh.roundToInt()} km/s",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = accents.coral
                                                )
                                                Text(
                                                    text = AutoDashboardScreen.formatDistance(trip.distanceMeters),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = accents.emerald
                                                )
                                                if (cost > 0.2) {
                                                    Text(
                                                        text = String.format(Locale.forLanguageTag("tr-TR"), "~%.0f₺", cost),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = accents.amber
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "Süre: ${AutoDashboardScreen.formatDuration(trip.durationSeconds)} • ${trip.pointCount} konum noktası",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        IconButton(
                                            onClick = { onDeleteTrip(trip.id) },
                                            modifier = Modifier.testTag("delete_trip_button_${trip.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = stringResource(R.string.delete_trip),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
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
