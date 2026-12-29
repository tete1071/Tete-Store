package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.example.data.local.MapTileStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Lightweight, free, zero-API-key memory + disk cache for CARTO Dark Matter & OpenStreetMap tiles.
 * Keeps route/cockpit fallback maps responsive even on flaky connections or inside tunnels.
 */
object OsmTileCache {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val memoryCache = object : LruCache<String, Bitmap>(16 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    private fun cacheKey(style: MapTileStyle, z: Int, x: Int, y: Int): String = "${style.name}_${z}_${x}_${y}"

    fun getCachedBitmap(style: MapTileStyle, z: Int, x: Int, y: Int): Bitmap? {
        return memoryCache.get(cacheKey(style, z, x, y))
    }

    suspend fun loadTile(context: Context, style: MapTileStyle, z: Int, x: Int, y: Int): Bitmap? {
        if (style == MapTileStyle.RADAR) return null
        val maxTile = 1 shl z
        if (y < 0 || y >= maxTile) return null
        val wrappedX = ((x % maxTile) + maxTile) % maxTile
        val key = cacheKey(style, z, wrappedX, y)

        memoryCache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            val cacheDir = File(context.cacheDir, "map_tiles/${style.name.lowercase()}").apply { mkdirs() }
            val diskFile = File(cacheDir, "${z}_${wrappedX}_${y}.png")
            if (diskFile.exists() && diskFile.length() > 100L) {
                BitmapFactory.decodeFile(diskFile.absolutePath)?.let { bmp ->
                    memoryCache.put(key, bmp)
                    return@withContext bmp
                }
            }

            val urls = when (style) {
                MapTileStyle.DARK -> listOf(
                    "https://a.basemaps.cartocdn.com/dark_all/$z/$wrappedX/$y.png",
                    "https://tile.openstreetmap.org/$z/$wrappedX/$y.png"
                )
                MapTileStyle.STANDARD -> listOf(
                    "https://tile.openstreetmap.org/$z/$wrappedX/$y.png",
                    "https://a.basemaps.cartocdn.com/rastertiles/voyager/$z/$wrappedX/$y.png"
                )
                MapTileStyle.RADAR -> emptyList()
            }

            for (url in urls) {
                val bmp = runCatching {
                    val req = Request.Builder()
                        .url(url)
                        .header("User-Agent", "YolDostu/1.0 (Android Navigation App)")
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use null
                        val bytes = resp.body?.bytes() ?: return@use null
                        if (bytes.size < 100) return@use null
                        diskFile.writeBytes(bytes)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    }
                }.getOrNull()
                if (bmp != null) {
                    memoryCache.put(key, bmp)
                    return@withContext bmp
                }
            }
            null
        }
    }
}
