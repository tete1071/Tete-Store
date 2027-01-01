package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.auto.AutoBrandBadgeEmblem
import com.example.data.local.AutoHomeLayout
import com.example.data.local.AutoRightPanelMode
import com.example.data.local.AutoWallpaperStyle
import com.example.data.local.BackupUiState
import com.example.data.local.CarBrandBadge
import com.example.data.local.CockpitThemePreset
import com.example.data.local.SpeedometerStyle
import com.example.data.local.UserPreferences
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.swatchColor
import com.example.update.AppUpdateChecker
import com.example.update.AppUpdateUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AppUpdateSettingsCard(
    githubUpdateRepo: String,
    updateUiState: AppUpdateUiState,
    onSaveUpdateRepo: (String) -> Unit,
    onCheckForUpdate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accents = LocalCockpitAccents.current
    var repoDraft by remember(githubUpdateRepo) { mutableStateOf(githubUpdateRepo) }

    Card(shape = RoundedCornerShape(16.dp), modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = accents.cyan
                    )
                    Column {
                        Text(
                            text = "Uygulama Güncelleme",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Mevcut sürüm: v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.bodySmall,
                            color = accents.cyan
                        )
                    }
                }
                Surface(
                    color = accents.emerald.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = accents.emerald,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Güvenli",
                            style = MaterialTheme.typography.labelSmall,
                            color = accents.emerald,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Text(
                text = "Güncelleme mevcut uygulamanın üzerine kurulur; ayarlarınız, favori kanallarınız, M3U listeleriniz ve araç bilginiz korunur.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = repoDraft,
                onValueChange = { repoDraft = it },
                label = { Text("GitHub Deposu (ör. kullanici/YolDostu)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("github_update_repo_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(onClick = { onSaveUpdateRepo(repoDraft) }) {
                    Text("Kaydet")
                }
                Button(
                    onClick = { onCheckForUpdate(repoDraft) },
                    enabled = updateUiState !is AppUpdateUiState.Checking,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("check_app_update_button")
                ) {
                    if (updateUiState is AppUpdateUiState.Checking) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null)
                    }
                    Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                    Text("Kontrol Et", maxLines = 1)
                }
            }

            when (updateUiState) {
                AppUpdateUiState.Idle -> Unit
                AppUpdateUiState.Checking -> {
                    Text(
                        text = "GitHub Releases kontrol ediliyor...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                is AppUpdateUiState.UpToDate -> {
                    Surface(
                        color = accents.emerald.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Güncelsiniz! v${updateUiState.currentVersion} en son sürüm.",
                            style = MaterialTheme.typography.bodySmall,
                            color = accents.emerald,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                is AppUpdateUiState.UpdateAvailable -> {
                    val info = updateUiState.info
                    Surface(
                        color = accents.cyan.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Yeni Sürüm Hazır: v${info.latestVersion}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = accents.cyan
                            )
                            if (info.notes.isNotBlank()) {
                                Text(
                                    text = info.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Button(
                                onClick = { AppUpdateChecker.openUpdateTarget(context, info) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("download_update_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null)
                                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                                Text(
                                    if (info.isApkAsset) "İndir & Güncelle (Tarayıcı)" else "Sürüm Sayfasını Aç"
                                )
                            }
                        }
                    }
                }
                is AppUpdateUiState.Error -> {
                    Surface(
                        color = accents.coral.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = updateUiState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = accents.coral,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceAssistantSettingsCard(
    userPreferences: UserPreferences,
    lastWittyRemark: String?,
    onSaveDriverName: (String) -> Unit,
    onSaveWelcomeMessage: (String) -> Unit = {},
    onTestWelcomeVoice: (String, String) -> Unit,
    onToggleSpeedLimitAlert: (Boolean) -> Unit,
    onSelectSpeedLimit: (Int) -> Unit,
    onToggleWittyVoice: (Boolean) -> Unit,
    onTestWittyVoice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    var driverNameDraft by remember(userPreferences.driverName) {
        mutableStateOf(userPreferences.driverName)
    }
    var welcomeMessageDraft by remember(userPreferences.welcomeMessage) {
        mutableStateOf(userPreferences.welcomeMessage)
    }

    Card(shape = RoundedCornerShape(16.dp), modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.RecordVoiceOver,
                    contentDescription = null,
                    tint = accents.cyan
                )
                Column {
                    Text(
                        text = "Karşılama & Hız Limiti Sesi",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Çevrimdışı da çalışan stabil sesli asistan ve hız limiti uyarıları.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = driverNameDraft,
                onValueChange = { driverNameDraft = it.take(30) },
                label = { Text("Hitap (ör. Hakan Bey, Kaptan)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("driver_name_input")
            )

            OutlinedTextField(
                value = welcomeMessageDraft,
                onValueChange = { welcomeMessageDraft = it.take(120) },
                label = { Text("Karşılama Mesajı (boş = Otomatik)") },
                placeholder = { Text("Ör. Hoş geldiniz, iyi sürüşler.") },
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("welcome_message_input")
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = welcomeMessageDraft.isBlank(),
                    onClick = { welcomeMessageDraft = "" },
                    label = { Text("Otomatik", maxLines = 1) },
                    modifier = Modifier.testTag("welcome_preset_auto")
                )
                com.example.location.VoiceAlertManager.WELCOME_MESSAGE_PRESETS.forEachIndexed { idx, preset ->
                    FilterChip(
                        selected = welcomeMessageDraft.trim() == preset,
                        onClick = { welcomeMessageDraft = preset },
                        label = { Text(preset, maxLines = 1) },
                        modifier = Modifier.testTag("welcome_preset_$idx")
                    )
                }
            }

            Text(
                text = "Android Auto bağlantısında önce Hitap, kısa bir duraklamadan sonra karşılama mesajı ayrı ayrı seslendirilir.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        onSaveDriverName(driverNameDraft)
                        onSaveWelcomeMessage(welcomeMessageDraft)
                    },
                    modifier = Modifier.testTag("save_driver_name_button")
                ) {
                    Text("Kaydet")
                }
                Button(
                    onClick = { onTestWelcomeVoice(driverNameDraft, welcomeMessageDraft) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("test_welcome_voice_button")
                ) {
                    Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null)
                    Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                    Text("Sesi Test Et", maxLines = 1)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = accents.coral
                    )
                    Column {
                        Text(
                            text = "Hız Limiti Sesli Uyarısı",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (userPreferences.speedLimitKmh > 0) {
                                "Aktif limit: ${userPreferences.speedLimitKmh} km/s (+2 km/s tolerans)"
                            } else {
                                "Limit kapalı — aşağıdan hız seçin"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = userPreferences.speedLimitAlertEnabled,
                    onCheckedChange = onToggleSpeedLimitAlert,
                    modifier = Modifier.testTag("speed_limit_voice_switch")
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val presets = listOf(
                    0 to "Kapalı",
                    50 to "50 Şehir",
                    70 to "70",
                    82 to "82",
                    90 to "90 Duble",
                    110 to "110",
                    120 to "120 Otoyol",
                    130 to "130"
                )
                presets.forEach { (kmh, label) ->
                    FilterChip(
                        selected = userPreferences.speedLimitKmh == kmh,
                        onClick = { onSelectSpeedLimit(kmh) },
                        label = { Text(label) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = accents.amber
                    )
                    Column {
                        Text(
                            text = "Esprili Yol Asistanı",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Trafik, yokuş, hava ve hız durumuna göre esprili yorumlar yapar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = userPreferences.wittyVoiceEnabled,
                    onCheckedChange = onToggleWittyVoice,
                    modifier = Modifier.testTag("witty_voice_switch")
                )
            }

            OutlinedButton(
                onClick = onTestWittyVoice,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("test_witty_voice_button")
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                Text("Klasik Esprili Yorum Dene")
            }

            if (!lastWittyRemark.isNullOrBlank()) {
                Surface(
                    color = accents.amber.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "“$lastWittyRemark”",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun BackupRestoreSettingsCard(
    backupUiState: BackupUiState,
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportBackup(uri)
    }
    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportBackup(uri)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("backup_restore_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Save,
                    contentDescription = null,
                    tint = accents.emerald,
                    modifier = Modifier.size(26.dp)
                )
                Column {
                    Text(
                        text = "Yedekle & Geri Yükle",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tüm ayarların, araç bilgin, favorilerin ve kanalların tek dosyada saklanır. Giriş gerekmez.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                        exportBackupLauncher.launch("YolDostu_Yedek_$stamp.json")
                    },
                    enabled = backupUiState !is BackupUiState.Working,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_backup_button")
                ) {
                    if (backupUiState is BackupUiState.Working) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                    }
                    Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                    Text("Yedekle", maxLines = 1, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = {
                        importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                    },
                    enabled = backupUiState !is BackupUiState.Working,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("import_backup_button")
                ) {
                    Icon(Icons.Rounded.Restore, contentDescription = null)
                    Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                    Text("Geri Yükle", maxLines = 1, fontWeight = FontWeight.SemiBold)
                }
            }

            when (backupUiState) {
                BackupUiState.Idle -> Unit
                BackupUiState.Working -> {
                    Text(
                        text = "İşlem yapılıyor...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                is BackupUiState.Success -> {
                    Surface(
                        color = accents.emerald.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = backupUiState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = accents.emerald,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                is BackupUiState.Error -> {
                    Surface(
                        color = accents.coral.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = backupUiState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = accents.coral,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeAndDriveSettingsCard(
    userPreferences: UserPreferences,
    onSelectAutoHomeLayout: (AutoHomeLayout) -> Unit = {},
    onSelectAutoRightPanelMode: (AutoRightPanelMode) -> Unit = {},
    onSelectSpeedometerStyle: (SpeedometerStyle) -> Unit = {},
    onToggleAutoHideCockpitChrome: (Boolean) -> Unit = {},
    onSelectThemePreset: (CockpitThemePreset) -> Unit,
    onSelectWallpaperStyle: (AutoWallpaperStyle) -> Unit,
    onSelectCarBrandBadge: (CarBrandBadge) -> Unit,
    onToggleCinemaNightMode: (Boolean) -> Unit,
    onToggleAmbientEdgeGlow: (Boolean) -> Unit,
    onToggleAutoResumeRadio: (Boolean) -> Unit,
    onSelectBreakMinutes: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = modifier) {
        Card(shape = RoundedCornerShape(16.dp)) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Android Auto Ana Ekran Düzeni",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    userPreferences.autoHomeLayout.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AutoHomeLayout.entries.forEach { layout ->
                        FilterChip(
                            selected = userPreferences.autoHomeLayout == layout,
                            onClick = { onSelectAutoHomeLayout(layout) },
                            label = { Text(layout.label) },
                            modifier = Modifier.testTag("auto_home_layout_${layout.name.lowercase()}")
                        )
                    }
                }
            }
        }

        Card(shape = RoundedCornerShape(16.dp)) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Kadran Tipi",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    userPreferences.speedometerStyle.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SpeedometerStyle.entries.forEach { style ->
                        FilterChip(
                            selected = userPreferences.speedometerStyle == style,
                            onClick = { onSelectSpeedometerStyle(style) },
                            label = { Text(style.label) },
                            modifier = Modifier.testTag("speedometer_style_${style.name.lowercase()}")
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Sakin Mod (Yazıları Otomatik Gizle)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Android Auto'da 6 saniye sonra yazılar gizlenir; dokununca açılır.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = userPreferences.autoHideCockpitChrome,
                        onCheckedChange = onToggleAutoHideCockpitChrome
                    )
                }
            }
        }

        Card(shape = RoundedCornerShape(16.dp)) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Android Auto Sağ Panel (Harita / Medya)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    userPreferences.autoRightPanelMode.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AutoRightPanelMode.entries.forEach { mode ->
                        FilterChip(
                            selected = userPreferences.autoRightPanelMode == mode,
                            onClick = { onSelectAutoRightPanelMode(mode) },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("auto_right_panel_mode_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }

        Card(shape = RoundedCornerShape(16.dp)) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Kokpit & Gösterge Teması",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CockpitThemePreset.entries.forEach { preset ->
                        FilterChip(
                            selected = userPreferences.themePreset == preset,
                            onClick = { onSelectThemePreset(preset) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(preset.swatchColor())
                                )
                            },
                            label = { Text(preset.label) }
                        )
                    }
                }
                Text(
                    "Android Auto Duvar Kağıdı",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AutoWallpaperStyle.entries.forEach { style ->
                        FilterChip(
                            selected = userPreferences.autoWallpaperStyle == style,
                            onClick = { onSelectWallpaperStyle(style) },
                            label = { Text(style.label) }
                        )
                    }
                }
                Text(
                    "Araç Markası Logosu (Açılış)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CarBrandBadge.entries.forEach { badge ->
                        FilterChip(
                            selected = userPreferences.carBrandBadge == badge,
                            onClick = { onSelectCarBrandBadge(badge) },
                            leadingIcon = {
                                AutoBrandBadgeEmblem(
                                    badge = badge,
                                    accent = if (userPreferences.carBrandBadge == badge) accents.cyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                    size = 20.dp
                                )
                            },
                            label = { Text(badge.label) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Gece Sinema Modu",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Araç ekranında göz yormayan koyu mod",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = userPreferences.cinemaNightMode,
                        onCheckedChange = onToggleCinemaNightMode
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = accents.cyan
                        )
                        Column {
                            Text(
                                "Ambiyans Kenar LED Işığı",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Android Auto'da hıza ve G-Force'a duyarlı kenar şeridi",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = userPreferences.ambientEdgeGlowEnabled,
                        onCheckedChange = onToggleAmbientEdgeGlow
                    )
                }
            }
        }

        Card(shape = RoundedCornerShape(16.dp)) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Android Auto'da Radyo Devam Et",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Bağlanınca son dinlenen radyoyu otomatik başlatır.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = userPreferences.autoResumeRadio,
                        onCheckedChange = onToggleAutoResumeRadio
                    )
                }
                Text(
                    "Uzun Yol Mola Hatırlatıcısı",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(60, 90, 120, 180).forEach { mins ->
                        FilterChip(
                            selected = userPreferences.breakReminderMinutes == mins,
                            onClick = { onSelectBreakMinutes(mins) },
                            label = { Text("$mins dk") }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NavigationTrafficSettingsCard(
    trafficLayerEnabled: Boolean,
    tomtomApiKey: String,
    onToggleTrafficLayer: (Boolean) -> Unit,
    onSaveTomTomApiKey: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    var keyDraft by remember(tomtomApiKey) { mutableStateOf(tomtomApiKey) }
    val hasKey = tomtomApiKey.isNotBlank()

    Card(shape = RoundedCornerShape(16.dp), modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Traffic,
                        contentDescription = null,
                        tint = if (hasKey && trafficLayerEnabled) accents.emerald else accents.amber
                    )
                    Column {
                        Text(
                            text = "Navigasyon & Canlı Trafik",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (hasKey) {
                                "TomTom canlı trafik (3D büyük kadranlı harita dahil) aktif."
                            } else {
                                "Ücretsiz adres arama ve rota aktif. Büyük kadranlı haritada canlı trafik renkleri için ücretsiz TomTom anahtarı ekleyin."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasKey) accents.emerald else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = trafficLayerEnabled,
                    onCheckedChange = onToggleTrafficLayer
                )
            }

            OutlinedTextField(
                value = keyDraft,
                onValueChange = { keyDraft = it },
                label = { Text("TomTom API Anahtarı (İsteğe Bağlı)") },
                placeholder = { Text("developer.tomtom.com ücretsiz anahtar") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_tomtom_api_key_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onSaveTomTomApiKey(keyDraft.trim()) },
                    modifier = Modifier.testTag("settings_tomtom_save_button")
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Kaydet")
                }
                if (hasKey || keyDraft.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            keyDraft = ""
                            onSaveTomTomApiKey("")
                        }
                    ) {
                        Text("Temizle")
                    }
                }
            }
        }
    }
}

