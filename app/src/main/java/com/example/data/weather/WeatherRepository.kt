package com.example.data.weather

import android.content.Context
import android.location.Geocoder
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

class WeatherRepository(private val context: Context) {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val forecastApi: OpenMeteoForecastApi = Retrofit.Builder()
        .baseUrl("https://api.open-meteo.com/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(OpenMeteoForecastApi::class.java)

    private val geocodingApi: OpenMeteoGeocodingApi = Retrofit.Builder()
        .baseUrl("https://geocoding-api.open-meteo.com/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(OpenMeteoGeocodingApi::class.java)

    private val locationCachePrefs =
        context.getSharedPreferences(PREFS_WEATHER_LOC, Context.MODE_PRIVATE)

    private val _weatherState = MutableStateFlow<WeatherUiState>(WeatherUiState.Loading)
    val weatherState: StateFlow<WeatherUiState> = _weatherState.asStateFlow()

    @Volatile
    private var lastCoords: Pair<Double, Double>? = loadSavedCoords()
    @Volatile
    private var lastLocationLabel: String? = locationCachePrefs.getString(KEY_LABEL, null)

    fun hasSavedRealLocation(): Boolean = lastCoords != null

    suspend fun refreshForLocation(
        latitude: Double? = null,
        longitude: Double? = null,
        explicitCityName: String? = null
    ) {
        val providedRealCoords = latitude != null && longitude != null
        val targetCoords = if (providedRealCoords) {
            latitude!! to longitude!!
        } else {
            lastCoords
        }

        if (targetCoords == null) {
            _weatherState.value = WeatherUiState.Error(
                message = "Mevcut konum bekleniyor. Konum izni verin veya şehir arayın.",
                cached = (_weatherState.value as? WeatherUiState.Success)?.info
            )
            return
        }

        val (lat, lon) = targetCoords
        val previous = (_weatherState.value as? WeatherUiState.Success)?.info
        if (previous == null) {
            _weatherState.value = WeatherUiState.Loading
        }

        try {
            val response = withContext(Dispatchers.IO) {
                forecastApi.getForecast(latitude = lat, longitude = lon)
            }
            val resolvedName = explicitCityName
                ?: resolveCityName(lat, lon)
                ?: lastLocationLabel
                ?: "Mevcut Konum"

            lastCoords = lat to lon
            lastLocationLabel = resolvedName
            saveCoords(lat, lon, resolvedName)

            val current = response.current
                ?: throw IllegalStateException("Hava durumu verisi alınamadı")

            val hourlyList = buildHourlyForecast(response.hourly)
            val code = current.weatherCode
            val info = WeatherInfo(
                locationName = resolvedName,
                temperatureC = current.temperature2m.roundToInt(),
                feelsLikeC = current.apparentTemperature.roundToInt(),
                humidityPercent = current.relativeHumidity2m,
                windSpeedKmh = current.windSpeed10m.roundToInt(),
                weatherCode = code,
                conditionText = mapWmoToTurkish(code),
                drivingAdvice = mapWmoToDrivingAdvice(code, current.windSpeed10m),
                isDay = current.isDay == 1,
                updatedAtMillis = System.currentTimeMillis(),
                hourly = hourlyList,
                isFromRealLocation = true
            )
            _weatherState.value = WeatherUiState.Success(info)
        } catch (e: Exception) {
            _weatherState.value = WeatherUiState.Error(
                message = "Hava durumu güncellenemedi: ${e.localizedMessage ?: "Bağlantı hatası"}",
                cached = previous
            )
        }
    }

    private fun loadSavedCoords(): Pair<Double, Double>? {
        if (!locationCachePrefs.contains(KEY_LAT) || !locationCachePrefs.contains(KEY_LON)) {
            return null
        }
        val lat = Double.fromBits(locationCachePrefs.getLong(KEY_LAT, 0L))
        val lon = Double.fromBits(locationCachePrefs.getLong(KEY_LON, 0L))
        if (lat == 0.0 && lon == 0.0) return null
        return lat to lon
    }

    private fun saveCoords(lat: Double, lon: Double, label: String) {
        locationCachePrefs.edit()
            .putLong(KEY_LAT, lat.toRawBits())
            .putLong(KEY_LON, lon.toRawBits())
            .putString(KEY_LABEL, label)
            .apply()
    }

    suspend fun searchAndSelectCity(query: String): Boolean {
        val clean = query.trim()
        if (clean.isEmpty()) return false
        return try {
            val geo = withContext(Dispatchers.IO) {
                geocodingApi.searchCity(clean)
            }
            val hit = geo.results?.firstOrNull() ?: return false
            val label = listOfNotNull(hit.name.takeIf { it.isNotBlank() }, hit.admin1).distinct().joinToString(", ")
            refreshForLocation(hit.latitude, hit.longitude, label.ifBlank { hit.name })
            true
        } catch (_: Exception) {
            false
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun resolveCityName(lat: Double, lon: Double): String? = withContext(Dispatchers.IO) {
        runCatching {
            val geocoder = Geocoder(context, Locale.forLanguageTag("tr-TR"))
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            val addr = addresses?.firstOrNull()
            addr?.subAdminArea ?: addr?.locality ?: addr?.adminArea
        }.getOrNull()
    }

    private fun buildHourlyForecast(hourly: HourlyWeatherDto?): List<HourlyForecastItem> {
        if (hourly == null) return emptyList()
        val count = minOf(hourly.time.size, hourly.temperature2m.size, hourly.weatherCode.size)
        val items = mutableListOf<HourlyForecastItem>()
        for (i in 0 until minOf(count, 16)) {
            val rawTime = hourly.time[i]
            val hourText = rawTime.substringAfter('T', rawTime).take(5)
            val code = hourly.weatherCode[i]
            val precip = hourly.precipitationProbability.getOrNull(i) ?: 0
            items.add(
                HourlyForecastItem(
                    timeLabel = hourText,
                    tempC = hourly.temperature2m[i].roundToInt(),
                    weatherCode = code,
                    conditionText = mapWmoToTurkish(code),
                    precipChance = precip
                )
            )
        }
        return items
    }

    companion object {
        private const val PREFS_WEATHER_LOC = "yoldostu_weather_loc"
        private const val KEY_LAT = "last_lat_bits"
        private const val KEY_LON = "last_lon_bits"
        private const val KEY_LABEL = "last_label"

        fun mapWmoToTurkish(code: Int): String = when (code) {
            0 -> "Açık"
            1 -> "Çoğunlukla Açık"
            2 -> "Parçalı Bulutlu"
            3 -> "Çok Bulutlu"
            45, 48 -> "Sisli"
            51, 53, 55 -> "Çiseleyen Yağmur"
            56, 57 -> "Dondurucu Çisenti"
            61, 63, 65 -> "Yağmurlu"
            66, 67 -> "Dondurucu Yağmur"
            71, 73, 75, 77 -> "Kar Yağışlı"
            80, 81, 82 -> "Sağanak Yağış"
            85, 86 -> "Kar Sağanağı"
            95, 96, 99 -> "Fırtına / Gök Gürültülü"
            else -> "Değişken"
        }

        fun mapWmoToDrivingAdvice(code: Int, windSpeedKmh: Double): String = when {
            code in listOf(45, 48) -> "Sisli görüş: Kısa farları açın ve hızı düşürün."
            code in listOf(66, 67, 71, 73, 75, 77, 85, 86) -> "Kaygan / buzlu zemin riski: Ani frenden kaçının."
            code in listOf(61, 63, 65, 80, 81, 82, 95, 96, 99) -> "Islak zemin: Takip mesafesini artırın."
            windSpeedKmh >= 45.0 -> "Kuvvetli yan rüzgar (${windSpeedKmh.roundToInt()} km/s): Direksiyon hakimiyetine dikkat."
            else -> "Görüş ve yol koşulları sürüş için elverişli."
        }
    }
}
