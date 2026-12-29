package com.example.data.poi

import android.util.Log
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
    HOSPITAL("Hastane", "Sağlık Kurumu"),
    PHARMACY("Eczane", "Eczane")
}

data class RoadSpeedInfo(
    val roadName: String?,
    val maxSpeedKmh: Int?
)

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

    private var lastRoadLat: Double? = null
    private var lastRoadLon: Double? = null
    private var lastRoadFetchMillis: Long = 0L
    private var lastRoadInfo: RoadSpeedInfo? = null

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
                    append("node[\"amenity\"=\"pharmacy\"](around:$radiusMeters,$lat,$lon);")
                    append(");out 80;")
                }
                val body = executeOverpassWithFailover(query)
                parseOverpassJson(body, lat, lon)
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
                Log.w("OverpassPoiRepo", "fetchNearbyPois failed", error)
                _state.value = PoiUiState.Error(
                    error.message ?: "Yakın noktalar alınamadı, internet bağlantınızı kontrol edin."
                )
            }
        )
    }

    /**
     * Fetches current street name and OSM maxspeed tag near the vehicle coordinates.
     * Throttled with mirror failover and stale-entry expiry (2 min).
     */
    suspend fun fetchRoadInfo(lat: Double, lon: Double): RoadSpeedInfo? {
        if (!lat.isFinite() || !lon.isFinite()) return lastRoadInfo
        val now = System.currentTimeMillis()
        if (lastRoadInfo != null && (now - lastRoadFetchMillis) > ROAD_INFO_STALE_MS) {
            lastRoadInfo = null
        }
        val prevLat = lastRoadLat
        val prevLon = lastRoadLon
        if (prevLat != null && prevLon != null) {
            val moved = haversineMeters(prevLat, prevLon, lat, lon)
            if (moved < 45.0 && (now - lastRoadFetchMillis) < 25_000L) {
                return lastRoadInfo
            }
            if ((now - lastRoadFetchMillis) < 16_000L) {
                return lastRoadInfo
            }
        }
        lastRoadFetchMillis = now
        val fetched = withContext(Dispatchers.IO) {
            runCatching {
                val query = "[out:json][timeout:8];way(around:38,$lat,$lon)[\"highway\"][\"name\"];out tags 5;"
                val body = executeOverpassWithFailover(query)
                parseRoadSpeedInfo(body)
            }.onFailure { err ->
                Log.w("OverpassPoiRepo", "fetchRoadInfo failed on all mirrors", err)
            }.getOrNull()
        }
        if (fetched != null) {
            lastRoadLat = lat
            lastRoadLon = lon
            lastRoadInfo = fetched
        }
        return lastRoadInfo
    }

    private fun executeOverpassWithFailover(query: String): String {
        val encoded = "data=${java.net.URLEncoder.encode(query, "UTF-8")}"
        val mediaType = "application/x-www-form-urlencoded".toMediaType()
        var lastError: Throwable? = null
        for (url in OVERPASS_URLS) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "YolDostuAndroid/1.0")
                    .post(encoded.toRequestBody(mediaType))
                    .build()
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string().orEmpty()
                        if (body.isNotBlank()) return body
                    } else {
                        lastError = IllegalStateException("Sunucu hatası (${response.code}) - $url")
                        Log.w("OverpassPoiRepo", "Overpass mirror HTTP ${response.code}: $url")
                    }
                }
            } catch (err: Throwable) {
                lastError = err
                Log.w("OverpassPoiRepo", "Overpass mirror error: $url", err)
            }
        }
        throw lastError ?: IllegalStateException("Overpass sunucularına ulaşılamadı")
    }

    companion object {
        private val OVERPASS_URLS = listOf(
            "https://overpass-api.de/api/interpreter",
            "https://overpass.kumi.systems/api/interpreter",
            "https://maps.mail.ru/osm/tools/overpass/api/interpreter"
        )
        private const val ROAD_INFO_STALE_MS = 120_000L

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
                    amenity == "pharmacy" -> PoiCategory.PHARMACY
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

        fun parseRoadSpeedInfo(jsonStr: String): RoadSpeedInfo? {
            if (jsonStr.isBlank()) return null
            val elements = JSONObject(jsonStr).optJSONArray("elements") ?: return null
            var bestName: String? = null
            var bestSpeed: Int? = null
            for (i in 0 until elements.length()) {
                val tags = elements.optJSONObject(i)?.optJSONObject("tags") ?: continue
                val name = tags.optString("name:tr").takeIf { it.isNotBlank() }
                    ?: tags.optString("name").takeIf { it.isNotBlank() }
                val rawMax = tags.optString("maxspeed").trim()
                val parsedSpeed = parseMaxSpeedKmh(rawMax)
                val highway = tags.optString("highway")
                if (bestName == null && name != null) {
                    bestName = name
                }
                if (bestSpeed == null && parsedSpeed != null) {
                    bestSpeed = parsedSpeed
                } else if (bestSpeed == null && highway.isNotBlank()) {
                    bestSpeed = inferDefaultSpeedLimit(highway)
                }
                if (bestName != null && parsedSpeed != null) {
                    bestName = name ?: bestName
                    bestSpeed = parsedSpeed
                    break
                }
            }
            return if (bestName != null || bestSpeed != null) {
                RoadSpeedInfo(roadName = bestName, maxSpeedKmh = bestSpeed)
            } else {
                null
            }
        }

        private fun parseMaxSpeedKmh(raw: String): Int? {
            if (raw.isBlank()) return null
            val match = Regex("(\\d{2,3})").find(raw) ?: return null
            val value = match.groupValues[1].toIntOrNull() ?: return null
            val kmh = if (raw.contains("mph", ignoreCase = true)) {
                (value * 1.60934).toInt()
            } else {
                value
            }
            return kmh.takeIf { it in 20..180 }
        }

        private fun inferDefaultSpeedLimit(highway: String): Int? = when (highway) {
            "motorway", "motorway_link" -> 130
            "trunk", "trunk_link" -> 110
            "primary" -> 90
            "secondary", "tertiary" -> 70
            "residential", "living_street", "unclassified" -> 50
            else -> null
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
