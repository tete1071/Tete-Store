package com.example.media

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

enum class M3uTargetMode(val label: String) {
    AUTO("Otomatik (TV + FM)"),
    TV_ONLY("Sadece Canlı TV"),
    RADIO_ONLY("Sadece FM Radyo")
}

data class M3uEntry(
    val name: String,
    val group: String,
    val url: String,
    val isLikelyRadio: Boolean,
    val country: String = "M3U Liste"
)

data class M3uBatchResult(
    val addedCount: Int,
    val skippedDuplicates: Int
)

object M3uParser {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)\s*=\s*(?:"([^"]*)"|'([^']*)')""")
    private val fmWordRegex = Regex("""\bfm\b""", RegexOption.IGNORE_CASE)

    private val audioStreamHints = listOf(
        ".mp3", ".aac", ".ogg", ".opus", ".flac", ".pls", ".wav",
        "icecast", "shoutcast", "streamtheworld", "listen.powerapp",
        "radyofenomen", "radiofrance", "somafm", "radioparadise",
        "listen.", ":8000", "radiotvonline.com"
    )

    private val supportedSchemes = listOf("http://", "https://", "rtsp://", "rtmp://", "mms://")

    suspend fun fetchM3uFromUrl(rawUrl: String): Result<String> = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        if (!url.startsWith("http://", ignoreCase = true) &&
            !url.startsWith("https://", ignoreCase = true)
        ) {
            return@withContext Result.failure(
                IllegalArgumentException("Geçerli bir http:// veya https:// M3U adresi girin.")
            )
        }

        runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "YolDostu/1.0 (Android)")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Liste indirilemedi (HTTP ${response.code}).")
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    throw IllegalStateException("İndirilen M3U listesi boş.")
                }
                body
            }
        }
    }

    fun parseM3uContent(rawText: String): List<M3uEntry> {
        val cleaned = rawText.removePrefix("\uFEFF")
        val lines = cleaned.split(Regex("\\r?\\n"))

        // If the user pasted a raw HLS media segment playlist (with .ts chunks), avoid importing segments as channels
        val isMediaSegmentPlaylist = lines.any { line ->
            val trimmed = line.trim()
            trimmed.startsWith("#EXT-X-TARGETDURATION", ignoreCase = true) ||
                trimmed.startsWith("#EXT-X-MEDIA-SEQUENCE", ignoreCase = true)
        }

        var pendingName: String? = null
        var pendingGroup: String? = null
        var pendingCountry: String? = null
        var pendingRadioFlag: Boolean? = null

        val result = mutableListOf<M3uEntry>()
        val seenUrls = mutableSetOf<String>()

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            if (line.startsWith("#EXTINF", ignoreCase = true)) {
                val parsedMeta = parseExtInfLine(line)
                pendingName = parsedMeta.name
                if (parsedMeta.group.isNotBlank()) {
                    pendingGroup = parsedMeta.group
                }
                if (parsedMeta.country.isNotBlank()) {
                    pendingCountry = parsedMeta.country
                }
                pendingRadioFlag = parsedMeta.radioFlag
                continue
            }

            if (line.startsWith("#EXTGRP:", ignoreCase = true)) {
                val grp = line.substringAfter(":").trim()
                if (grp.isNotEmpty()) {
                    pendingGroup = grp
                }
                continue
            }

            if (line.startsWith("#")) {
                continue
            }

            val lowerUrl = line.lowercase()
            if (supportedSchemes.none { lowerUrl.startsWith(it) }) {
                pendingName = null
                pendingGroup = null
                pendingCountry = null
                pendingRadioFlag = null
                continue
            }

            if (isMediaSegmentPlaylist && (lowerUrl.endsWith(".ts") || lowerUrl.contains(".ts?"))) {
                pendingName = null
                pendingGroup = null
                pendingCountry = null
                pendingRadioFlag = null
                continue
            }

            if (!seenUrls.add(lowerUrl)) {
                pendingName = null
                pendingGroup = null
                pendingCountry = null
                pendingRadioFlag = null
                continue
            }

            val resolvedName = pendingName?.takeIf { it.isNotBlank() } ?: deriveNameFromUrl(line)
            val resolvedGroup = pendingGroup?.takeIf { it.isNotBlank() } ?: "M3U Liste"
            val resolvedCountry = pendingCountry?.takeIf { it.isNotBlank() } ?: "M3U Liste"
            val isRadio = detectRadio(
                name = resolvedName,
                group = resolvedGroup,
                url = line,
                explicitRadioFlag = pendingRadioFlag
            )

            result.add(
                M3uEntry(
                    name = resolvedName,
                    group = resolvedGroup,
                    url = line,
                    isLikelyRadio = isRadio,
                    country = resolvedCountry
                )
            )

            pendingName = null
            pendingGroup = null
            pendingCountry = null
            pendingRadioFlag = null
        }

        return result
    }

    private data class ExtInfMeta(
        val name: String,
        val group: String,
        val country: String,
        val radioFlag: Boolean?
    )

    private fun parseExtInfLine(line: String): ExtInfMeta {
        val commaIndex = findTopLevelComma(line)
        val headerPart = if (commaIndex >= 0) line.substring(0, commaIndex) else line
        val titleAfterComma = if (commaIndex >= 0) line.substring(commaIndex + 1).trim() else ""

        var tvgName = ""
        var groupTitle = ""
        var tvgCountry = ""
        var radioFlag: Boolean? = null

        attrRegex.findAll(headerPart).forEach { match ->
            val key = match.groupValues[1].lowercase()
            val value = (match.groupValues[2].ifEmpty { match.groupValues[3] }).trim()
            when (key) {
                "tvg-name" -> if (tvgName.isEmpty()) tvgName = value
                "group-title" -> if (groupTitle.isEmpty()) groupTitle = value
                "tvg-country" -> if (tvgCountry.isEmpty()) tvgCountry = value
                "radio" -> radioFlag = value.equals("true", ignoreCase = true) || value == "1"
            }
        }

        val finalName = titleAfterComma.ifBlank { tvgName }
        return ExtInfMeta(
            name = finalName,
            group = groupTitle,
            country = tvgCountry,
            radioFlag = radioFlag
        )
    }

    private fun findTopLevelComma(line: String): Int {
        var inDoubleQuotes = false
        var inSingleQuotes = false
        for (i in line.indices) {
            val ch = line[i]
            when {
                ch == '"' && !inSingleQuotes -> inDoubleQuotes = !inDoubleQuotes
                ch == '\'' && !inDoubleQuotes -> inSingleQuotes = !inSingleQuotes
                ch == ',' && !inDoubleQuotes && !inSingleQuotes -> return i
            }
        }
        return -1
    }

    private fun detectRadio(
        name: String,
        group: String,
        url: String,
        explicitRadioFlag: Boolean?
    ): Boolean {
        if (explicitRadioFlag != null) return explicitRadioFlag

        val lowerGroup = group.lowercase()
        if (lowerGroup.contains("radyo") ||
            lowerGroup.contains("radio") ||
            lowerGroup.contains("audio") ||
            fmWordRegex.containsMatchIn(lowerGroup)
        ) {
            return true
        }

        val lowerName = name.lowercase()
        if (lowerName.contains("radyo") ||
            lowerName.contains("radio") ||
            fmWordRegex.containsMatchIn(lowerName)
        ) {
            return true
        }

        val lowerUrl = url.lowercase()
        return audioStreamHints.any { lowerUrl.contains(it) }
    }

    private fun deriveNameFromUrl(url: String): String {
        val withoutQuery = url.substringBefore("?").trimEnd('/')
        val segment = withoutQuery.substringAfterLast('/')
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
        if (segment.isNotBlank() &&
            !segment.equals("playlist", ignoreCase = true) &&
            !segment.equals("master", ignoreCase = true) &&
            !segment.equals("index", ignoreCase = true) &&
            !segment.equals("live", ignoreCase = true)
        ) {
            return segment.replaceFirstChar { it.uppercase() }
        }
        val host = url.substringAfter("://").substringBefore("/").substringBefore(":")
        return host.ifBlank { "Özel Yayın" }
    }
}
