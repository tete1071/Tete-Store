package com.example.media

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Lightweight zero-dependency artwork fetcher with bounded LRU cache for Android Auto media glow.
 */
object WebArtworkLoader {

    private val cache = object : LruCache<String, ImageBitmap>(12) {}

    suspend fun load(urlString: String): ImageBitmap? {
        val cleaned = urlString.trim()
        if (!cleaned.startsWith("http")) return null
        cache.get(cleaned)?.let { return it }

        return withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(cleaned).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 4_500
                    readTimeout = 4_500
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "YolDostuAndroid/1.0")
                }
                try {
                    val bytes = conn.inputStream.use { it.readBytes() }
                    if (bytes.isEmpty() || bytes.size > 4_000_000) return@runCatching null
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    var sample = 1
                    val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
                    while (maxDim / sample > 280) {
                        sample *= 2
                    }
                    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                        ?: return@runCatching null
                    bmp.asImageBitmap().also { cache.put(cleaned, it) }
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }
    }
}
