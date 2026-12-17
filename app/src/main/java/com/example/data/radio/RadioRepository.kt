package com.example.data.radio

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.radioDataStore by preferencesDataStore(name = "world_radio_prefs")

class RadioRepository(private val context: Context) {

    private val customRadiosKey = stringPreferencesKey("custom_radios_json")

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
            id = "trt_radyo1",
            name = "TRT Radyo 1",
            category = CAT_TURKEY,
            country = "Türkiye",
            genre = "Haber, Kültür & Sohbet",
            streamUrl = "https://radio-trtradyo1.live.trt.com.tr/master.m3u8"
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
        )
    )

    val stations: Flow<List<RadioStation>> = context.radioDataStore.data.map { prefs ->
        val rawJson = prefs[customRadiosKey].orEmpty()
        val customList = parseCustomStations(rawJson)
        builtInStations + customList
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
                    id = "radio_custom_${System.currentTimeMillis()}",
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

    suspend fun removeCustomStation(id: String) {
        context.radioDataStore.edit { prefs ->
            val current = parseCustomStations(prefs[customRadiosKey].orEmpty())
                .filterNot { it.id == id }
            prefs[customRadiosKey] = encodeCustomStations(current)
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
            }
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
