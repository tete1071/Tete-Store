package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.example.data.local.MapTileStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object OsmTileCache {
    private const val RETRY_COOLDOWN_MS = 30_000L
    private const val MAX_DISK_CACHE_BYTES = 100L * 1024L * 1024L

    private val memoryCache = object : LruCache<String, Bitmap>(360) {}
    private val downloadSemaphore = Semaphore(6)
    private val inFlightKeys = ConcurrentHashMap<String, Any>()
    private val failedKeys = ConcurrentHashMap<String, Long>()
    @Volatile
    private var legacyPurged = false
    @Volatile
    private var diskTileCount = 0

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private fun isTemporarilyFailed(key: String): Boolean {
        val failedAt = failedKeys[key] ?: return false
        if (System.currentTimeMillis() - failedAt >= RETRY_COOLDOWN_MS) {
            failedKeys.remove(key)
            return false
        }
        return true
    }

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
        if (isTemporarilyFailed(key)) return null

        return withContext(Dispatchers.IO) {
            if (!legacyPurged) {
                legacyPurged = true
                runCatching { File(context.cacheDir, "osm_tiles").deleteRecursively() }
            }

            val cacheDir = File(context.cacheDir, "osm_tiles_v2")
            val cacheFile = File(cacheDir, "$z/$wrappedX/$y.png")
            if (cacheFile.exists() && cacheFile.length() > 0L) {
                val decoded = runCatching { BitmapFactory.decodeFile(cacheFile.absolutePath) }.getOrNull()
                if (decoded != null) {
                    memoryCache.put(key, decoded)
                    return@withContext decoded
                }
            }

            downloadSemaphore.withPermit {
                memoryCache.get(key)?.takeUnless { it.isRecycled }?.let { return@withPermit it }
                if (isTemporarilyFailed(key)) return@withPermit null
                val lockToken = inFlightKeys.computeIfAbsent(key) { Any() }
                synchronized(lockToken) {
                    memoryCache.get(key)?.takeUnless { it.isRecycled }?.let { return@synchronized it }
                    if (isTemporarilyFailed(key)) return@synchronized null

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
                        failedKeys[key] = System.currentTimeMillis()
                        return@synchronized null
                    }

                    val bmp = runCatching {
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    }.getOrNull() ?: return@synchronized null

                    failedKeys.remove(key)
                    runCatching {
                        cacheFile.parentFile?.mkdirs()
                        cacheFile.writeBytes(bytes)
                        diskTileCount += 1
                        if (diskTileCount % 50 == 0) {
                            trimDiskCacheIfNeeded(cacheDir)
                        }
                    }
                    memoryCache.put(key, bmp)
                    bmp
                }
            }.also {
                inFlightKeys.remove(key)
            }
        }
    }

    private fun trimDiskCacheIfNeeded(cacheDir: File) {
        runCatching {
            val files = cacheDir.walkTopDown().filter { it.isFile }.toList()
            var totalBytes = files.sumOf { it.length() }
            if (totalBytes <= MAX_DISK_CACHE_BYTES) return
            val targetBytes = (MAX_DISK_CACHE_BYTES * 0.75).toLong()
            files.sortedBy { it.lastModified() }.forEach { file ->
                if (totalBytes <= targetBytes) return
                val len = file.length()
                if (file.delete()) {
                    totalBytes -= len
                }
            }
        }
    }
}
