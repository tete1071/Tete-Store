package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auto.AutoDashboardScreen
import com.example.data.weather.WeatherUiState
import com.example.location.TelemetryState
import com.example.ui.components.RoutePathCanvas
import com.example.ui.components.SpeedometerGauge
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily
import kotlin.math.roundToInt

@Composable
fun DriveDashboardScreen(
    telemetry: TelemetryState,
    weatherState: WeatherUiState,
    hasLocationPermission: Boolean,
    onRequestLocationPermission: () -> Unit,
    onToggleTrip: () -> Unit,
    onOpenWeather: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val scrollState = rememberScrollState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        MaterialTheme.colorScheme.background
                    )
                )
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Status Row: Brand + Android Auto Status + Mini Weather Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsCar,
                            contentDescription = null,
                            tint = if (telemetry.isAutoConnected) accents.emerald else accents.cyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (telemetry.isAutoConnected) {
                                stringResource(R.string.auto_connected)
                            } else {
                                stringResource(R.string.auto_standby)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (telemetry.isAutoConnected) accents.emerald else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Weather quick pill
                Surface(
                    onClick = onOpenWeather,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, accents.cardBorder),
                    modifier = Modifier.testTag("weather_pill_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WbSunny,
                            contentDescription = stringResource(R.string.weather_title),
                            tint = accents.amber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        val weatherLabel = when (weatherState) {
                            WeatherUiState.Loading -> "..."
                            is WeatherUiState.Error -> weatherState.cached?.let { "${it.temperatureC}°C" } ?: "--°C"
                            is WeatherUiState.Success -> "${weatherState.info.temperatureC}°C • ${weatherState.info.locationName}"
                        }
                        Text(
                            text = weatherLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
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

            // Hero Speedometer Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, accents.cardBorder),
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    SpeedometerGauge(
                        speedKmh = telemetry.currentSpeedKmh,
                        isTracking = telemetry.isTracking,
                        isAutoSpeed = telemetry.carHardwareSpeedKmh != null,
                        modifier = Modifier.widthIn(max = 320.dp)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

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
                            .fillMaxWidth()
                            .height(54.dp)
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
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 3 Telemetry Metric Cards: Avg Speed, Max Speed, Distance & Duration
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

            // Live Route Canvas Card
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
                        Text(
                            text = "Canlı Rota İzi",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${telemetry.pointCount} ${stringResource(R.string.points_label)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = accents.cyan
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    RoutePathCanvas(
                        points = telemetry.livePoints,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .background(
                                color = MaterialTheme.colorScheme.background.copy(alpha = 0.7f),
                                shape = MaterialTheme.shapes.small
                            )
                    )
                }
            }
        }
    }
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
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.labelMedium,
                color = accentColor,
                maxLines = 1
            )
        }
    }
}
