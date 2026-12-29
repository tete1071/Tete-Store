package com.example.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ReleaseUpdateInfo(
    val latestVersion: String,
    val title: String,
    val notes: String,
    val downloadUrl: String,
    val isApkAsset: Boolean
)

sealed interface AppUpdateUiState {
    data object Idle : AppUpdateUiState
    data object Checking : AppUpdateUiState
    data class UpToDate(val currentVersion: String) : AppUpdateUiState
    data class UpdateAvailable(val info: ReleaseUpdateInfo) : AppUpdateUiState
    data class Error(val message: String) : AppUpdateUiState
}

object AppUpdateChecker {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    fun normalizeRepo(raw: String): String {
        return raw.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removeSuffix("/")
            .removeSuffix(".git")
    }

    suspend fun checkLatestGitHubRelease(
        rawRepo: String,
        currentVersionName: String
    ): AppUpdateUiState = withContext(Dispatchers.IO) {
        val repo = normalizeRepo(rawRepo)
        if (!repo.matches(Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$"))) {
            return@withContext AppUpdateUiState.Error(
                "Geçerli bir GitHub depo adı girin (ör. kullanici/YolDostu)."
            )
        }

        runCatching {
            val request = Request.Builder()
                .url("https://api.github.com/repos/$repo/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "YolDostu-Android")
                .build()

            client.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    return@withContext AppUpdateUiState.Error(
                        "Bu depoda henüz yayınlanmış bir Release bulunamadı. GitHub → Releases bölümünden APK yayınlayabilirsiniz."
                    )
                }
                if (!response.isSuccessful) {
                    return@withContext AppUpdateUiState.Error(
                        "Güncelleme kontrol edilemedi (HTTP ${response.code})."
                    )
                }
                val bodyStr = response.body?.string().orEmpty()
                val json = JSONObject(bodyStr)
                val tag = json.optString("tag_name").trim().ifBlank { json.optString("name").trim() }
                val cleanRemote = tag.removePrefix("v").removePrefix("V")
                val title = json.optString("name").trim().ifBlank { "Sürüm $tag" }
                val notes = json.optString("body").trim().take(280)
                val htmlUrl = json.optString("html_url").trim()

                var apkUrl: String? = null
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = asset.optString("browser_download_url").takeIf { it.startsWith("https://") }
                            if (apkUrl != null) break
                        }
                    }
                }

                val targetUrl = apkUrl ?: htmlUrl
                if (targetUrl.isBlank()) {
                    return@withContext AppUpdateUiState.Error("Yayın bağlantısı bulunamadı.")
                }

                if (isNewerVersion(cleanRemote, currentVersionName)) {
                    AppUpdateUiState.UpdateAvailable(
                        ReleaseUpdateInfo(
                            latestVersion = cleanRemote.ifBlank { tag },
                            title = title,
                            notes = notes,
                            downloadUrl = targetUrl,
                            isApkAsset = apkUrl != null
                        )
                    )
                } else {
                    AppUpdateUiState.UpToDate(currentVersionName)
                }
            }
        }.getOrElse {
            AppUpdateUiState.Error("İnternet bağlantısı veya GitHub erişimi kontrol edin.")
        }
    }

    private const val PREFS_NAME = "yoldostu_update_prefs"
    private const val KEY_LAST_CHECK_MS = "last_auto_check_ms"
    private const val KEY_LAST_NOTIFIED_VERSION = "last_notified_version"
    private const val AUTO_CHECK_INTERVAL_MS = 30 * 60 * 1000L
    private const val NOTIFICATION_CHANNEL_ID = "yoldostu_app_updates"
    private const val NOTIFICATION_ID = 9401

    fun isInstalledFromPlayStore(context: Context): Boolean {
        return runCatching {
            val pm = context.packageManager
            val pkg = context.packageName
            val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(pkg).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(pkg)
            }
            installer == "com.android.vending"
        }.getOrDefault(false)
    }

    fun shouldRunAutoCheck(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (isInstalledFromPlayStore(context)) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val last = prefs.getLong(KEY_LAST_CHECK_MS, 0L)
        return nowMs - last >= AUTO_CHECK_INTERVAL_MS
    }

    fun markAutoCheckRan(context: Context, nowMs: Long = System.currentTimeMillis()) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_CHECK_MS, nowMs)
            .apply()
    }

    private fun buildUpdateIntent(context: Context, info: ReleaseUpdateInfo): Intent {
        if (isInstalledFromPlayStore(context)) {
            val marketIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("market://details?id=${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (marketIntent.resolveActivity(context.packageManager) != null) {
                return marketIntent
            }
            return Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun openUpdateTarget(context: Context, info: ReleaseUpdateInfo) {
        if (!isInstalledFromPlayStore(context) && !info.downloadUrl.startsWith("https://")) return
        runCatching {
            context.startActivity(buildUpdateIntent(context, info))
        }
    }

    fun maybeShowUpdateNotification(context: Context, info: ReleaseUpdateInfo) {
        if (isInstalledFromPlayStore(context)) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_LAST_NOTIFIED_VERSION, null) == info.latestVersion) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(NotificationManager::class.java)
                val channel = NotificationChannel(
                    NOTIFICATION_CHANNEL_ID,
                    "Uygulama Güncellemeleri",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Yeni YolDostu sürümü yayınlandığında bildirim gönderir."
                }
                nm?.createNotificationChannel(channel)
            }

            val intent = buildUpdateIntent(context, info)
            val pendingIntent = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val contentText = if (isInstalledFromPlayStore(context)) {
                "YolDostu v${info.latestVersion} hazır. Google Play'den güncellemek için dokunun."
            } else {
                "YolDostu v${info.latestVersion} hazır. İndirip güncellemek için dokunun."
            }

            val notification = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_car_speed)
                .setContentTitle("Yeni Güncelleme: v${info.latestVersion}")
                .setContentText(contentText)
                .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()

            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            prefs.edit().putString(KEY_LAST_NOTIFIED_VERSION, info.latestVersion).apply()
        }
    }

    fun openDownloadInBrowser(context: Context, url: String) {
        if (!url.startsWith("https://")) return
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun isNewerVersion(remote: String, current: String): Boolean {
        val remoteParts = remote.split(".").mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        val currentParts = current.split(".").mapNotNull { it.filter(Char::isDigit).toIntOrNull() }
        if (remoteParts.isEmpty()) return false
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }
}
