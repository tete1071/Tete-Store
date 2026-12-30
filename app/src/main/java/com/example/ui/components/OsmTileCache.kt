package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import android.util.LruCache
import com.example.data.local.MapTileStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 100% free, zero-API-key memory + disk cache for OpenStreetMap standard tiles.
 * Dark mode is styled locally via a GPU ColorMatrix filter so no paid tile provider is needed.
 */
object OsmTileCache {

    private const val TAG = "OsmTileCache"
    private const val USER_AGENT = "YolDostu/1.0 (com.aistudio.applet.tgskwu; Android Auto navigation)"

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val memoryCache = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    private val legacyCleaned = AtomicBoolean(false)

    private fun cacheKey(z: Int, x: Int, y: Int): String = "osm_${z}_${x}_${y}"

    fun getCachedBitmap(style: MapTileStyle, z: Int, x: Int, y: Int): Bitmap? {
        if (style == MapTileStyle.RADAR) return null
        val maxTile = 1 shl z
        if (y < 0 || y >= maxTile) return null
        val wrappedX = ((x % maxTile) + maxTile) % maxTile
        return memoryCache.get(cacheKey(z, wrappedX, y))
    }

    suspend fun loadTile(context: Context, style: MapTileStyle, z: Int, x: Int, y: Int): Bitmap? {
        if (style == MapTileStyle.RADAR) return null
        val maxTile = 1 shl z
        if (y < 0 || y >= maxTile) return null
        val wrappedX = ((x % maxTile) + maxTile) % maxTile
        val key = cacheKey(z, wrappedX, y)

        memoryCache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            // Wipe legacy CARTO cache folder once so "API KEY REQUIRED" tiles never persist on device.
            if (legacyCleaned.compareAndSet(false, true)) {
                runCatching {
                    val oldDir = File(context.cacheDir, "map_tiles")
                    if (oldDir.exists()) oldDir.deleteRecursively()
                }
            }

            val cacheDir = File(context.cacheDir, "map_tiles_v2/osm").apply { mkdirs() }
            val diskFile = File(cacheDir, "${z}_${wrappedX}_${y}.png")
            if (diskFile.exists() && diskFile.length() > 120L) {
                BitmapFactory.decodeFile(diskFile.absolutePath)?.let { bmp ->
                    memoryCache.put(key, bmp)
                    return@withContext bmp
                }
            }

            val urls = listOf(
                "https://tile.openstreetmap.org/$z/$wrappedX/$y.png",
                "https://tile.openstreetmap.de/$z/$wrappedX/$y.png",
                "https://a.tile.openstreetmap.fr/hot/$z/$wrappedX/$y.png"
            )

            for (url in urls) {
                val bmp = runCatching {
                    val req = Request.Builder()
                        .url(url)
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "image/png,image/*;q=0.9")
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            Log.w(TAG, "Tile HTTP ${resp.code} for $url")
                            return@use null
                        }
                        val bytes = resp.body?.bytes() ?: return@use null
                        if (bytes.size < 120) return@use null
                        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@use null
                        runCatching { diskFile.writeBytes(bytes) }
                        decoded
                    }
                }.onFailure { err ->
                    Log.w(TAG, "Tile fetch failed for $url: ${err.message}")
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
