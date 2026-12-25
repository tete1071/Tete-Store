package com.example.data.radio

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

data class RadioCountry(
    val name: String,
    val isoCode: String,
    val stationCount: Int,
    val flag: String = isoCodeToFlag(isoCode)
) {
    val isSpecialShortcut: Boolean
        get() = isoCode == CODE_FAVORITES || isoCode == CODE_CUSTOM

    companion object {
        const val CODE_FAVORITES = "__FAV__"
        const val CODE_CUSTOM = "__CUSTOM__"
        const val CODE_SEARCH = "__SEARCH__"
    }
}

fun isoCodeToFlag(isoCode: String): String {
    val clean = isoCode.trim().uppercase(Locale.ROOT)
    if (clean.length != 2 || clean.any { it !in 'A'..'Z' }) return "🌍"
    val first = 0x1F1E6 + (clean[0] - 'A')
    val second = 0x1F1E6 + (clean[1] - 'A')
    return String(Character.toChars(first)) + String(Character.toChars(second))
}

fun localizedCountryName(isoCode: String, fallbackName: String): String {
    val code = isoCode.trim().uppercase(Locale.ROOT)
    return when (code) {
        "TR" -> "Türkiye"
        "US" -> "ABD"
        "GB" -> "İngiltere"
        "DE" -> "Almanya"
        "FR" -> "Fransa"
        "BR" -> "Brezilya"
        "IT" -> "İtalya"
        "ES" -> "İspanya"
        "NL" -> "Hollanda"
        "RU" -> "Rusya"
        "CA" -> "Kanada"
        "AU" -> "Avustralya"
        "JP" -> "Japonya"
        "AZ" -> "Azerbaycan"
        "GR" -> "Yunanistan"
        "AE" -> "BAE"
        "KR" -> "Güney Kore"
        "CH" -> "İsviçre"
        "AT" -> "Avusturya"
        "SE" -> "İsveç"
        "NO" -> "Norveç"
        "DK" -> "Danimarka"
        "BE" -> "Belçika"
        "PT" -> "Portekiz"
        "PL" -> "Polonya"
        "AR" -> "Arjantin"
        "MX" -> "Meksika"
        "EG" -> "Mısır"
        "UA" -> "Ukrayna"
        "RO" -> "Romanya"
        "BG" -> "Bulgaristan"
        "IN" -> "Hindistan"
        "CN" -> "Çin"
        "ID" -> "Endonezya"
        "SA" -> "Suudi Arabistan"
        "QA" -> "Katar"
        "ZA" -> "Güney Afrika"
        else -> {
            val turkishLocale = Locale.forLanguageTag("tr-TR")
            val localized = if (code.length == 2 && code.all { it in 'A'..'Z' }) {
                runCatching {
                    Locale.Builder().setRegion(code).build().getDisplayCountry(turkishLocale)
                }.getOrNull().orEmpty()
            } else ""
            when {
                localized.isNotBlank() && !localized.equals(code, ignoreCase = true) -> localized
                fallbackName.isNotBlank() -> fallbackName.trim()
                else -> code.ifBlank { "Diğer" }
            }
        }
    }
}

/**
 * Free, open, zero-key Radio Browser API client with automatic mirror failover.
 * Returns all world countries and thousands of live stations per country.
 */
class RadioBrowserApi {

    private val client = OkHttpClient.Builder()
        .connectTimeout(9, TimeUnit.SECONDS)
        .readTimeout(14, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var preferredMirrorIndex = 0

    suspend fun fetchCountries(): Result<List<RadioCountry>> = withContext(Dispatchers.IO) {
        val path = "/json/countries?order=stationcount&reverse=true&hidebroken=true"
        requestJsonArray(path).mapCatching { array ->
            val merged = LinkedHashMap<String, RadioCountry>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val count = obj.optInt("stationcount", 0)
                if (count <= 0) continue
                val rawIso = obj.optString("iso_3166_1").trim().uppercase(Locale.ROOT)
                val rawName = obj.optString("name").trim()
                val key = if (rawIso.length == 2) rawIso else rawName.lowercase(Locale.ROOT)
                if (key.isBlank()) continue
                val existing = merged[key]
                if (existing != null) {
                    merged[key] = existing.copy(stationCount = existing.stationCount + count)
                } else {
                    val displayName = localizedCountryName(rawIso, rawName)
                    val flag = if (rawIso.length == 2) isoCodeToFlag(rawIso) else countryFlagFor(displayName)
                    merged[key] = RadioCountry(
                        name = displayName,
                        isoCode = rawIso.ifBlank { rawName },
                        stationCount = count,
                        flag = flag
                    )
                }
            }
            merged.values.sortedByDescending { it.stationCount }
        }
    }

    suspend fun fetchStationsByCountry(
        isoCode: String,
        offset: Int = 0,
        limit: Int = 250
    ): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        val cleanIso = isoCode.trim().uppercase(Locale.ROOT)
        val encoded = URLEncoder.encode(cleanIso, "UTF-8")
        val path = if (cleanIso.length == 2 && cleanIso.all { it in 'A'..'Z' }) {
            "/json/stations/bycountrycodeexact/$encoded?order=clickcount&reverse=true&hidebroken=true&limit=$limit&offset=$offset"
        } else {
            "/json/stations/bycountry/$encoded?order=clickcount&reverse=true&hidebroken=true&limit=$limit&offset=$offset"
        }
        requestJsonArray(path).mapCatching { parseStationsArray(it, cleanIso) }
    }

    suspend fun searchStations(
        query: String,
        countryCode: String? = null,
        limit: Int = 200
    ): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext Result.success(emptyList())
        val encodedQuery = URLEncoder.encode(trimmed, "UTF-8")
        val countryParam = countryCode
            ?.trim()
            ?.uppercase(Locale.ROOT)
            ?.takeIf { it.length == 2 && it.all { c -> c in 'A'..'Z' } }
            ?.let { "&countrycode=$it" }
            .orEmpty()
        val path = "/json/stations/search?name=$encodedQuery$countryParam&order=clickcount&reverse=true&hidebroken=true&limit=$limit"
        requestJsonArray(path).mapCatching { parseStationsArray(it, countryCode.orEmpty()) }
    }

    private fun parseStationsArray(array: JSONArray, fallbackIso: String): List<RadioStation> {
        val seenUrls = HashSet<String>()
        val result = ArrayList<RadioStation>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val name = obj.optString("name").trim().replace(Regex("\\s+"), " ")
            if (name.isBlank()) continue
            val resolvedUrl = obj.optString("url_resolved").trim()
            val fallbackUrl = obj.optString("url").trim()
            val streamUrl = resolvedUrl.ifBlank { fallbackUrl }
            if (!streamUrl.startsWith("http://", ignoreCase = true) &&
                !streamUrl.startsWith("https://", ignoreCase = true)
            ) {
                continue
            }
            val normalizedUrl = streamUrl.lowercase(Locale.ROOT)
            if (!seenUrls.add(normalizedUrl)) continue

            val uuid = obj.optString("stationuuid").trim()
                .ifBlank { "rb_${streamUrl.hashCode().toUInt()}" }
            val iso = obj.optString("countrycode").trim().uppercase(Locale.ROOT)
                .ifBlank { fallbackIso.uppercase(Locale.ROOT) }
            val rawCountry = obj.optString("country").trim()
            val countryLabel = localizedCountryName(iso, rawCountry)
            val tags = obj.optString("tags").trim()
                .split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() && it.length <= 24 }
                .take(2)
                .joinToString(" • ")
                .ifBlank { "Canlı Yayın" }
            val bitrate = obj.optInt("bitrate", 0).coerceAtLeast(0)
            val codec = obj.optString("codec").trim().uppercase(Locale.ROOT).take(10)

            result.add(
                RadioStation(
                    id = "rb_$uuid",
                    name = name.take(72),
                    category = countryLabel,
                    country = countryLabel,
                    genre = tags,
                    streamUrl = streamUrl,
                    isCustom = false,
                    isFavorite = false,
                    countryCode = iso,
                    bitrateKbps = bitrate,
                    codec = codec
                )
            )
        }
        return result
    }

    private fun requestJsonArray(path: String): Result<JSONArray> {
        val total = MIRRORS.size
        var lastError: Throwable? = null
        val startIdx = preferredMirrorIndex.coerceIn(0, total - 1)
        for (attempt in 0 until total) {
            val idx = (startIdx + attempt) % total
            val baseUrl = MIRRORS[idx]
            try {
                val request = Request.Builder()
                    .url(baseUrl + path)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("HTTP ${response.code}")
                    }
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) throw IllegalStateException("Boş yanıt")
                    preferredMirrorIndex = idx
                    return Result.success(JSONArray(body))
                }
            } catch (t: Throwable) {
                lastError = t
            }
        }
        return Result.failure(lastError ?: IllegalStateException("Radyo dizinine ulaşılamadı"))
    }

    companion object {
        private const val USER_AGENT = "YolDostu/1.0 (Android Auto World Radio)"
        private val MIRRORS = listOf(
            "https://de1.api.radio-browser.info",
            "https://nl1.api.radio-browser.info",
            "https://at1.api.radio-browser.info",
            "https://fr1.api.radio-browser.info",
            "https://all.api.radio-browser.info"
        )
    }
}
