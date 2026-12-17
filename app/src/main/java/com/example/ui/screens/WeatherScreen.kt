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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.weather.WeatherInfo
import com.example.data.weather.WeatherUiState
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily

@Composable
fun WeatherScreen(
    weatherState: WeatherUiState,
    citySearchError: String?,
    isFullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {},
    onSearchCity: (String) -> Unit,
    onClearSearchError: () -> Unit,
    onRefreshGpsWeather: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    var query by rememberSaveable { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current
    val quickCities = listOf("İstanbul", "Ankara", "İzmir", "Antalya", "Bursa")

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = if (isFullscreen) 1200.dp else 680.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.weather_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Row {
                    IconButton(
                        onClick = onRefreshGpsWeather,
                        modifier = Modifier.testTag("weather_gps_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = stringResource(R.string.weather_use_gps),
                            tint = accents.cyan
                        )
                    }
                    IconButton(
                        onClick = onRefreshGpsWeather,
                        modifier = Modifier.testTag("weather_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.weather_refresh)
                        )
                    }
                    IconButton(
                        onClick = onToggleFullscreen,
                        modifier = Modifier.testTag("weather_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                            contentDescription = stringResource(R.string.tv_fullscreen),
                            tint = accents.cyan
                        )
                    }
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    if (citySearchError != null) onClearSearchError()
                },
                placeholder = { Text(stringResource(R.string.weather_search_hint)) },
                singleLine = true,
                trailingIcon = {
                    IconButton(
                        onClick = {
                            keyboard?.hide()
                            onSearchCity(query)
                        },
                        modifier = Modifier.testTag("weather_search_submit")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.weather_search_hint)
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    keyboard?.hide()
                    onSearchCity(query)
                }),
                isError = citySearchError != null,
                supportingText = citySearchError?.let { err -> { Text(err) } },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("weather_search_input")
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(quickCities) { city ->
                    FilterChip(
                        selected = (weatherState as? WeatherUiState.Success)?.info?.locationName
                            ?.contains(city, ignoreCase = true) == true,
                        onClick = {
                            query = city
                            onSearchCity(city)
                        },
                        label = { Text(city) },
                        modifier = Modifier.testTag("weather_chip_$city")
                    )
                }
            }

            when (weatherState) {
                WeatherUiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = accents.cyan)
                    }
                }
                is WeatherUiState.Error -> {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = accents.coral.copy(alpha = 0.14f)
                        ),
                        border = BorderStroke(1.dp, accents.coral.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = weatherState.message,
                            modifier = Modifier.padding(16.dp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    weatherState.cached?.let { WeatherContent(it) }
                }
                is WeatherUiState.Success -> {
                    WeatherContent(weatherState.info)
                }
            }
        }
    }
}

@Composable
private fun WeatherContent(info: WeatherInfo) {
    val accents = LocalCockpitAccents.current
    val weatherIcon = wmoIcon(info.weatherCode)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accents.cardBorder),
        shape = MaterialTheme.shapes.large
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            accents.cyan.copy(alpha = 0.14f),
                            MaterialTheme.colorScheme.surface,
                            accents.amber.copy(alpha = 0.08f)
                        )
                    )
                )
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = info.locationName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = info.conditionText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = accents.cyan
                        )
                    }
                    Icon(
                        imageVector = weatherIcon,
                        contentDescription = info.conditionText,
                        tint = accents.amber,
                        modifier = Modifier.size(52.dp)
                    )
                }

                Text(
                    text = "${info.temperatureC}°C",
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 56.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    WeatherMetricMini(
                        icon = Icons.Rounded.WbSunny,
                        label = stringResource(R.string.weather_feels_like),
                        value = "${info.feelsLikeC}°C",
                        modifier = Modifier.weight(1f)
                    )
                    WeatherMetricMini(
                        icon = Icons.Rounded.Air,
                        label = stringResource(R.string.weather_wind),
                        value = "${info.windSpeedKmh} km/s",
                        modifier = Modifier.weight(1f)
                    )
                    WeatherMetricMini(
                        icon = Icons.Rounded.WaterDrop,
                        label = stringResource(R.string.weather_humidity),
                        value = "%${info.humidityPercent}",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = accents.emerald.copy(alpha = 0.12f)),
        border = BorderStroke(1.dp, accents.emerald.copy(alpha = 0.4f)),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = stringResource(R.string.weather_driving_tip),
                tint = accents.emerald,
                modifier = Modifier.size(24.dp)
            )
            Column {
                Text(
                    text = stringResource(R.string.weather_driving_tip),
                    style = MaterialTheme.typography.labelLarge,
                    color = accents.emerald
                )
                Text(
                    text = info.drivingAdvice,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }

    if (info.hourly.isNotEmpty()) {
        Text(
            text = stringResource(R.string.weather_hourly),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(info.hourly) { hour ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, accents.cardBorder),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = hour.timeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = wmoIcon(hour.weatherCode),
                            contentDescription = hour.conditionText,
                            tint = accents.amber,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "${hour.tempC}°C",
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "%${hour.precipChance}",
                            style = MaterialTheme.typography.labelMedium,
                            color = accents.cyan
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherMetricMini(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = value,
            fontFamily = MonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun wmoIcon(code: Int): ImageVector = when (code) {
    0, 1 -> Icons.Rounded.WbSunny
    2, 3, 45, 48 -> Icons.Rounded.Cloud
    71, 73, 75, 77, 85, 86 -> Icons.Rounded.AcUnit
    95, 96, 99 -> Icons.Rounded.Thunderstorm
    else -> Icons.Rounded.Grain
}
