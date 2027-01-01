package com.example.location

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import org.json.JSONObject
import kotlin.coroutines.resume

object GeocoderHelper {

    private const val USER_AGENT = "YolDostu/1.0 (com.aistudio.applet.tgskwu; Android Auto navigation)"

    suspend fun reverseGeocodeLabel(
        context: Context,
        latitude: Double,
        longitude: Double
    ): String? = withContext(Dispatchers.IO) {
        val addr = fetchAddress(context, latitude, longitude)
        if (addr != null) {
            formatShortPlace(addr)?.let { return@withContext it }
        }
        fetchNominatimPlace(latitude, longitude)
    }

    /**
     * Resolves the Turkish district ("ilçe", e.g., Çankaya, Kadıköy, Yenimahalle) for the given
     * coordinates. Uses Android Geocoder first, then falls back to OpenStreetMap Nominatim so
     * head units or devices without GMS geocoder still announce the district reliably.
     */
    suspend fun reverseGeocodeDistrict(
        context: Context,
        latitude: Double,
        longitude: Double
    ): String? = withContext(Dispatchers.IO) {
        val addr = fetchAddress(context, latitude, longitude)
        val fromGeocoder = addr?.let { extractDistrict(it) }
        if (!fromGeocoder.isNullOrBlank()) return@withContext fromGeocoder
        fetchNominatimDistrict(latitude, longitude)
    }

    private suspend fun fetchAddress(
        context: Context,
        latitude: Double,
        longitude: Double
    ): Address? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context.applicationContext, Locale.forLanguageTag("tr-TR"))

        val addresses: List<Address>? = withTimeoutOrNull(4_000L) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    runCatching {
                        geocoder.getFromLocation(latitude, longitude, 1) { list ->
                            if (cont.isActive) cont.resume(list)
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                runCatching { geocoder.getFromLocation(latitude, longitude, 1) }.getOrNull()
            }
        }
        return addresses?.firstOrNull()
    }

    private fun extractDistrict(address: Address): String? {
        // On Turkish addresses, subAdminArea is the district (ilçe), while smaller towns sometimes
        // land in locality or subLocality.
        val raw = address.subAdminArea?.takeIf { it.isNotBlank() }
            ?: address.locality?.takeIf { it.isNotBlank() }
            ?: address.subLocality?.takeIf { it.isNotBlank() }
            ?: address.adminArea?.takeIf { it.isNotBlank() }
            ?: return null
        return cleanDistrictName(raw)
    }

    private fun cleanDistrictName(raw: String): String {
        return raw.trim()
            .removeSuffix(" İlçesi")
            .removeSuffix(" ilçesi")
            .removeSuffix(" Belediyesi")
            .trim()
    }

    private fun fetchNominatimJson(latitude: Double, longitude: Double): JSONObject? {
        return runCatching {
            val urlStr = String.format(
                Locale.US,
                "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.6f&lon=%.6f&accept-language=tr&zoom=14",
                latitude,
                longitude
            )
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4_000
                readTimeout = 4_000
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                JSONObject(body).optJSONObject("address")
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun fetchNominatimDistrict(latitude: Double, longitude: Double): String? {
        val addr = fetchNominatimJson(latitude, longitude) ?: return null
        val candidates = listOf("town", "county", "city_district", "district", "suburb", "city", "province")
        for (key in candidates) {
            val value = addr.optString(key, "").trim()
            if (value.isNotBlank()) return cleanDistrictName(value)
        }
        return null
    }

    private fun fetchNominatimPlace(latitude: Double, longitude: Double): String? {
        val addr = fetchNominatimJson(latitude, longitude) ?: return null
        val neighborhood = addr.optString("neighbourhood", "").ifBlank { addr.optString("suburb", "") }
        val district = listOf("town", "county", "city_district", "district", "city")
            .firstNotNullOfOrNull { addr.optString(it, "").takeIf { v -> v.isNotBlank() } }
            ?.let(::cleanDistrictName)
        return listOfNotNull(
            neighborhood.takeIf { it.isNotBlank() },
            district
        ).distinct().joinToString(", ").takeIf { it.isNotBlank() }
    }

    private fun formatShortPlace(address: Address): String? {
        val parts = listOfNotNull(
            address.subLocality?.takeIf { it.isNotBlank() }
                ?: address.thoroughfare?.takeIf { it.isNotBlank() },
            address.subAdminArea?.takeIf { it.isNotBlank() }
                ?: address.locality?.takeIf { it.isNotBlank() },
            address.adminArea?.takeIf { it.isNotBlank() }
        ).distinct()

        return when {
            parts.size >= 2 -> "${parts[0]}, ${parts[1]}"
            parts.size == 1 -> parts[0]
            else -> address.featureName?.takeIf { it.isNotBlank() }
        }
    }
}
