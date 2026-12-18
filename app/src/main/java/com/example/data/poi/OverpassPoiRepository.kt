package com.example.data.poi

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

enum class PoiCategory(val label: String, val fallbackTitle: String) {
    FUEL("Akaryakıt", "Akaryakıt İstasyonu"),
    CHARGING("EV Şarj", "EV Şarj Noktası"),
    PARKING("Otopark", "Otopark"),
    REST("Dinlenme", "Dinlenme Tesisi"),
    HOSPITAL("Hastane", "Sağlık Kurumu")
}

data class NearbyPoi(
    val id: Long,
    val name: String,
    val category: PoiCategory,
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Double
)

sealed interface PoiUiState {
    data object Idle : PoiUiState
    data object Loading : PoiUiState
    data class Success(
        val items: List<NearbyPoi>,
        val updatedAtMillis: Long
    ) : PoiUiState
    data class Error(val message: String) : PoiUiState
}

class OverpassPoiRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(16, TimeUnit.SECONDS)
        .build()

    private val _state = MutableStateFlow<PoiUiState>(PoiUiState.Idle)
    val state: StateFlow<PoiUiState> = _state.asStateFlow()

    private var lastFetchLat: Double? = null
    private var lastFetchLon: Double? = null
    private var lastFetchMillis: Long = 0L

    suspend fun fetchNearbyPois(lat: Double, lon: Double, forceRefresh: Boolean = false) {
        val now = System.currentTimeMillis()
        val prevLat = lastFetchLat
        val prevLon = lastFetchLon
        val currentSuccess = _state.value as? PoiUiState.Success

        if (!forceRefresh && currentSuccess != null && prevLat != null && prevLon != null) {
            val movedMeters = haversineMeters(prevLat, prevLon, lat, lon)
            if (movedMeters < 1200.0 && (now - lastFetchMillis) < 5 * 60_000L) {
                return
            }
        }

        _state.value = PoiUiState.Loading
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val radiusMeters = 6000
                val query = buildString {
                    append("[out:json][timeout:12];(")
                    append("node[\"amenity\"=\"fuel\"](around:$radiusMeters,$lat,$lon);")
                    append("node[\"amenity\"=\"charging_station\"](around:$radiusMeters,$lat,$lon);")
                    append("node[\"amenity\"=\"parking\"](around:$radiusMeters,$lat,$lon);")
                    append("node[\"highway\"~\"rest_area|services\"](around:$radiusMeters,$lat,$lon);")
                    append("node[\"amenity\"~\"hospital|clinic\"](around:$radiusMeters,$lat,$lon);")
                    append(");out 60;")
                }

                val request = Request.Builder()
                    .url(OVERPASS_URL)
                    .header("User-Agent", "YolDostuAndroid/1.0")
                    .post("data=${java.net.URLEncoder.encode(query, "UTF-8")}".toRequestBody("application/x-www-form-urlencoded".toMediaType()))
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Sunucu hatası (${response.code})")
                    }
                    val body = response.body?.string().orEmpty()
                    parseOverpassJson(body, lat, lon)
                }
            }
        }

        result.fold(
            onSuccess = { items ->
                lastFetchLat = lat
                lastFetchLon = lon
                lastFetchMillis = now
                _state.value = PoiUiState.Success(items = items, updatedAtMillis = now)
            },
            onFailure = { error ->
                _state.value = PoiUiState.Error(
                    error.message ?: "Yakın noktalar alınamadı, internet bağlantınızı kontrol edin."
                )
            }
        )
    }

    companion object {
        private const val OVERPASS_URL = "https://overpass-api.de/api/interpreter"

        fun parseOverpassJson(jsonStr: String, originLat: Double, originLon: Double): List<NearbyPoi> {
            if (jsonStr.isBlank()) return emptyList()
            val root = JSONObject(jsonStr)
            val elements = root.optJSONArray("elements") ?: return emptyList()
            val list = ArrayList<NearbyPoi>(elements.length())

            for (i in 0 until elements.length()) {
                val obj = elements.optJSONObject(i) ?: continue
                val id = obj.optLong("id", i.toLong())
                val lat = obj.optDouble("lat", Double.NaN)
                val lon = obj.optDouble("lon", Double.NaN)
                if (lat.isNaN() || lon.isNaN()) continue

                val tags = obj.optJSONObject("tags")
                val amenity = tags?.optString("amenity").orEmpty()
                val highway = tags?.optString("highway").orEmpty()
                val category = when {
                    amenity == "fuel" -> PoiCategory.FUEL
                    amenity == "charging_station" -> PoiCategory.CHARGING
                    amenity == "parking" -> PoiCategory.PARKING
                    highway == "rest_area" || highway == "services" -> PoiCategory.REST
                    amenity == "hospital" || amenity == "clinic" -> PoiCategory.HOSPITAL
                    else -> PoiCategory.FUEL
                }

                val rawName = tags?.optString("name")?.takeIf { it.isNotBlank() }
                    ?: tags?.optString("brand")?.takeIf { it.isNotBlank() }
                    ?: tags?.optString("operator")?.takeIf { it.isNotBlank() }
                    ?: category.fallbackTitle

                val distance = haversineMeters(originLat, originLon, lat, lon)
                list.add(
                    NearbyPoi(
                        id = id,
                        name = rawName,
                        category = category,
                        latitude = lat,
                        longitude = lon,
                        distanceMeters = distance
                    )
                )
            }

            return list.sortedBy { it.distanceMeters }
        }

        fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6_371_000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return r * c
        }
    }
}
