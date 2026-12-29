package com.example.auto.voice

import com.example.auto.AutoDashboardScreen
import com.example.data.radio.RadioStation
import com.example.data.tv.TvChannel
import java.util.Locale

sealed interface AutoVoiceCommand {
    data class PlayRadioStation(val station: RadioStation) : AutoVoiceCommand
    data class StepRadio(val step: Int) : AutoVoiceCommand
    data class OpenTvChannel(val channel: TvChannel) : AutoVoiceCommand
    data class StepTvChannel(val step: Int) : AutoVoiceCommand
    data object OpenTvGrid : AutoVoiceCommand
    data object StopTv : AutoVoiceCommand
    data class SearchYouTubeMusic(val query: String) : AutoVoiceCommand
    data class SearchYouTube(val query: String) : AutoVoiceCommand
    data object OpenYouTubeMusic : AutoVoiceCommand
    data object OpenYouTube : AutoVoiceCommand
    data object StopMedia : AutoVoiceCommand
    data object ResumeMedia : AutoVoiceCommand
    data object NextMedia : AutoVoiceCommand
    data object PreviousMedia : AutoVoiceCommand
    data class OpenScreen(val tabId: String) : AutoVoiceCommand
    data object OpenMapFullscreen : AutoVoiceCommand
    data class ToggleNightMode(val enable: Boolean) : AutoVoiceCommand
    data class SetSpeedLimit(val limitKmh: Int) : AutoVoiceCommand
    data object StartTrip : AutoVoiceCommand
    data object StopTrip : AutoVoiceCommand
    data object ResetTrip : AutoVoiceCommand
    data object OpenEmergency : AutoVoiceCommand
    data class NavigateTo(val destinationQuery: String) : AutoVoiceCommand
    data object NavigateHome : AutoVoiceCommand
    data object NavigateWork : AutoVoiceCommand
    data object CancelNavigation : AutoVoiceCommand
    data class ToggleTrafficLayer(val enable: Boolean) : AutoVoiceCommand
    data class Unknown(val rawText: String) : AutoVoiceCommand
}

/**
 * Deterministic Turkish push-to-talk command parser.
 * Zero network dependency, sub-millisecond matching against live radio & TV catalogs.
 */
object AutoVoiceCommandParser {

    private val FILLER_TOKENS = setOf(
        "ac", "cal", "baslat", "oynat", "dinle", "ara", "bul", "getir", "goster", "git", "gec",
        "yap", "ver", "lutfen", "bana", "hemen", "simdi", "ekrani", "ekranina", "uygulamasi",
        "kanali", "kanalini", "radyosu", "radyosunu", "istasyonu", "den", "dan", "ten", "tan",
        "da", "de", "ta", "te", "yi", "i", "u", "yu", "muzigini", "sarkisini"
    )

    private val SPEED_LIMIT_REGEX = Regex("""(\d{2,3})""")

    fun normalizeTurkish(input: String): String {
        val lower = input.lowercase(Locale.forLanguageTag("tr-TR"))
        val sb = StringBuilder(lower.length)
        for (ch in lower) {
            when (ch) {
                'ı', 'î' -> sb.append('i')
                'ğ' -> sb.append('g')
                'ü', 'û' -> sb.append('u')
                'ş' -> sb.append('s')
                'ö' -> sb.append('o')
                'ç' -> sb.append('c')
                'â' -> sb.append('a')
                '\'', '’', '`', '"', ',', '.', '!', '?', ';', ':', '(', ')', '-', '_' -> sb.append(' ')
                else -> if (ch.isLetterOrDigit() || ch == ' ') sb.append(ch)
            }
        }
        return sb.toString()
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun parse(
        rawTranscript: String,
        radioStations: List<RadioStation>,
        tvChannels: List<TvChannel>
    ): AutoVoiceCommand {
        val raw = rawTranscript.trim()
        if (raw.isBlank()) return AutoVoiceCommand.Unknown("")

        val norm = normalizeTurkish(raw)

        // 1. Emergency / SOS (highest priority)
        if (norm.contains("acil") || norm.contains("112") || norm.contains("imdat") ||
            norm.contains("sos") || norm.contains("yardim cagir") || norm == "yardim"
        ) {
            return AutoVoiceCommand.OpenEmergency
        }

        // 1b. In-app navigation & traffic controls
        if (norm.contains("trafik") || norm.contains("trafigi")) {
            if (norm.contains("kapat") || norm.contains("gizle") || norm.contains("iptal")) {
                return AutoVoiceCommand.ToggleTrafficLayer(false)
            }
            if (norm.contains("ac") || norm.contains("goster")) {
                return AutoVoiceCommand.ToggleTrafficLayer(true)
            }
        }
        if ((norm.contains("navigasyon") || norm.contains("rota")) &&
            (norm.contains("iptal") || norm.contains("kapat") || norm.contains("bitir") || norm.contains("durdur") || norm.contains("sil"))
        ) {
            return AutoVoiceCommand.CancelNavigation
        }
        if (norm == "eve git" || norm == "ev rotasi" || norm == "eve gotur" || norm == "ev adresine git") {
            return AutoVoiceCommand.NavigateHome
        }
        if (norm == "ise git" || norm == "is rotasi" || norm == "ise gotur" || norm == "is yerine git") {
            return AutoVoiceCommand.NavigateWork
        }
        extractNavigationDestination(norm)?.let { dest ->
            return AutoVoiceCommand.NavigateTo(dest)
        }

        // 2. YouTube Music / YouTube search & launch
        val ytMusicMarkers = listOf(
            "youtube muzik", "youtube music", "yt muzik", "yt music", "muzikten", "youtubemuzik"
        )
        val ytMarkers = listOf("youtube", "yutup", "yt")

        val matchedYtMusic = ytMusicMarkers.firstOrNull { norm.contains(it) }
        if (matchedYtMusic != null) {
            val query = extractQueryAfterMarker(norm, matchedYtMusic)
            return if (query.isNotBlank()) {
                AutoVoiceCommand.SearchYouTubeMusic(query)
            } else {
                AutoVoiceCommand.OpenYouTubeMusic
            }
        }

        val matchedYt = ytMarkers.firstOrNull { Regex("""\b$it\b""").containsMatchIn(norm) }
        if (matchedYt != null) {
            val isMusicHint = norm.contains("muzik") || norm.contains("sarki") || norm.contains("dinle")
            val query = extractQueryAfterMarker(norm, matchedYt)
            return when {
                query.isNotBlank() && isMusicHint -> AutoVoiceCommand.SearchYouTubeMusic(query)
                query.isNotBlank() -> AutoVoiceCommand.SearchYouTube(query)
                isMusicHint -> AutoVoiceCommand.OpenYouTubeMusic
                else -> AutoVoiceCommand.OpenYouTube
            }
        }

        // 3. Speed limit commands
        if (norm.contains("limit") || norm.contains("hiz siniri")) {
            if (norm.contains("kapat") || norm.contains("iptal") || norm.contains("kaldir") || norm.contains("yok")) {
                return AutoVoiceCommand.SetSpeedLimit(0)
            }
            val numberMatch = SPEED_LIMIT_REGEX.find(norm)?.value?.toIntOrNull()
            if (numberMatch != null && numberMatch in 30..200) {
                return AutoVoiceCommand.SetSpeedLimit(numberMatch)
            }
        }

        // 4. Trip controls
        if (norm.contains("surus") || norm.contains("yolculu") || norm.contains("rota") || norm.contains("kayit") || norm.contains("kaydi")) {
            when {
                norm.contains("sifirla") || norm.contains("temizle") -> return AutoVoiceCommand.ResetTrip
                norm.contains("bitir") || norm.contains("durdur") || norm.contains("kapat") -> return AutoVoiceCommand.StopTrip
                norm.contains("baslat") || norm.contains("ac") -> return AutoVoiceCommand.StartTrip
            }
        }

        // 5. Night mode
        if (norm.contains("gece modu") || norm.contains("sinema modu") || norm.contains("karanlik mod")) {
            val turnOff = norm.contains("kapat") || norm.contains("iptal")
            return AutoVoiceCommand.ToggleNightMode(!turnOff)
        }

        // 6. Media stop / resume / step commands
        val hasRadioWord = norm.contains("radyo")
        val hasTvWord = norm.contains("tv") || norm.contains("televizyon") || norm.contains("kanal")

        if (norm.contains("sonraki") || norm.contains("ileri") || norm.contains("siradaki")) {
            return when {
                hasTvWord -> AutoVoiceCommand.StepTvChannel(+1)
                hasRadioWord -> AutoVoiceCommand.StepRadio(+1)
                else -> AutoVoiceCommand.NextMedia
            }
        }
        if (norm.contains("onceki") || norm.contains("geri")) {
            return when {
                hasTvWord -> AutoVoiceCommand.StepTvChannel(-1)
                hasRadioWord -> AutoVoiceCommand.StepRadio(-1)
                else -> AutoVoiceCommand.PreviousMedia
            }
        }
        if (norm.contains("durdur") || norm.contains("duraklat") || norm.contains("sustur") ||
            (norm.contains("kapat") && (hasRadioWord || hasTvWord || norm.contains("muzik") || norm.contains("sarki")))
        ) {
            return if (hasTvWord) AutoVoiceCommand.StopTv else AutoVoiceCommand.StopMedia
        }
        if (norm == "devam et" || norm == "oynat" || norm == "cal" || norm == "radyoyu ac" || norm == "radyo ac") {
            return AutoVoiceCommand.ResumeMedia
        }

        val conversational = isConversationalQuestion(norm)
        val hasActionVerb = norm.split(" ").any {
            it in setOf("ac", "cal", "baslat", "oynat", "dinle", "kapat", "durdur", "duraklat", "sustur", "goster", "gec", "ayarla", "yap", "sifirla", "temizle", "bitir", "iptal")
        }

        // 7. Match specific TV channel (only when not a conversational question or has action verb)
        if (!conversational || hasActionVerb) {
            val bestTv = findBestTvMatch(norm, tvChannels)
            if (bestTv != null) {
                return AutoVoiceCommand.OpenTvChannel(bestTv)
            }

            // 8. Match specific Radio station (e.g. "kral fm aç", "süper fm çal")
            val bestRadio = findBestRadioMatch(norm, radioStations)
            if (bestRadio != null) {
                return AutoVoiceCommand.PlayRadioStation(bestRadio)
            }
        }

        // Conversational / open-ended questions go straight to Gemini AI
        if (conversational && !hasActionVerb) {
            return AutoVoiceCommand.Unknown(raw)
        }

        // 9. Screen navigation commands (require clear intent so questions go to Gemini)
        val wordCount = norm.split(" ").count { it.isNotBlank() }
        return when {
            norm.contains("tam ekran harita") || norm.contains("haritayi buyut") ->
                AutoVoiceCommand.OpenMapFullscreen
            norm.contains("harita") && (hasActionVerb || wordCount <= 2) ->
                AutoVoiceCommand.OpenMapFullscreen
            (norm.contains("spor") || norm.contains("g force") || norm.contains("gforce")) && (hasActionVerb || wordCount <= 2) ->
                AutoVoiceCommand.OpenScreen(AutoDashboardScreen.TAB_SPORT)
            norm.contains("hava") && (
                norm == "hava" ||
                    norm == "hava durumu" ||
                    norm.contains("ekran") ||
                    norm.contains("sayfa") ||
                    (hasActionVerb && !norm.contains("nasil"))
                ) ->
                AutoVoiceCommand.OpenScreen(AutoDashboardScreen.TAB_WEATHER)
            norm.contains("radyo") && (hasActionVerb || wordCount <= 2) ->
                AutoVoiceCommand.OpenScreen(AutoDashboardScreen.TAB_RADIO)
            norm.contains("canli tv") || norm.contains("televizyon") || norm == "tv" || norm == "tv ac" ->
                AutoVoiceCommand.OpenTvGrid
            norm.contains("uygulama") && (hasActionVerb || wordCount <= 2) ->
                AutoVoiceCommand.OpenScreen(AutoDashboardScreen.TAB_APPS)
            (norm.contains("ana ekran") || norm.contains("kokpit") || norm.contains("hiz gosterge") || norm.contains("kadran")) && (hasActionVerb || wordCount <= 2) ->
                AutoVoiceCommand.OpenScreen(AutoDashboardScreen.TAB_SPEED)
            else -> AutoVoiceCommand.Unknown(raw)
        }
    }

    private fun isConversationalQuestion(norm: String): Boolean {
        val tokens = norm.split(" ").filter { it.isNotBlank() }
        if (tokens.isEmpty()) return false
        val questionWords = setOf(
            "nasil", "nasilsin", "nedir", "neden", "niye", "nicin", "nerede", "neresi",
            "kim", "kimdir", "kac", "kacta", "hangi", "hangisi", "mi", "mu", "misin",
            "musun", "miyiz", "muyuz", "midir", "mudur", "sence", "fikra", "saka",
            "sohbet", "merhaba", "selam", "gunaydin", "tesekkur", "tesekkurler", "sagol"
        )
        if (tokens.any { it in questionWords }) return true
        val questionPhrases = listOf(
            "ne zaman", "ne kadar", "ne demek", "ne yapmali", "ne onerirsin", "ne dersin",
            "hakkinda bilgi", "bilgi ver", "anlat", "tavsiye et", "onerir misin",
            "iyi aksamlar", "iyi geceler", "iyi yolculuklar", "naber", "ne haber"
        )
        return questionPhrases.any { norm.contains(it) }
    }

    private fun extractQueryAfterMarker(norm: String, marker: String): String {
        val idx = norm.indexOf(marker)
        val tailClean = if (idx >= 0) {
            norm.substring(idx + marker.length)
                .trim()
                .split(" ")
                .filter { it.isNotBlank() && it !in FILLER_TOKENS }
                .joinToString(" ")
                .trim()
        } else {
            ""
        }
        if (tailClean.isNotBlank()) return tailClean
        // Fallback for query placed BEFORE the marker (e.g. "Tarkan YouTube Müzik'ten çal")
        return norm
            .replace(marker, " ")
            .split(" ")
            .filter { it.isNotBlank() && it !in FILLER_TOKENS }
            .joinToString(" ")
            .trim()
    }

    private fun findBestRadioMatch(norm: String, stations: List<RadioStation>): RadioStation? {
        val cleaned = stripCommandWords(norm)
            .replace("efem", "fm")
            .replace("ef em", "fm")
            .trim()
        if (cleaned.length < 2) return null

        val queryTokens = cleaned.split(" ").filter { it.length >= 2 }
        var best: RadioStation? = null
        var bestScore = 0.0

        for (station in stations) {
            val stNorm = normalizeTurkish(station.name)
            val score = matchScore(cleaned, queryTokens, stNorm)
            if (score > bestScore) {
                bestScore = score
                best = station
            }
        }
        return if (bestScore >= 0.72) best else null
    }

    private fun findBestTvMatch(norm: String, channels: List<TvChannel>): TvChannel? {
        val cleaned = stripCommandWords(norm)
            .replace("sov", "show")
            .replace("teve", "tv")
            .replace("tivi", "tv")
            .trim()
        if (cleaned.length < 2) return null

        val queryTokens = cleaned.split(" ").filter { it.length >= 2 }
        var best: TvChannel? = null
        var bestScore = 0.0

        for (channel in channels) {
            val chNorm = normalizeTurkish(channel.name)
            val score = matchScore(cleaned, queryTokens, chNorm)
            if (score > bestScore) {
                bestScore = score
                best = channel
            }
        }
        return if (bestScore >= 0.74) best else null
    }

    private fun stripCommandWords(norm: String): String {
        return norm.split(" ")
            .filter { it.isNotBlank() && it !in FILLER_TOKENS }
            .joinToString(" ")
            .trim()
    }

    private fun extractNavigationDestination(norm: String): String? {
        // Avoid colliding with screen/app commands
        if (norm.contains("ekran") || norm.contains("ayar") || norm.contains("radyo") ||
            norm.contains("youtube") || norm.contains("muzik") || norm.contains("tv") ||
            norm.contains("hava") || norm.contains("spor") || norm.contains("harita") ||
            norm.contains("uygulama") || norm.contains("ana ekran") || norm.contains("kokpit")
        ) {
            return null
        }
        val patterns = listOf(
            Regex("""^(.+?)\s+(?:git|gotur|rota ciz|rota olustur|rota yap|navigasyon ac|navigasyon baslat|rota)$"""),
            Regex("""^(?:navigasyon|rota ciz|rota olustur|rota)\s+(.+)$""")
        )
        for (regex in patterns) {
            val match = regex.find(norm) ?: continue
            var dest = match.groupValues[1].trim()
            // Strip common Turkish dative suffixes ("kadikoye" -> "kadikoy", "taksime" -> "taksim", "ankaraya" -> "ankara")
            dest = dest
                .replace(Regex("""\b(adresine|yerine|noktasina|tarafina|yonune)\b"""), "")
                .trim()
            val cleaned = dest.split(" ")
                .filter { it.isNotBlank() && it !in setOf("bana", "lutfen", "hemen", "simdi", "beni", "sur", "icin", "olarak", "e", "a", "ye", "ya") }
                .joinToString(" ")
                .trim()
            if (cleaned.length >= 3) {
                return stripTurkishDativeSuffix(cleaned)
            }
        }
        return null
    }

    private fun stripTurkishDativeSuffix(phrase: String): String {
        val tokens = phrase.split(" ").toMutableList()
        if (tokens.isEmpty()) return phrase
        val last = tokens.last()
        tokens[tokens.lastIndex] = when {
            last.length >= 6 && last.endsWith("koye") ->
                last.dropLast(1)
            last.length >= 6 && (last.endsWith("ye") || last.endsWith("ya") || last.endsWith("na") || last.endsWith("ne")) ->
                last.dropLast(2)
            last.length >= 6 && (last.endsWith("e") || last.endsWith("a")) ->
                last.dropLast(1)
            else -> last
        }
        return tokens.joinToString(" ").trim()
    }

    private fun matchScore(query: String, queryTokens: List<String>, candidate: String): Double {
        if (candidate.isBlank() || query.isBlank()) return 0.0
        if (query == candidate) return 1.0
        if (candidate.contains(query) && query.length >= 3) {
            return 0.85 + (query.length.toDouble() / candidate.length.coerceAtLeast(1)).coerceAtMost(0.14)
        }
        if (query.contains(candidate) && candidate.length >= 3) {
            return 0.82
        }
        val candTokens = candidate.split(" ").filter { it.length >= 2 }
        if (candTokens.isEmpty() || queryTokens.isEmpty()) return 0.0
        val overlap = queryTokens.count { qt -> candTokens.any { ct -> ct == qt || ct.startsWith(qt) || qt.startsWith(ct) } }
        if (overlap == 0) return 0.0
        return overlap.toDouble() / maxOf(queryTokens.size, candTokens.size)
    }
}
