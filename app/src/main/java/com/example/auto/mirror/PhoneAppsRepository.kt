package com.example.auto.mirror

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.Locale

data class InstalledAppEntry(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?,
    val isFeatured: Boolean
)

class PhoneAppsRepository(private val context: Context) {

    private val _apps = MutableStateFlow<List<InstalledAppEntry>>(emptyList())
    val apps: StateFlow<List<InstalledAppEntry>> = _apps.asStateFlow()

    suspend fun refreshInstalledApps() {
        val loaded = withContext(Dispatchers.IO) {
            loadLaunchableApps()
        }
        _apps.value = loaded
    }

    fun launchApp(packageName: String): Boolean {
        return runCatching {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
                ?: return false
            launchIntent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            )
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    private fun loadLaunchableApps(): List<InstalledAppEntry> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    mainIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }
        }.getOrDefault(emptyList())

        val ownPackage = context.packageName
        val seen = HashSet<String>()
        val entries = mutableListOf<InstalledAppEntry>()

        for (info in resolveInfos) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == ownPackage || !seen.add(pkg)) continue
            val label = runCatching {
                info.loadLabel(pm).toString().trim()
            }.getOrNull().takeUnless { it.isNullOrBlank() } ?: pkg

            val iconBitmap = runCatching {
                drawableToBitmap(info.loadIcon(pm), 96)?.asImageBitmap()
            }.getOrNull()

            entries.add(
                InstalledAppEntry(
                    packageName = pkg,
                    label = label,
                    icon = iconBitmap,
                    isFeatured = pkg in FEATURED_PACKAGES
                )
            )
        }

        val trLocale = Locale.forLanguageTag("tr-TR")
        return entries.sortedWith(
            compareByDescending<InstalledAppEntry> { it.isFeatured }
                .thenBy {
                    val idx = FEATURED_ORDER.indexOf(it.packageName)
                    if (idx >= 0) idx else Int.MAX_VALUE
                }
                .thenBy { it.label.lowercase(trLocale) }
        )
    }

    private fun drawableToBitmap(drawable: Drawable?, sizePx: Int): Bitmap? {
        if (drawable == null) return null
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            return if (src.width == sizePx && src.height == sizePx) {
                src
            } else {
                Bitmap.createScaledBitmap(src, sizePx, sizePx, true)
            }
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    companion object {
        private val FEATURED_ORDER = listOf(
            "com.google.android.youtube",
            "com.google.android.apps.youtube.music",
            "com.spotify.music",
            "com.google.android.apps.maps",
            "com.waze",
            "ru.yandex.yandexmaps",
            "com.whatsapp",
            "org.telegram.messenger",
            "com.android.chrome"
        )
        private val FEATURED_PACKAGES = FEATURED_ORDER.toSet()
    }
}
