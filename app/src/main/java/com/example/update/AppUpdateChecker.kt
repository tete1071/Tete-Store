package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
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

    fun openDownloadInBrowser(context: Context, url: String) {
        if (!url.startsWith("https://")) return
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    private fun isNewerVersion(remote: String, current: String): Boolean {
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
