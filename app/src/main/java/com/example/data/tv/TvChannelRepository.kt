package com.example.data.tv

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

private val Context.tvDataStore by preferencesDataStore(name = "tv_channels_prefs")

class TvChannelRepository(private val context: Context) {

    private val customChannelsKey = stringPreferencesKey("custom_channels_json")
    private val favoriteChannelsKey = stringSetPreferencesKey("favorite_tv_ids")

    val builtInChannels: List<TvChannel> = listOf(
        // Genel & Ulusal
        TvChannel(
            id = "trt_1",
            name = "TRT 1",
            category = "Genel",
            streamUrl = "https://tv-trt1.medya.trt.com.tr/master.m3u8"
        ),
        TvChannel(
            id = "kanal_d",
            name = "Kanal D",
            category = "Genel",
            streamUrl = "https://demiroren.daioncdn.net/kanald/kanald.m3u8?app=kanald_web&ce=3"
        ),
        TvChannel(
            id = "show_tv",
            name = "Show TV",
            category = "Genel",
            streamUrl = "https://ciner-live.daioncdn.net/showtv/showtv.m3u8"
        ),
        TvChannel(
            id = "star_tv",
            name = "Star TV",
            category = "Genel",
            streamUrl = "https://dogus-live.daioncdn.net/startv/playlist.m3u8"
        ),
        TvChannel(
            id = "tv8",
            name = "TV8",
            category = "Genel",
            streamUrl = "https://tv8.daioncdn.net/tv8/tv8.m3u8"
        ),
        TvChannel(
            id = "trt_turk",
            name = "TRT Türk",
            category = "Genel",
            streamUrl = "https://tv-trtturk.medya.trt.com.tr/master.m3u8"
        ),

        // Haber
        TvChannel(
            id = "trt_haber",
            name = "TRT Haber",
            category = "Haber",
            streamUrl = "https://tv-trthaber.medya.trt.com.tr/master.m3u8"
        ),
        TvChannel(
            id = "ntv",
            name = "NTV",
            category = "Haber",
            streamUrl = "https://dogus-live.daioncdn.net/ntv/playlist.m3u8"
        ),
        TvChannel(
            id = "cnn_turk",
            name = "CNN Türk",
            category = "Haber",
            streamUrl = "https://live.duhnet.tv/S2/HLS_LIVE/cnnturknp/track_4_1000/playlist.m3u8"
        ),
        TvChannel(
            id = "haberturk",
            name = "Habertürk TV",
            category = "Haber",
            streamUrl = "https://ciner-live.daioncdn.net/haberturktv/haberturktv.m3u8"
        ),
        TvChannel(
            id = "halk_tv",
            name = "Halk TV",
            category = "Haber",
            streamUrl = "https://halktv-live.daioncdn.net/halktv/halktv.m3u8"
        ),
        TvChannel(
            id = "a_haber",
            name = "A Haber",
            category = "Haber",
            streamUrl = "https://trkvz-live.ercdn.net/ahaberhd/ahaberhd.m3u8"
        ),
        TvChannel(
            id = "tele1",
            name = "Tele1",
            category = "Haber",
            streamUrl = "https://tele1-live.ercdn.net/tele1/tele1.m3u8"
        ),

        // Spor
        TvChannel(
            id = "trt_spor",
            name = "TRT Spor",
            category = "Spor",
            streamUrl = "https://tv-trtspor.medya.trt.com.tr/master.m3u8"
        ),
        TvChannel(
            id = "trt_spor_yildiz",
            name = "TRT Spor Yıldız",
            category = "Spor",
            streamUrl = "https://tv-trtspor2.medya.trt.com.tr/master.m3u8"
        ),

        // Belgesel, Kültür, Müzik & Çocuk
        TvChannel(
            id = "trt_belgesel",
            name = "TRT Belgesel",
            category = "Belgesel",
            streamUrl = "https://tv-trtbelgesel.medya.trt.com.tr/master.m3u8"
        ),
        TvChannel(
            id = "trt_2",
            name = "TRT 2",
            category = "Kültür",
            streamUrl = "https://tv-trt2.medya.trt.com.tr/master.m3u8"
        ),
        TvChannel(
            id = "trt_muzik",
            name = "TRT Müzik",
            category = "Müzik",
            streamUrl = "https://tv-trtmuzik.medya.trt.com.tr/master.m3u8"
        ),
        TvChannel(
            id = "trt_cocuk",
            name = "TRT Çocuk",
            category = "Çocuk",
            streamUrl = "https://tv-trtcocuk.medya.trt.com.tr/master.m3u8"
        ),
        TvChannel(
            id = "trt_avaz",
            name = "TRT Avaz",
            category = "Uluslararası",
            streamUrl = "https://tv-trtavaz.medya.trt.com.tr/master.m3u8"
        ),
        TvChannel(
            id = "trt_world",
            name = "TRT World",
            category = "Uluslararası",
            streamUrl = "https://tv-trtworld.medya.trt.com.tr/master.m3u8"
        )
    )

    val channels: Flow<List<TvChannel>> = context.tvDataStore.data.map { prefs ->
        val rawJson = prefs[customChannelsKey].orEmpty()
        val favIds = prefs[favoriteChannelsKey].orEmpty()
        val customList = parseCustomChannels(rawJson)
        (builtInChannels + customList)
            .distinctBy { it.id }
            .map { it.copy(isFavorite = it.id in favIds) }
            .sortedByDescending { it.isFavorite }
    }

    suspend fun toggleFavorite(id: String) {
        context.tvDataStore.edit { prefs ->
            val current = prefs[favoriteChannelsKey].orEmpty().toMutableSet()
            if (id in current) current.remove(id) else current.add(id)
            prefs[favoriteChannelsKey] = current
        }
    }

    suspend fun addCustomChannel(name: String, category: String, streamUrl: String) {
        val trimmedName = name.trim()
        val trimmedUrl = streamUrl.trim()
        if (trimmedName.isEmpty() || trimmedUrl.isEmpty()) return

        context.tvDataStore.edit { prefs ->
            val current = parseCustomChannels(prefs[customChannelsKey].orEmpty()).toMutableList()
            current.add(
                TvChannel(
                    id = "custom_${UUID.randomUUID()}",
                    name = trimmedName,
                    category = category.ifBlank { "Özel Yayın" },
                    streamUrl = trimmedUrl,
                    isCustom = true
                )
            )
            prefs[customChannelsKey] = encodeCustomChannels(current)
        }
    }

    suspend fun addCustomChannelsBatch(entries: List<M3uEntry>): M3uBatchResult {
        if (entries.isEmpty()) return M3uBatchResult(addedCount = 0, skippedDuplicates = 0)
        var added = 0
        var skipped = 0

        context.tvDataStore.edit { prefs ->
            val current = parseCustomChannels(prefs[customChannelsKey].orEmpty()).toMutableList()
            val existingUrls = (builtInChannels + current)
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
                    TvChannel(
                        id = "m3u_tv_${UUID.randomUUID()}",
                        name = trimmedName,
                        category = entry.group.trim().ifBlank { "M3U Liste" },
                        streamUrl = trimmedUrl,
                        isCustom = true
                    )
                )
                added++
            }
            if (added > 0) {
                prefs[customChannelsKey] = encodeCustomChannels(current)
            }
        }
        return M3uBatchResult(addedCount = added, skippedDuplicates = skipped)
    }

    suspend fun clearCustomChannels() {
        context.tvDataStore.edit { prefs ->
            val customIds = parseCustomChannels(prefs[customChannelsKey].orEmpty()).map { it.id }.toSet()
            prefs.remove(customChannelsKey)
            if (customIds.isNotEmpty()) {
                val favs = prefs[favoriteChannelsKey].orEmpty().toMutableSet()
                if (favs.removeAll(customIds)) {
                    prefs[favoriteChannelsKey] = favs
                }
            }
        }
    }

    suspend fun removeCustomChannel(id: String) {
        context.tvDataStore.edit { prefs ->
            val current = parseCustomChannels(prefs[customChannelsKey].orEmpty())
                .filterNot { it.id == id }
            prefs[customChannelsKey] = encodeCustomChannels(current)
            val favs = prefs[favoriteChannelsKey].orEmpty().toMutableSet()
            if (favs.remove(id)) {
                prefs[favoriteChannelsKey] = favs
            }
        }
    }

    suspend fun exportBackupJson(): JSONObject {
        val prefs = context.tvDataStore.data.first()
        val customJson = prefs[customChannelsKey].orEmpty()
        val favs = prefs[favoriteChannelsKey].orEmpty()
        return JSONObject().apply {
            put("customChannelsJson", customJson)
            put("favoriteIds", JSONArray(favs.toList()))
        }
    }

    suspend fun restoreBackupJson(obj: JSONObject): Int {
        val customJson = obj.optString("customChannelsJson", "")
        val parsed = parseCustomChannels(customJson)
        val favArray = obj.optJSONArray("favoriteIds")
        val favSet = buildSet {
            if (favArray != null) {
                for (i in 0 until favArray.length()) {
                    favArray.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                }
            }
        }
        context.tvDataStore.edit { prefs ->
            prefs[customChannelsKey] = encodeCustomChannels(parsed)
            prefs[favoriteChannelsKey] = favSet
        }
        return parsed.size
    }

    suspend fun getCustomChannelsOnce(): List<TvChannel> {
        val prefs = context.tvDataStore.data.first()
        return parseCustomChannels(prefs[customChannelsKey].orEmpty())
    }

    suspend fun getFavoriteIdsOnce(): List<String> {
        return context.tvDataStore.data.first()[favoriteChannelsKey].orEmpty().toList().take(200)
    }

    suspend fun replaceCustomAndFavorites(customChannels: List<TvChannel>, favoriteIds: Set<String>) {
        context.tvDataStore.edit { prefs ->
            prefs[customChannelsKey] = encodeCustomChannels(customChannels.distinctBy { it.id })
            prefs[favoriteChannelsKey] = favoriteIds
        }
    }

    private fun parseCustomChannels(json: String): List<TvChannel> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        TvChannel(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            category = obj.optString("category", "Özel Yayın"),
                            streamUrl = obj.getString("streamUrl"),
                            isCustom = true
                        )
                    )
                }
            }.distinctBy { it.id }
        }.getOrDefault(emptyList())
    }

    private fun encodeCustomChannels(list: List<TvChannel>): String {
        val array = JSONArray()
        list.forEach { channel ->
            val obj = JSONObject().apply {
                put("id", channel.id)
                put("name", channel.name)
                put("category", channel.category)
                put("streamUrl", channel.streamUrl)
            }
            array.put(obj)
        }
        return array.toString()
    }
}
