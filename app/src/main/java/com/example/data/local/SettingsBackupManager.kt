package com.example.data.local

import android.content.Context
import android.net.Uri
import com.example.data.radio.RadioRepository
import com.example.data.tv.TvChannelRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

sealed interface BackupUiState {
    data object Idle : BackupUiState
    data object Working : BackupUiState
    data class Success(val message: String) : BackupUiState
    data class Error(val message: String) : BackupUiState
}

object SettingsBackupManager {

    private const val BACKUP_APP_ID = "YolDostu"
    private const val SCHEMA_VERSION = 1

    suspend fun exportToUri(
        context: Context,
        uri: Uri,
        userPreferencesRepository: UserPreferencesRepository,
        tvChannelRepository: TvChannelRepository,
        radioRepository: RadioRepository
    ): BackupUiState = withContext(Dispatchers.IO) {
        runCatching {
            val prefsObj = userPreferencesRepository.exportBackupJson()
            val tvObj = tvChannelRepository.exportBackupJson()
            val radioObj = radioRepository.exportBackupJson()

            val root = JSONObject().apply {
                put("app", BACKUP_APP_ID)
                put("schemaVersion", SCHEMA_VERSION)
                put("exportedAtMillis", System.currentTimeMillis())
                put("preferences", prefsObj)
                put("tv", tvObj)
                put("radio", radioObj)
            }

            val output = context.contentResolver.openOutputStream(uri)
                ?: return@withContext BackupUiState.Error("Yedek dosyası oluşturulamadı.")
            output.use { stream ->
                stream.write(root.toString(2).toByteArray(Charsets.UTF_8))
                stream.flush()
            }
            BackupUiState.Success("Tüm ayarlar, kanallar ve favoriler yedeklendi.")
        }.getOrElse {
            BackupUiState.Error("Yedekleme başarısız oldu: ${it.localizedMessage ?: "Bilinmeyen hata"}")
        }
    }

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
        userPreferencesRepository: UserPreferencesRepository,
        tvChannelRepository: TvChannelRepository,
        radioRepository: RadioRepository
    ): BackupUiState = withContext(Dispatchers.IO) {
        runCatching {
            val input = context.contentResolver.openInputStream(uri)
                ?: return@withContext BackupUiState.Error("Seçilen yedek dosyası okunamadı.")
            val raw = input.use { it.bufferedReader(Charsets.UTF_8).readText() }
            if (raw.isBlank()) {
                return@withContext BackupUiState.Error("Yedek dosyası boş.")
            }
            val root = JSONObject(raw)
            if (root.optString("app") != BACKUP_APP_ID) {
                return@withContext BackupUiState.Error("Bu dosya geçerli bir YolDostu yedeği değil.")
            }

            root.optJSONObject("preferences")?.let { prefsObj ->
                userPreferencesRepository.restoreBackupJson(prefsObj)
            }
            val tvCount = root.optJSONObject("tv")?.let { tvObj ->
                tvChannelRepository.restoreBackupJson(tvObj)
            } ?: 0
            val radioCount = root.optJSONObject("radio")?.let { radioObj ->
                radioRepository.restoreBackupJson(radioObj)
            } ?: 0

            BackupUiState.Success(
                "Geri yüklendi! Ayarlar, favoriler, $tvCount özel TV ve $radioCount özel radyo aktif."
            )
        }.getOrElse {
            BackupUiState.Error("Yedek okunamadı: geçerli bir YolDostu .json dosyası seçin.")
        }
    }
}
