package com.example.data.radio

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.media.M3uBatchResult
import com.example.media.M3uEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.radioDataStore by preferencesDataStore(name = "world_radio_prefs")

class RadioRepository(private val context: Context) {

    private val customRadiosKey = stringPreferencesKey("custom_radios_json")
    private val favoriteRadiosKey = stringSetPreferencesKey("favorite_radio_ids")

    val builtInStations: List<RadioStation> = listOf(
        // Türkiye
        RadioStation(
            id = "trt_fm",
            name = "TRT FM",
            category = CAT_TURKEY,
            country = "Türkiye",
            genre = "Türkçe Pop & Hit",
            streamUrl = "https://radio-trtfm.live.trt.com.tr/master.m3u8"
        ),
        RadioStation(
            id = "powerturk",
            name = "PowerTürk",
            category = CAT_TURKEY,
            country = "Türkiye",
            genre = "Türkçe Pop",
            streamUrl = "https://listen.powerapp.com.tr/powerturk/abr/powerturk/128/playlist.m3u8"
        ),
        RadioStation(
            id = "power_fm",
            name = "Power FM",
            category = CAT_TURKEY,
            country = "Türkiye",
            genre = "Yabancı Hit & Dans",
            streamUrl = "http://powerfm.listenpowerapp.com/powerfm/mpeg/icecast.audio"
        ),
        RadioStation(
            id = "radyo_fenomen",
            name = "Radyo Fenomen",
            category = CAT_TURKEY,
            country = "Türkiye",
            genre = "Pop & Club Hit",
            streamUrl = "https://listen.radyofenomen.com/fenomen/128/icecast.audio"
        ),
        RadioStation(
            id = "fenomen_turk",
            name = "Fenomen Türk",
            category = CAT_TURKEY,
            country = "Türkiye",
            genre = "Türkçe Hit",
            streamUrl = "https://listen.radyofenomen.com/fenomenturk/128/icecast.audio"
        ),
        RadioStation(
            id = "kral_pop",
            name = "Kral Pop",
            category = CAT_TURKEY,
            country = "Türkiye",
            genre = "Türkçe Pop",
            streamUrl = "https://dygedge.radyotvonline.net/kralpop/playlist.m3u8"
        ),
        RadioStation(
            id = "kral_fm",
            name = "Kral FM",
            category = CAT_TURKEY,
            country = "Türkiye",
            genre = "Arabesk & Fantezi",
            streamUrl = "http://46.20.3.204:80/"
        ),
        RadioStation(
            id = "metro_fm",
            name = "Metro FM",
            category = CAT_TURKEY,
            country = "Türkiye",
            genre = "Yabancı Pop",
            streamUrl = "http://27753.live.streamtheworld.com/METRO_FMAAC_SC"
        ),
        RadioStation(
            id = "super_fm",
            name = "Süper FM",
            category = CAT_TURKEY,
            country = "Türkiye",
            genre = "Türkçe Pop & Hit",
            streamUrl = "http://playerservices.streamtheworld.com/api/livestream-redirect/SUPER_FM128AAC.aac"
        ),
        RadioStation(
            id = "joy_turk",
            name = "JoyTürk",
            category = CAT_TURKEY,
            country = "Türkiye",
            genre = "Türkçe Slow",
            streamUrl = "http://playerservices.streamtheworld.com/api/livestream-redirect/JOY_TURK128AAC.aac"
        ),
        RadioStation(
            id = "alem_fm",
            name = "Alem FM",
            category = CAT_TURKEY,
            country = "Türkiye",
            genre = "Türkçe Pop & Sohbet",
            streamUrl = "http://turkmedya.radyotvonline.com/turkmedya/alemfm.stream/playlist.m3u8"
        ),
        RadioStation(
            id = "trt_radyo1",
            name = "TRT Radyo 1",
            category = CAT_TURKEY,
            country = "Türkiye",
            genre = "Haber, Kültür & Sohbet",
            streamUrl = "https://radio-trtradyo1.live.trt.com.tr/master.m3u8"
        ),
        RadioStation(
            id = "trt_radyo_haber",
            name = "TRT Radyo Haber",
            category = CAT_TURKEY,
            country = "Türkiye",
            genre = "24 Saat Haber",
            streamUrl = "https://radio-trtradyohaber.live.trt.com.tr/master.m3u8"
        ),
        RadioStation(
            id = "trt_nagme",
            name = "TRT Nağme",
            category = CAT_TURKEY,
            country = "Türkiye",
            genre = "Türk Sanat Müziği",
            streamUrl = "https://radio-trtnagme.live.trt.com.tr/master.m3u8"
        ),
        RadioStation(
            id = "trt_turku",
            name = "TRT Türkü",
            category = CAT_TURKEY,
            country = "Türkiye",
            genre = "Türk Halk Müziği",
            streamUrl = "https://radio-trtturku.live.trt.com.tr/master.m3u8"
        ),
        RadioStation(
            id = "trt_radyo3",
            name = "TRT Radyo 3",
            category = CAT_TURKEY,
            country = "Türkiye",
            genre = "Klasik, Caz & Dünya",
            streamUrl = "https://radio-trtradyo3.live.trt.com.tr/master.m3u8"
        ),

        // Haber & Kültür
        RadioStation(
            id = "bbc_world",
            name = "BBC World Service",
            category = CAT_NEWS,
            country = "İngiltere",
            genre = "Küresel Haberler",
            streamUrl = "http://stream.live.vc.bbcmedia.co.uk/bbc_world_service"
        ),
        RadioStation(
            id = "npr_live",
            name = "NPR Live",
            category = CAT_NEWS,
            country = "ABD",
            genre = "Haber & Belgesel",
            streamUrl = "https://npr-ice.streamguys1.com/live.mp3"
        ),
        RadioStation(
            id = "france_inter",
            name = "France Inter",
            category = CAT_NEWS,
            country = "Fransa",
            genre = "Haber & Kültür",
            streamUrl = "https://stream.radiofrance.fr/franceinter/franceinter_hifi.m3u8"
        ),
        RadioStation(
            id = "france_info",
            name = "France Info",
            category = CAT_NEWS,
            country = "Fransa",
            genre = "Canlı Haber",
            streamUrl = "https://stream.radiofrance.fr/franceinfo/franceinfo_hifi.m3u8"
        ),
        RadioStation(
            id = "france_culture",
            name = "France Culture",
            category = CAT_NEWS,
            country = "Fransa",
            genre = "Kültür, Tarih & Sanat",
            streamUrl = "https://stream.radiofrance.fr/franceculture/franceculture_hifi.m3u8"
        ),

        // Caz & Blues
        RadioStation(
            id = "swiss_jazz",
            name = "Radio Swiss Jazz",
            category = CAT_JAZZ,
            country = "İsviçre",
            genre = "Caz, Soul & Blues",
            streamUrl = "https://stream.srg-ssr.ch/srgssr/rsj/mp3/128"
        ),
        RadioStation(
            id = "jazz24",
            name = "Jazz24",
            category = CAT_JAZZ,
            country = "ABD",
            genre = "24 Saat Caz",
            streamUrl = "https://knkx-live-a.edge.audiocdn.com/6285_128k"
        ),
        RadioStation(
            id = "fip_jazz",
            name = "FIP Jazz",
            category = CAT_JAZZ,
            country = "Fransa",
            genre = "Modern & Klasik Caz",
            streamUrl = "https://stream.radiofrance.fr/fipjazz/fipjazz_hifi.m3u8"
        ),
        RadioStation(
            id = "soma_sonic",
            name = "SomaFM Sonic Universe",
            category = CAT_JAZZ,
            country = "ABD",
            genre = "Nu-Jazz & Avant-Garde",
            streamUrl = "http://ice.somafm.com/sonicuniverse"
        ),

        // Chill & Elektronik
        RadioStation(
            id = "fip_radio",
            name = "FIP Radio",
            category = CAT_CHILL,
            country = "Fransa",
            genre = "Eklektik & Lounge",
            streamUrl = "https://stream.radiofrance.fr/fip/fip_hifi.m3u8"
        ),
        RadioStation(
            id = "fip_electro",
            name = "FIP Electro",
            category = CAT_CHILL,
            country = "Fransa",
            genre = "Elektronik & Deep",
            streamUrl = "https://stream.radiofrance.fr/fipelectro/fipelectro_hifi.m3u8"
        ),
        RadioStation(
            id = "soma_groove",
            name = "SomaFM Groove Salad",
            category = CAT_CHILL,
            country = "ABD",
            genre = "Ambient & Downtempo",
            streamUrl = "http://ice.somafm.com/groovesalad"
        ),
        RadioStation(
            id = "soma_lush",
            name = "SomaFM Lush",
            category = CAT_CHILL,
            country = "ABD",
            genre = "Dream Pop & Chill",
            streamUrl = "http://ice.somafm.com/lush"
        ),
        RadioStation(
            id = "soma_beatblender",
            name = "SomaFM Beat Blender",
            category = CAT_CHILL,
            country = "ABD",
            genre = "Deep House & Chill",
            streamUrl = "http://ice.somafm.com/beatblender"
        ),
        RadioStation(
            id = "rp_mellow",
            name = "Radio Paradise Mellow",
            category = CAT_CHILL,
            country = "ABD",
            genre = "Sakin & Akustik",
            streamUrl = "http://stream.radioparadise.com/mellow-aac-320"
        ),

        // Rock & Alternatif
        RadioStation(
            id = "kexp_seattle",
            name = "KEXP 90.3 FM",
            category = CAT_ROCK,
            country = "ABD",
            genre = "Bağımsız & Alternatif",
            streamUrl = "https://kexp-mp3-128.streamguys1.com/kexp128.mp3"
        ),
        RadioStation(
            id = "rp_main",
            name = "Radio Paradise Main",
            category = CAT_ROCK,
            country = "ABD",
            genre = "Eklektik Rock & Indie",
            streamUrl = "http://stream.radioparadise.com/mp3-192"
        ),
        RadioStation(
            id = "rp_rock",
            name = "Radio Paradise Rock",
            category = CAT_ROCK,
            country = "ABD",
            genre = "Klasik & Modern Rock",
            streamUrl = "http://stream.radioparadise.com/rock-mp3-320"
        ),
        RadioStation(
            id = "fip_rock",
            name = "FIP Rock",
            category = CAT_ROCK,
            country = "Fransa",
            genre = "Alternatif & Klasik Rock",
            streamUrl = "https://stream.radiofrance.fr/fiprock/fiprock_hifi.m3u8"
        ),
        RadioStation(
            id = "soma_defcon",
            name = "SomaFM DEF CON",
            category = CAT_ROCK,
            country = "ABD",
            genre = "Elektronik & Synth",
            streamUrl = "http://ice.somafm.com/defcon"
        ),

        // Klasik Müzik
        RadioStation(
            id = "swiss_classic",
            name = "Radio Swiss Classic",
            category = CAT_CLASSICAL,
            country = "İsviçre",
            genre = "Klasik & Senfoni",
            streamUrl = "https://stream.srg-ssr.ch/srgssr/rsc_de/mp3/128"
        ),
        RadioStation(
            id = "france_musique",
            name = "France Musique",
            category = CAT_CLASSICAL,
            country = "Fransa",
            genre = "Senfoni & Konser",
            streamUrl = "https://stream.radiofrance.fr/francemusique/francemusique_hifi.m3u8"
        ),
        RadioStation(
            id = "wrti_classical",
            name = "WRTI Classical",
            category = CAT_CLASSICAL,
            country = "ABD",
            genre = "Oda Müziği & Orkestra",
            streamUrl = "https://wrti-live.streamguys1.com/classical-mp3"
        ),
        RadioStation(
            id = "your_classical",
            name = "YourClassical",
            category = CAT_CLASSICAL,
            country = "ABD",
            genre = "Klasik Seçkiler",
            streamUrl = "https://ycradio.stream.publicradio.org/ycradio.aac"
        ),

        // Pop & Dünya
        RadioStation(
            id = "swiss_pop",
            name = "Radio Swiss Pop",
            category = CAT_POP,
            country = "İsviçre",
            genre = "Uluslararası Pop",
            streamUrl = "https://stream.srg-ssr.ch/srgssr/rsp/mp3/128"
        ),
        RadioStation(
            id = "fip_pop",
            name = "FIP Pop",
            category = CAT_POP,
            country = "Fransa",
            genre = "Dünya Pop & Indie",
            streamUrl = "https://stream.radiofrance.fr/fippop/fippop_hifi.m3u8"
        ),
        RadioStation(
            id = "radiofrance_mouv",
            name = "Mouv'",
            category = CAT_POP,
            country = "Fransa",
            genre = "Hip-Hop, R&B & Pop",
            streamUrl = "https://stream.radiofrance.fr/mouv/mouv_hifi.m3u8"
        ),

        // İngiltere (BBC)
        RadioStation(
            id = "bbc_radio1",
            name = "BBC Radio 1",
            category = CAT_POP,
            country = "İngiltere",
            genre = "Pop & Güncel Hit",
            streamUrl = "http://stream.live.vc.bbcmedia.co.uk/bbc_radio_one"
        ),
        RadioStation(
            id = "bbc_radio2",
            name = "BBC Radio 2",
            category = CAT_POP,
            country = "İngiltere",
            genre = "Klasik Pop & Sohbet",
            streamUrl = "http://stream.live.vc.bbcmedia.co.uk/bbc_radio_two"
        ),
        RadioStation(
            id = "bbc_radio4",
            name = "BBC Radio 4",
            category = CAT_NEWS,
            country = "İngiltere",
            genre = "Haber, Kültür & Belgesel",
            streamUrl = "http://stream.live.vc.bbcmedia.co.uk/bbc_radio_fourfm"
        ),
        RadioStation(
            id = "bbc_6music",
            name = "BBC Radio 6 Music",
            category = CAT_ROCK,
            country = "İngiltere",
            genre = "Alternatif & Indie",
            streamUrl = "http://stream.live.vc.bbcmedia.co.uk/bbc_6music"
        ),

        // Almanya
        RadioStation(
            id = "dlf_main",
            name = "Deutschlandfunk",
            category = CAT_NEWS,
            country = "Almanya",
            genre = "Ulusal Haber & Analiz",
            streamUrl = "https://st01.sslstream.dlf.de/dlf/01/128/mp3/stream.mp3"
        ),
        RadioStation(
            id = "dlf_kultur",
            name = "Deutschlandfunk Kultur",
            category = CAT_CLASSICAL,
            country = "Almanya",
            genre = "Kültür, Sanat & Klasik",
            streamUrl = "https://st02.sslstream.dlf.de/dlf/02/128/mp3/stream.mp3"
        ),
        RadioStation(
            id = "dlf_nova",
            name = "Deutschlandfunk Nova",
            category = CAT_CHILL,
            country = "Almanya",
            genre = "Modern Pop & Elektronik",
            streamUrl = "https://st03.sslstream.dlf.de/dlf/03/128/mp3/stream.mp3"
        ),
        RadioStation(
            id = "swr3",
            name = "SWR3",
            category = CAT_POP,
            country = "Almanya",
            genre = "Pop & Hit Müzik",
            streamUrl = "https://liveradio.swr.de/sw282p3/swr3/play.mp3"
        ),

        // İtalya
        RadioStation(
            id = "rai_radio1",
            name = "Rai Radio 1",
            category = CAT_NEWS,
            country = "İtalya",
            genre = "Haber, Spor & Sohbet",
            streamUrl = "https://icestreaming.rai.it/1.mp3"
        ),
        RadioStation(
            id = "rai_radio2",
            name = "Rai Radio 2",
            category = CAT_POP,
            country = "İtalya",
            genre = "İtalyan Pop & Eğlence",
            streamUrl = "https://icestreaming.rai.it/2.mp3"
        ),
        RadioStation(
            id = "rai_radio3",
            name = "Rai Radio 3",
            category = CAT_CLASSICAL,
            country = "İtalya",
            genre = "Klasik Müzik & Kültür",
            streamUrl = "https://icestreaming.rai.it/3.mp3"
        ),

        // İspanya
        RadioStation(
            id = "rne_nacional",
            name = "RNE Radio Nacional",
            category = CAT_NEWS,
            country = "İspanya",
            genre = "Ulusal Haber & Kültür",
            streamUrl = "http://195.55.74.205/rtve/rtve-rne.mp3"
        ),
        RadioStation(
            id = "rne_clasica",
            name = "RNE Radio Clásica",
            category = CAT_CLASSICAL,
            country = "İspanya",
            genre = "Klasik & Senfoni",
            streamUrl = "http://195.55.74.205/rtve/rtve-radioclasica.mp3"
        ),
        RadioStation(
            id = "rne_radio3",
            name = "RNE Radio 3",
            category = CAT_ROCK,
            country = "İspanya",
            genre = "Alternatif, Indie & Elektronik",
            streamUrl = "http://195.10.10.222/rtve/rtve-radio3.mp3"
        ),

        // Hollanda
        RadioStation(
            id = "npo_radio1",
            name = "NPO Radio 1",
            category = CAT_NEWS,
            country = "Hollanda",
            genre = "Haber & Güncel",
            streamUrl = "https://icecast.omroep.nl/radio1-bb-mp3"
        ),
        RadioStation(
            id = "npo_radio2",
            name = "NPO Radio 2",
            category = CAT_POP,
            country = "Hollanda",
            genre = "Pop & Klasik Hit",
            streamUrl = "https://icecast.omroep.nl/radio2-bb-mp3"
        ),

        // Avusturya
        RadioStation(
            id = "orf_oe3",
            name = "Hitradio Ö3",
            category = CAT_POP,
            country = "Avusturya",
            genre = "Pop & Top 40",
            streamUrl = "http://mp3stream7.apasf.apa.at:8000/;stream.mp3"
        ),

        // İsveç
        RadioStation(
            id = "sr_p3",
            name = "Sveriges Radio P3",
            category = CAT_POP,
            country = "İsveç",
            genre = "Pop, Indie & Hip-Hop",
            streamUrl = "https://live1.sr.se/p3-aac-128"
        ),

        // Japonya
        RadioStation(
            id = "nhk_fm",
            name = "NHK-FM Tokyo",
            category = CAT_CLASSICAL,
            country = "Japonya",
            genre = "Klasik, Caz & J-Music",
            streamUrl = "https://nhkradioakfm-i.akamaihd.net/hls/live/512290/1-fm/1-fm-01.m3u8"
        ),
        RadioStation(
            id = "nhk_r1",
            name = "NHK Radio 1",
            category = CAT_NEWS,
            country = "Japonya",
            genre = "Haber & Kültür",
            streamUrl = "https://nhkradioakr1-i.akamaihd.net/hls/live/511633/1-r1/1-r1-01.m3u8"
        ),

        // Kanada
        RadioStation(
            id = "cbc_music",
            name = "CBC Music",
            category = CAT_POP,
            country = "Kanada",
            genre = "Indie, Pop & Caz",
            streamUrl = "https://cbcliveradio2-lh.akamaihd.net/i/CBCR2_HFX@382379/master.m3u8"
        )
    )

    val stations: Flow<List<RadioStation>> = context.radioDataStore.data.map { prefs ->
        val rawJson = prefs[customRadiosKey].orEmpty()
        val favIds = prefs[favoriteRadiosKey].orEmpty()
        val customList = parseCustomStations(rawJson)
        (builtInStations + customList)
            .distinctBy { it.id }
            .map { it.copy(isFavorite = it.id in favIds) }
            .sortedByDescending { it.isFavorite }
    }

    suspend fun toggleFavorite(id: String) {
        context.radioDataStore.edit { prefs ->
            val current = prefs[favoriteRadiosKey].orEmpty().toMutableSet()
            if (id in current) current.remove(id) else current.add(id)
            prefs[favoriteRadiosKey] = current
        }
    }

    suspend fun addCustomStation(
        name: String,
        category: String,
        country: String,
        streamUrl: String
    ) {
        val trimmedName = name.trim()
        val trimmedUrl = streamUrl.trim()
        if (trimmedName.isEmpty() || trimmedUrl.isEmpty()) return

        context.radioDataStore.edit { prefs ->
            val current = parseCustomStations(prefs[customRadiosKey].orEmpty()).toMutableList()
            current.add(
                RadioStation(
                    id = "radio_custom_${UUID.randomUUID()}",
                    name = trimmedName,
                    category = category.trim().ifBlank { CAT_CUSTOM },
                    country = country.trim().ifBlank { "Özel" },
                    genre = "Özel Radyo",
                    streamUrl = trimmedUrl,
                    isCustom = true
                )
            )
            prefs[customRadiosKey] = encodeCustomStations(current)
        }
    }

    suspend fun addCustomStationsBatch(entries: List<M3uEntry>): M3uBatchResult {
        if (entries.isEmpty()) return M3uBatchResult(addedCount = 0, skippedDuplicates = 0)
        var added = 0
        var skipped = 0

        context.radioDataStore.edit { prefs ->
            val current = parseCustomStations(prefs[customRadiosKey].orEmpty()).toMutableList()
            val existingUrls = (builtInStations + current)
                .map { it.streamUrl.trim().lowercase() }
                .toMutableSet()

            entries.forEach { entry ->
                val trimmedUrl = entry.url.trim()
                val trimmedName = entry.name.trim()
                val key = trimmedUrl.lowercase()
                if (trimmedUrl.isEmpty() || trimmedName.isEmpty()) return@forEach
                if (!existingUrls.add(key)) {
                    skipped++
                    return@forEach
                }
                current.add(
                    RadioStation(
                        id = "m3u_radio_${UUID.randomUUID()}",
                        name = trimmedName,
                        category = entry.group.trim().ifBlank { CAT_CUSTOM },
                        country = entry.country.trim().ifBlank { "M3U Liste" },
                        genre = "M3U / FM",
                        streamUrl = trimmedUrl,
                        isCustom = true
                    )
                )
                added++
            }
            if (added > 0) {
                prefs[customRadiosKey] = encodeCustomStations(current)
            }
        }
        return M3uBatchResult(addedCount = added, skippedDuplicates = skipped)
    }

    suspend fun clearCustomStations() {
        context.radioDataStore.edit { prefs ->
            val customIds = parseCustomStations(prefs[customRadiosKey].orEmpty()).map { it.id }.toSet()
            prefs.remove(customRadiosKey)
            if (customIds.isNotEmpty()) {
                val favs = prefs[favoriteRadiosKey].orEmpty().toMutableSet()
                if (favs.removeAll(customIds)) {
                    prefs[favoriteRadiosKey] = favs
                }
            }
        }
    }

    suspend fun removeCustomStation(id: String) {
        context.radioDataStore.edit { prefs ->
            val current = parseCustomStations(prefs[customRadiosKey].orEmpty())
                .filterNot { it.id == id }
            prefs[customRadiosKey] = encodeCustomStations(current)
            val favs = prefs[favoriteRadiosKey].orEmpty().toMutableSet()
            if (favs.remove(id)) {
                prefs[favoriteRadiosKey] = favs
            }
        }
    }

    suspend fun exportBackupJson(): JSONObject {
        val prefs = context.radioDataStore.data.first()
        val customJson = prefs[customRadiosKey].orEmpty()
        val favs = prefs[favoriteRadiosKey].orEmpty()
        return JSONObject().apply {
            put("customRadiosJson", customJson)
            put("favoriteIds", JSONArray(favs.toList()))
        }
    }

    suspend fun restoreBackupJson(obj: JSONObject): Int {
        val customJson = obj.optString("customRadiosJson", "")
        val parsed = parseCustomStations(customJson)
        val favArray = obj.optJSONArray("favoriteIds")
        val favSet = buildSet {
            if (favArray != null) {
                for (i in 0 until favArray.length()) {
                    favArray.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                }
            }
        }
        context.radioDataStore.edit { prefs ->
            prefs[customRadiosKey] = encodeCustomStations(parsed)
            prefs[favoriteRadiosKey] = favSet
        }
        return parsed.size
    }

    suspend fun getCustomStationsOnce(): List<RadioStation> {
        val prefs = context.radioDataStore.data.first()
        return parseCustomStations(prefs[customRadiosKey].orEmpty())
    }

    suspend fun getFavoriteIdsOnce(): List<String> {
        return context.radioDataStore.data.first()[favoriteRadiosKey].orEmpty().toList().take(200)
    }

    suspend fun replaceCustomAndFavorites(customStations: List<RadioStation>, favoriteIds: Set<String>) {
        context.radioDataStore.edit { prefs ->
            prefs[customRadiosKey] = encodeCustomStations(customStations.distinctBy { it.id })
            prefs[favoriteRadiosKey] = favoriteIds
        }
    }

    private fun parseCustomStations(json: String): List<RadioStation> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        RadioStation(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            category = obj.optString("category", CAT_CUSTOM),
                            country = obj.optString("country", "Özel"),
                            genre = obj.optString("genre", "Özel Radyo"),
                            streamUrl = obj.getString("streamUrl"),
                            isCustom = true
                        )
                    )
                }
            }.distinctBy { it.id }
        }.getOrDefault(emptyList())
    }

    private fun encodeCustomStations(list: List<RadioStation>): String {
        val array = JSONArray()
        list.forEach { station ->
            val obj = JSONObject().apply {
                put("id", station.id)
                put("name", station.name)
                put("category", station.category)
                put("country", station.country)
                put("genre", station.genre)
                put("streamUrl", station.streamUrl)
            }
            array.put(obj)
        }
        return array.toString()
    }

    companion object {
        const val CAT_TURKEY = "Türkiye"
        const val CAT_NEWS = "Haber & Kültür"
        const val CAT_JAZZ = "Caz & Blues"
        const val CAT_CHILL = "Chill & Elektronik"
        const val CAT_ROCK = "Rock & Alternatif"
        const val CAT_CLASSICAL = "Klasik Müzik"
        const val CAT_POP = "Pop & Dünya"
        const val CAT_CUSTOM = "Özel İstasyonlar"

        val orderedCategories: List<String> = listOf(
            CAT_TURKEY,
            CAT_NEWS,
            CAT_JAZZ,
            CAT_CHILL,
            CAT_ROCK,
            CAT_CLASSICAL,
            CAT_POP,
            CAT_CUSTOM
        )
    }
}
