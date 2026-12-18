package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.example.data.local.MapTileStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

object OsmTileCache {
    private val memoryCache = object : LruCache<String, Bitmap>(110) {}
    private val inFlightMutex = Mutex()
    private val failedKeys = mutableSetOf<String>()

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    fun getCachedBitmap(style: MapTileStyle, z: Int, x: Int, y: Int): Bitmap? {
        if (style == MapTileStyle.RADAR) return null
        val key = "${style.name}/$z/$x/$y"
        return memoryCache.get(key)
    }

    suspend fun loadTile(
        context: Context,
        style: MapTileStyle,
        z: Int,
        x: Int,
        y: Int
    ): Bitmap? {
        if (style == MapTileStyle.RADAR) return null
        val maxTile = (1 shl z)
        if (y < 0 || y >= maxTile) return null
        val wrappedX = ((x % maxTile) + maxTile) % maxTile
        val key = "${style.name}/$z/$wrappedX/$y"

        memoryCache.get(key)?.let { return it }
        if (key in failedKeys) return null

        return withContext(Dispatchers.IO) {
            val cacheFile = File(context.cacheDir, "osm_tiles/$key.png")
            if (cacheFile.exists() && cacheFile.length() > 0L) {
                val decoded = runCatching { BitmapFactory.decodeFile(cacheFile.absolutePath) }.getOrNull()
                if (decoded != null) {
                    memoryCache.put(key, decoded)
                    return@withContext decoded
                }
            }

            inFlightMutex.withLock {
                memoryCache.get(key)?.let { return@withContext it }
                if (key in failedKeys) return@withContext null

                val url = when (style) {
                    MapTileStyle.DARK -> "https://basemaps.cartocdn.com/dark_all/$z/$wrappedX/$y.png"
                    MapTileStyle.STANDARD -> "https://tile.openstreetmap.org/$z/$wrappedX/$y.png"
                    MapTileStyle.RADAR -> return@withContext null
                }

                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "YolDostu/1.0 (Android Driving Companion)")
                    .build()

                val bytes = runCatching {
                    client.newCall(request).execute().use { resp ->
                        if (!resp.isSuccessful) return@use null
                        resp.body?.bytes()
                    }
                }.getOrNull()

                if (bytes == null || bytes.isEmpty()) {
                    failedKeys.add(key)
                    return@withContext null
                }

                val bmp = runCatching {
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }.getOrNull() ?: return@withContext null

                runCatching {
                    cacheFile.parentFile?.mkdirs()
                    cacheFile.writeBytes(bytes)
                }
                memoryCache.put(key, bmp)
                bmp
            }
        }
    }
}
