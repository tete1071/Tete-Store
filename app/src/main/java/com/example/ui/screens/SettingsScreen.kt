package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.GeminiAssistantUiState
import com.example.data.local.AutoHomeLayout
import com.example.data.local.AutoRightPanelMode
import com.example.data.local.AutoWallpaperStyle
import com.example.data.local.BackupUiState
import com.example.data.local.CarBrandBadge
import com.example.data.local.CockpitThemePreset
import com.example.data.local.SpeedometerStyle
import com.example.data.local.UserPreferences
import com.example.location.VoiceTtsStatus
import com.example.ui.components.AppUpdateSettingsCard
import com.example.ui.components.BackgroundPermissionsCard
import com.example.ui.components.BackupRestoreSettingsCard
import com.example.ui.components.GeminiAssistantCard
import com.example.ui.components.NavigationTrafficSettingsCard
import com.example.ui.components.ObdSettingsCard
import com.example.ui.components.ThemeAndDriveSettingsCard
import com.example.ui.components.VoiceAssistantSettingsCard
import com.example.ui.theme.LocalCockpitAccents
import com.example.update.AppUpdateUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    userPreferences: UserPreferences,
    updateUiState: AppUpdateUiState,
    onSaveUpdateRepo: (String) -> Unit,
    onCheckForUpdate: (String) -> Unit,
    backupUiState: BackupUiState,
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit,
    geminiState: GeminiAssistantUiState,
    ttsStatus: VoiceTtsStatus,
    onRequestGeminiRemark: () -> Unit,
    onRequestGeminiBriefing: () -> Unit,
    onAskGeminiQuestion: (String) -> Unit,
    onClearGeminiState: () -> Unit,
    lastWittyRemark: String?,
    onSaveDriverName: (String) -> Unit,
    onSaveWelcomeMessage: (String) -> Unit = {},
    onTestWelcomeVoice: (String, String) -> Unit,
    onToggleSpeedLimitAlert: (Boolean) -> Unit,
    onSelectSpeedLimit: (Int) -> Unit,
    onToggleWittyVoice: (Boolean) -> Unit,
    onTestWittyVoice: () -> Unit,
    isMirroring: Boolean,
    onRequestRuntimePermissions: () -> Unit,
    onStartMirrorFromPhone: () -> Unit,
    onStopMirrorFromPhone: () -> Unit,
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
    onToggleTrafficLayer: (Boolean) -> Unit = {},
    onSaveTomTomApiKey: (String) -> Unit = {},
    onOpenGarage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Ayarlar") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .testTag("settings_list")
            ) {
                item {
                    BackupRestoreSettingsCard(
                        backupUiState = backupUiState,
                        onExportBackup = onExportBackup,
                        onImportBackup = onImportBackup
                    )
                }
                item {
                    AppUpdateSettingsCard(
                        githubUpdateRepo = userPreferences.githubUpdateRepo,
                        updateUiState = updateUiState,
                        onSaveUpdateRepo = onSaveUpdateRepo,
                        onCheckForUpdate = onCheckForUpdate
                    )
                }
                item {
                    NavigationTrafficSettingsCard(
                        trafficLayerEnabled = userPreferences.trafficLayerEnabled,
                        tomtomApiKey = userPreferences.tomtomApiKey,
                        onToggleTrafficLayer = onToggleTrafficLayer,
                        onSaveTomTomApiKey = onSaveTomTomApiKey
                    )
                }
                item {
                    ObdSettingsCard(userPreferences = userPreferences)
                }
                item {
                    GeminiAssistantCard(
                        geminiState = geminiState,
                        ttsStatus = ttsStatus,
                        onRequestRemark = onRequestGeminiRemark,
                        onRequestBriefing = onRequestGeminiBriefing,
                        onAskQuestion = onAskGeminiQuestion,
                        onStopOrClear = onClearGeminiState
                    )
                }
                item {
                    VoiceAssistantSettingsCard(
                        userPreferences = userPreferences,
                        lastWittyRemark = lastWittyRemark,
                        onSaveDriverName = onSaveDriverName,
                        onSaveWelcomeMessage = onSaveWelcomeMessage,
                        onTestWelcomeVoice = onTestWelcomeVoice,
                        onToggleSpeedLimitAlert = onToggleSpeedLimitAlert,
                        onSelectSpeedLimit = onSelectSpeedLimit,
                        onToggleWittyVoice = onToggleWittyVoice,
                        onTestWittyVoice = onTestWittyVoice
                    )
                }
                item {
                    BackgroundPermissionsCard(
                        isMirroring = isMirroring,
                        onRequestRuntimePermissions = onRequestRuntimePermissions,
                        onStartMirrorFromPhone = onStartMirrorFromPhone,
                        onStopMirrorFromPhone = onStopMirrorFromPhone
                    )
                }
                item {
                    ThemeAndDriveSettingsCard(
                        userPreferences = userPreferences,
                        onSelectAutoHomeLayout = onSelectAutoHomeLayout,
                        onSelectAutoRightPanelMode = onSelectAutoRightPanelMode,
                        onSelectSpeedometerStyle = onSelectSpeedometerStyle,
                        onToggleAutoHideCockpitChrome = onToggleAutoHideCockpitChrome,
                        onSelectThemePreset = onSelectThemePreset,
                        onSelectWallpaperStyle = onSelectWallpaperStyle,
                        onSelectCarBrandBadge = onSelectCarBrandBadge,
                        onToggleCinemaNightMode = onToggleCinemaNightMode,
                        onToggleAmbientEdgeGlow = onToggleAmbientEdgeGlow,
                        onToggleAutoResumeRadio = onToggleAutoResumeRadio,
                        onSelectBreakMinutes = onSelectBreakMinutes
                    )
                }
                item {
                    Card(
                        onClick = onOpenGarage,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_open_garage_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Build,
                                contentDescription = null,
                                tint = accents.cyan
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Garaj, Bakım & Yakıt Defteri",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Araç bilgisi, plaka, ev/iş adresi, bakım ve yakıt kayıtları",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = "Aç"
                            )
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}
