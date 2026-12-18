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
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object OsmTileCache {
    private val memoryCache = object : LruCache<String, Bitmap>(128) {}
    private val inFlightMutex = Mutex()
    private val failedKeys: MutableSet<String> = ConcurrentHashMap.newKeySet()
    @Volatile
    private var legacyPurged = false

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    fun getCachedBitmap(style: MapTileStyle, z: Int, x: Int, y: Int): Bitmap? {
        if (style == MapTileStyle.RADAR) return null
        val key = "osm_v2/$z/$x/$y"
        return memoryCache.get(key)?.takeUnless { it.isRecycled }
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
        val key = "osm_v2/$z/$wrappedX/$y"

        memoryCache.get(key)?.takeUnless { it.isRecycled }?.let { return it }
        if (key in failedKeys) return null

        return withContext(Dispatchers.IO) {
            if (!legacyPurged) {
                legacyPurged = true
                runCatching { File(context.cacheDir, "osm_tiles").deleteRecursively() }
            }

            val cacheFile = File(context.cacheDir, "osm_tiles_v2/$z/$wrappedX/$y.png")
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

                val url = "https://tile.openstreetmap.org/$z/$wrappedX/$y.png"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "YolDostu/1.0 (Android; +https://github.com/tete1071/Tete-Store)")
                    .header("Accept", "image/png,image/*;q=0.9")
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
