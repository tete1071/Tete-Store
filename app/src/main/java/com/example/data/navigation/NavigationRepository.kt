package com.example.data.navigation

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Dual-provider address search & driving router:
 * - Uses TomTom Fuzzy Search & Traffic-Aware Routing when the user provides a free TomTom API key.
 * - Falls back seamlessly to free OpenStreetMap Nominatim + OSRM driving router when no key is set.
 */
class NavigationRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(14, TimeUnit.SECONDS)
        .build()

    suspend fun searchPlaces(
        query: String,
        nearLat: Double?,
        nearLon: Double?,
        tomtomApiKey: String
    ): List<PlaceSearchResult> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.length < 2) return@withContext emptyList()

        val key = tomtomApiKey.trim()
        if (key.isNotEmpty()) {
            val ttResults = searchTomTom(cleanQuery, nearLat, nearLon, key)
            if (ttResults.isNotEmpty()) return@withContext ttResults
        }

        val trResults = searchNominatim(cleanQuery, nearLat, nearLon, restrictToTurkey = true)
        if (trResults.isNotEmpty()) return@withContext trResults
        searchNominatim(cleanQuery, nearLat, nearLon, restrictToTurkey = false)
    }

    suspend fun calculateRoute(
        startLat: Double,
        startLon: Double,
        destLat: Double,
        destLon: Double,
        destinationName: String,
        tomtomApiKey: String
    ): ActiveNavigationRoute? = withContext(Dispatchers.IO) {
        val key = tomtomApiKey.trim()
        if (key.isNotEmpty()) {
            val ttRoute = calculateTomTomRoute(startLat, startLon, destLat, destLon, destinationName, key)
            if (ttRoute != null) return@withContext ttRoute
        }
        calculateOsrmRoute(startLat, startLon, destLat, destLon, destinationName)
    }

    private fun searchTomTom(
        query: String,
        nearLat: Double?,
        nearLon: Double?,
        apiKey: String
    ): List<PlaceSearchResult> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val bias = if (nearLat != null && nearLon != null) "&lat=$nearLat&lon=$nearLon" else ""
        val url = "https://api.tomtom.com/search/2/search/$encoded.json?key=$apiKey&language=tr-TR&countrySet=TR&limit=7$bias"
        val req = Request.Builder().url(url).build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string().orEmpty()
                val results = JSONObject(body).optJSONArray("results") ?: return@use emptyList()
                buildList {
                    for (i in 0 until results.length()) {
                        val obj = results.optJSONObject(i) ?: continue
                        val pos = obj.optJSONObject("position") ?: continue
                        val lat = pos.optDouble("lat", Double.NaN)
                        val lon = pos.optDouble("lon", Double.NaN)
                        if (!lat.isFinite() || !lon.isFinite()) continue
                        val poiName = obj.optJSONObject("poi")?.optString("name").orEmpty()
                        val addr = obj.optJSONObject("address")
                        val freeform = addr?.optString("freeformAddress").orEmpty()
                        val title = poiName.ifBlank { freeform.substringBefore(",").trim() }.ifBlank { query }
                        val subtitle = listOfNotNull(
                            freeform.takeIf { it.isNotBlank() && it != title },
                            addr?.optString("countrySubdivision")?.takeIf { it.isNotBlank() && !freeform.contains(it) }
                        ).joinToString(", ")
                        val dist = if (nearLat != null && nearLon != null) {
                            NavigationMath.haversineMeters(nearLat, nearLon, lat, lon)
                        } else null
                        add(
                            PlaceSearchResult(
                                id = obj.optString("id", "tt_$i"),
                                title = title,
                                subtitle = subtitle,
                                latitude = lat,
                                longitude = lon,
                                distanceMeters = dist
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun searchNominatim(
        query: String,
        nearLat: Double?,
        nearLon: Double?,
        restrictToTurkey: Boolean
    ): List<PlaceSearchResult> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val country = if (restrictToTurkey) "&countrycodes=tr" else ""
        val url = "https://nominatim.openstreetmap.org/search?format=jsonv2&accept-language=tr$country&limit=7&q=$encoded"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "YolDostu/1.0 (Android; +https://github.com/tete1071/Tete-Store)")
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val body = resp.body?.string().orEmpty()
                val arr = JSONArray(body)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val lat = obj.optString("lat").toDoubleOrNull() ?: continue
                        val lon = obj.optString("lon").toDoubleOrNull() ?: continue
                        val display = obj.optString("display_name")
                        val name = obj.optString("name").ifBlank { display.substringBefore(",").trim() }
                        val subtitle = display.substringAfter(",", "").trim()
                        val dist = if (nearLat != null && nearLon != null) {
                            NavigationMath.haversineMeters(nearLat, nearLon, lat, lon)
                        } else null
                        add(
                            PlaceSearchResult(
                                id = obj.optString("place_id", "osm_$i"),
                                title = name.ifBlank { query },
                                subtitle = subtitle,
                                latitude = lat,
                                longitude = lon,
                                distanceMeters = dist
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun calculateTomTomRoute(
        startLat: Double,
        startLon: Double,
        destLat: Double,
        destLon: Double,
        destinationName: String,
        apiKey: String
    ): ActiveNavigationRoute? {
        val url = "https://api.tomtom.com/routing/1/calculateRoute/" +
            "$startLat,$startLon:$destLat,$destLon/json" +
            "?key=$apiKey&traffic=true&language=tr-TR&instructionsType=text&routeType=fastest"
        val req = Request.Builder().url(url).build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val root = JSONObject(resp.body?.string().orEmpty())
                val route = root.optJSONArray("routes")?.optJSONObject(0) ?: return@use null
                val summary = route.optJSONObject("summary") ?: return@use null
                val distanceMeters = summary.optDouble("lengthInMeters", 0.0)
                val durationSeconds = summary.optDouble("travelTimeInSeconds", 0.0)
                val trafficDelay = summary.optInt("trafficDelayInSeconds", 0)

                val points = mutableListOf<Pair<Double, Double>>()
                val legs = route.optJSONArray("legs")
                if (legs != null) {
                    for (l in 0 until legs.length()) {
                        val pts = legs.optJSONObject(l)?.optJSONArray("points") ?: continue
                        for (p in 0 until pts.length()) {
                            val pt = pts.optJSONObject(p) ?: continue
                            val lat = pt.optDouble("latitude", Double.NaN)
                            val lon = pt.optDouble("longitude", Double.NaN)
                            if (lat.isFinite() && lon.isFinite()) points.add(lat to lon)
                        }
                    }
                }

                val steps = mutableListOf<RouteStep>()
                val instructions = route.optJSONObject("guidance")?.optJSONArray("instructions")
                if (instructions != null) {
                    for (i in 0 until instructions.length()) {
                        val inst = instructions.optJSONObject(i) ?: continue
                        val pt = inst.optJSONObject("point") ?: continue
                        val lat = pt.optDouble("latitude", Double.NaN)
                        val lon = pt.optDouble("longitude", Double.NaN)
                        if (!lat.isFinite() || !lon.isFinite()) continue
                        val currentOffset = inst.optDouble("routeOffsetInMeters", 0.0)
                        val nextOffset = if (i + 1 < instructions.length()) {
                            instructions.optJSONObject(i + 1)?.optDouble("routeOffsetInMeters", distanceMeters) ?: distanceMeters
                        } else {
                            distanceMeters
                        }
                        val stepLength = computeTomTomStepDistanceMeters(currentOffset, nextOffset)
                        val message = inst.optString("message").ifBlank { inst.optString("street") }
                        val maneuverRaw = inst.optString("maneuver", "STRAIGHT")
                        val (mType, mMod) = mapTomTomManeuver(maneuverRaw)
                        steps.add(
                            RouteStep(
                                instruction = message.ifBlank { "Devam edin" },
                                distanceMeters = stepLength,
                                latitude = lat,
                                longitude = lon,
                                maneuverType = mType,
                                maneuverModifier = mMod
                            )
                        )
                    }
                }

                if (points.size < 2) return@use null
                ActiveNavigationRoute(
                    destinationName = destinationName,
                    destinationLat = destLat,
                    destinationLon = destLon,
                    points = points,
                    distanceMeters = distanceMeters,
                    durationSeconds = durationSeconds,
                    trafficDelaySeconds = trafficDelay,
                    steps = steps,
                    sourceLabel = "TomTom Trafik",
                    isTrafficAware = true
                )
            }
        }.onFailure { err ->
            Log.w("NavigationRepository", "TomTom routing failed", err)
        }.getOrNull()
    }

    private fun calculateOsrmRoute(
        startLat: Double,
        startLon: Double,
        destLat: Double,
        destLon: Double,
        destinationName: String
    ): ActiveNavigationRoute? {
        val url = "https://router.project-osrm.org/route/v1/driving/" +
            "$startLon,$startLat;$destLon,$destLat?overview=full&geometries=geojson&steps=true"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "YolDostu/1.0 (Android; +https://github.com/tete1071/Tete-Store)")
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val root = JSONObject(resp.body?.string().orEmpty())
                val route = root.optJSONArray("routes")?.optJSONObject(0) ?: return@use null
                val distanceMeters = route.optDouble("distance", 0.0)
                val durationSeconds = route.optDouble("duration", 0.0)

                val coords = route.optJSONObject("geometry")?.optJSONArray("coordinates") ?: return@use null
                val points = buildList {
                    for (i in 0 until coords.length()) {
                        val pair = coords.optJSONArray(i) ?: continue
                        if (pair.length() < 2) continue
                        val lon = pair.optDouble(0, Double.NaN)
                        val lat = pair.optDouble(1, Double.NaN)
                        if (lat.isFinite() && lon.isFinite()) add(lat to lon)
                    }
                }

                val steps = mutableListOf<RouteStep>()
                val legs = route.optJSONArray("legs")
                if (legs != null) {
                    for (l in 0 until legs.length()) {
                        val legSteps = legs.optJSONObject(l)?.optJSONArray("steps") ?: continue
                        for (s in 0 until legSteps.length()) {
                            val st = legSteps.optJSONObject(s) ?: continue
                            val maneuver = st.optJSONObject("maneuver") ?: continue
                            val loc = maneuver.optJSONArray("location") ?: continue
                            if (loc.length() < 2) continue
                            val lon = loc.optDouble(0, Double.NaN)
                            val lat = loc.optDouble(1, Double.NaN)
                            if (!lat.isFinite() || !lon.isFinite()) continue
                            val type = maneuver.optString("type", "continue")
                            val modifier = maneuver.optString("modifier", "")
                            val exit = if (maneuver.has("exit")) maneuver.optInt("exit") else null
                            val street = st.optString("name", "")
                            steps.add(
                                RouteStep(
                                    instruction = TurkishManeuverFormatter.formatOsrmStep(type, modifier, street, exit),
                                    distanceMeters = st.optDouble("distance", 0.0),
                                    latitude = lat,
                                    longitude = lon,
                                    maneuverType = type,
                                    maneuverModifier = modifier
                                )
                            )
                        }
                    }
                }

                if (points.size < 2) return@use null
                ActiveNavigationRoute(
                    destinationName = destinationName,
                    destinationLat = destLat,
                    destinationLon = destLon,
                    points = points,
                    distanceMeters = distanceMeters,
                    durationSeconds = durationSeconds,
                    trafficDelaySeconds = 0,
                    steps = steps,
                    sourceLabel = "OpenStreetMap / OSRM",
                    isTrafficAware = false
                )
            }
        }.onFailure { err ->
            Log.w("NavigationRepository", "OSRM routing failed", err)
        }.getOrNull()
    }

    private fun mapTomTomManeuver(raw: String): Pair<String, String> {
        val m = raw.uppercase()
        return when {
            m.contains("ARRIVE") -> "arrive" to ""
            m.contains("DEPART") -> "depart" to ""
            m.contains("ROUNDABOUT") -> "roundabout" to ""
            m.contains("TURN_LEFT") -> "turn" to "left"
            m.contains("SHARP_LEFT") -> "turn" to "sharp left"
            m.contains("BEAR_LEFT") || m.contains("KEEP_LEFT") -> "turn" to "slight left"
            m.contains("TURN_RIGHT") -> "turn" to "right"
            m.contains("SHARP_RIGHT") -> "turn" to "sharp right"
            m.contains("BEAR_RIGHT") || m.contains("KEEP_RIGHT") -> "turn" to "slight right"
            m.contains("MAKE_UTURN") -> "turn" to "uturn"
            else -> "continue" to ""
        }
    }

    companion object {
        fun computeTomTomStepDistanceMeters(currentOffsetMeters: Double, nextOffsetMeters: Double): Double {
            if (!currentOffsetMeters.isFinite() || !nextOffsetMeters.isFinite()) return 0.0
            return (nextOffsetMeters - currentOffsetMeters).coerceAtLeast(0.0)
        }
    }
}
