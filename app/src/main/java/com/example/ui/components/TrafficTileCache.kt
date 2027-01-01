package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class TrafficTileStatus(
    val lastHttpCode: Int? = null,
    val authError: Boolean = false,
    val loadedCount: Int = 0
)

/**
 * Loads transparent 256x256 TomTom Traffic Flow PNG raster tiles (`relative0`)
 * that overlay cleanly on top of OpenStreetMap inside RoutePathCanvas with zero
 * OpenGL dependency — completely safe for Android Auto software-rendered surfaces.
 */
object TrafficTileCache {
    private const val TILE_TTL_MS = 120_000L
    private const val RETRY_COOLDOWN_MS = 45_000L

    private data class CachedTile(val bitmap: Bitmap, val fetchedAtMs: Long)

    private val memoryCache = object : LruCache<String, CachedTile>(96) {}
    private val inFlightMutex = Mutex()
    private val failedKeys = ConcurrentHashMap<String, Long>()

    private val _status = MutableStateFlow(TrafficTileStatus())
    val status: StateFlow<TrafficTileStatus> = _status.asStateFlow()

    private val client = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(9, TimeUnit.SECONDS)
        .build()

    private fun keyFor(apiKey: String, z: Int, x: Int, y: Int): String {
        val keyHash = apiKey.trim().hashCode().toUInt().toString(16)
        return "tt_flow/$keyHash/$z/$x/$y"
    }

    private fun isTemporarilyFailed(key: String): Boolean {
        val failedAt = failedKeys[key] ?: return false
        if (System.currentTimeMillis() - failedAt >= RETRY_COOLDOWN_MS) {
            failedKeys.remove(key)
            return false
        }
        return true
    }

    fun getCachedBitmap(apiKey: String, z: Int, x: Int, y: Int): Bitmap? {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) return null
        val key = keyFor(trimmed, z, x, y)
        val entry = memoryCache.get(key) ?: return null
        if (entry.bitmap.isRecycled) return null
        if (System.currentTimeMillis() - entry.fetchedAtMs > TILE_TTL_MS) {
            return null
        }
        return entry.bitmap
    }

    fun clearAuthError() {
        _status.value = _status.value.copy(authError = false, lastHttpCode = null)
        failedKeys.clear()
    }

    fun reportExternalStatus(httpCode: Int) {
        when (httpCode) {
            401, 403 -> _status.value = _status.value.copy(lastHttpCode = httpCode, authError = true)
            in 200..299 -> _status.value = _status.value.copy(
                lastHttpCode = httpCode,
                authError = false,
                loadedCount = _status.value.loadedCount + 1
            )
            else -> _status.value = _status.value.copy(lastHttpCode = httpCode)
        }
    }

    suspend fun loadTile(
        apiKey: String,
        z: Int,
        x: Int,
        y: Int
    ): Bitmap? {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty() || z < 5 || z > 19) return null
        val maxTile = (1 shl z)
        if (y < 0 || y >= maxTile) return null
        val wrappedX = ((x % maxTile) + maxTile) % maxTile
        val key = keyFor(trimmed, z, wrappedX, y)

        getCachedBitmap(trimmed, z, wrappedX, y)?.let { return it }
        if (isTemporarilyFailed(key)) return null

        return withContext(Dispatchers.IO) {
            inFlightMutex.withLock {
                getCachedBitmap(trimmed, z, wrappedX, y)?.let { return@withContext it }
                if (isTemporarilyFailed(key)) return@withContext null

                val url = "https://api.tomtom.com/traffic/map/4/tile/flow/relative0/$z/$wrappedX/$y.png?key=$trimmed&tileSize=256"
                val request = Request.Builder()
                    .url(url)
                    .header("Accept", "image/png")
                    .build()

                val outcome = runCatching {
                    client.newCall(request).execute().use { resp ->
                        val code = resp.code
                        if (code == 401 || code == 403) {
                            _status.value = _status.value.copy(lastHttpCode = code, authError = true)
                            failedKeys[key] = System.currentTimeMillis()
                            return@use null
                        }
                        if (!resp.isSuccessful) {
                            _status.value = _status.value.copy(lastHttpCode = code)
                            failedKeys[key] = System.currentTimeMillis()
                            return@use null
                        }
                        _status.value = _status.value.copy(lastHttpCode = code, authError = false)
                        resp.body?.bytes()
                    }
                }.getOrNull()

                if (outcome == null || outcome.isEmpty()) {
                    failedKeys[key] = System.currentTimeMillis()
                    return@withContext null
                }

                val bmp = runCatching {
                    BitmapFactory.decodeByteArray(outcome, 0, outcome.size)
                }.getOrNull() ?: return@withContext null

                failedKeys.remove(key)
                memoryCache.put(key, CachedTile(bmp, System.currentTimeMillis()))
                _status.value = _status.value.copy(loadedCount = _status.value.loadedCount + 1)
                bmp
            }
        }
    }
}
