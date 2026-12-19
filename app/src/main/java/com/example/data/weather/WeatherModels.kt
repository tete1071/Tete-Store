package com.example.data.weather

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class OpenMeteoResponse(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val current: CurrentWeatherDto? = null,
    val hourly: HourlyWeatherDto? = null
)

@JsonClass(generateAdapter = true)
data class CurrentWeatherDto(
    val time: String = "",
    @Json(name = "temperature_2m") val temperature2m: Double = 0.0,
    @Json(name = "relative_humidity_2m") val relativeHumidity2m: Int = 0,
    @Json(name = "apparent_temperature") val apparentTemperature: Double = 0.0,
    @Json(name = "weather_code") val weatherCode: Int = 0,
    @Json(name = "wind_speed_10m") val windSpeed10m: Double = 0.0,
    @Json(name = "is_day") val isDay: Int = 1
)

@JsonClass(generateAdapter = true)
data class HourlyWeatherDto(
    val time: List<String> = emptyList(),
    @Json(name = "temperature_2m") val temperature2m: List<Double> = emptyList(),
    @Json(name = "weather_code") val weatherCode: List<Int> = emptyList(),
    @Json(name = "precipitation_probability") val precipitationProbability: List<Int> = emptyList()
)

@JsonClass(generateAdapter = true)
data class GeocodingResponse(
    val results: List<GeocodingResultDto>? = null
)

@JsonClass(generateAdapter = true)
data class GeocodingResultDto(
    val name: String = "",
    val country: String? = null,
    val admin1: String? = null,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0
)

data class HourlyForecastItem(
    val timeLabel: String,
    val tempC: Int,
    val weatherCode: Int,
    val conditionText: String,
    val precipChance: Int
)

data class WeatherInfo(
    val locationName: String,
    val temperatureC: Int,
    val feelsLikeC: Int,
    val humidityPercent: Int,
    val windSpeedKmh: Int,
    val weatherCode: Int,
    val conditionText: String,
    val drivingAdvice: String,
    val isDay: Boolean,
    val updatedAtMillis: Long,
    val hourly: List<HourlyForecastItem>,
    val isFromRealLocation: Boolean = true
)

sealed interface WeatherUiState {
    data object Loading : WeatherUiState
    data class Success(val info: WeatherInfo) : WeatherUiState
    data class Error(val message: String, val cached: WeatherInfo? = null) : WeatherUiState
}
