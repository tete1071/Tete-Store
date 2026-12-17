package com.example.data.tv

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.tvDataStore by preferencesDataStore(name = "tv_channels_prefs")

class TvChannelRepository(private val context: Context) {

    private val customChannelsKey = stringPreferencesKey("custom_channels_json")

    val builtInChannels: List<TvChannel> = listOf(
        TvChannel(
            id = "trt_haber",
            name = "TRT Haber",
            category = "Haber",
            streamUrl = "https://tv-trthaber.medya.trt.com.tr/master_720.m3u8"
        ),
        TvChannel(
            id = "trt_1",
            name = "TRT 1",
            category = "Genel",
            streamUrl = "https://tv-trt1.medya.trt.com.tr/master_720.m3u8"
        ),
        TvChannel(
            id = "trt_spor",
            name = "TRT Spor",
            category = "Spor",
            streamUrl = "https://tv-trtspor.medya.trt.com.tr/master_720.m3u8"
        ),
        TvChannel(
            id = "trt_belgesel",
            name = "TRT Belgesel",
            category = "Belgesel",
            streamUrl = "https://tv-trtbelgesel.medya.trt.com.tr/master_720.m3u8"
        ),
        TvChannel(
            id = "trt_muzik",
            name = "TRT Müzik",
            category = "Müzik",
            streamUrl = "https://tv-trtmuzik.medya.trt.com.tr/master_720.m3u8"
        ),
        TvChannel(
            id = "trt_world",
            name = "TRT World",
            category = "Uluslararası",
            streamUrl = "https://tv-trtworld.medya.trt.com.tr/master_720.m3u8"
        )
    )

    val channels: Flow<List<TvChannel>> = context.tvDataStore.data.map { prefs ->
        val rawJson = prefs[customChannelsKey].orEmpty()
        val customList = parseCustomChannels(rawJson)
        builtInChannels + customList
    }

    suspend fun addCustomChannel(name: String, category: String, streamUrl: String) {
        val trimmedName = name.trim()
        val trimmedUrl = streamUrl.trim()
        if (trimmedName.isEmpty() || trimmedUrl.isEmpty()) return

        context.tvDataStore.edit { prefs ->
            val current = parseCustomChannels(prefs[customChannelsKey].orEmpty()).toMutableList()
            current.add(
                TvChannel(
                    id = "custom_${System.currentTimeMillis()}",
                    name = trimmedName,
                    category = category.ifBlank { "Özel Yayın" },
                    streamUrl = trimmedUrl,
                    isCustom = true
                )
            )
            prefs[customChannelsKey] = encodeCustomChannels(current)
        }
    }

    suspend fun removeCustomChannel(id: String) {
        context.tvDataStore.edit { prefs ->
            val current = parseCustomChannels(prefs[customChannelsKey].orEmpty())
                .filterNot { it.id == id }
            prefs[customChannelsKey] = encodeCustomChannels(current)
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
            }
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
