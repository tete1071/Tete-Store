package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.YolDostuApplication
import com.example.data.local.ObdConnectionMode
import com.example.data.local.ObdShiftMode
import com.example.data.local.UserPreferences
import com.example.obd.ObdConnectionStatus
import com.example.obd.ObdDtcExplanationState
import com.example.obd.ObdPairedDevice
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ObdSettingsCard(
    userPreferences: UserPreferences,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val app = remember(context) { context.applicationContext as? YolDostuApplication } ?: return
    val obdManager = app.obdManager
    val prefsRepo = app.userPreferencesRepository
    val obdState by obdManager.state.collectAsStateWithLifecycle()
    val accents = LocalCockpitAccents.current
    val scope = rememberCoroutineScope()

    var hasBtPermission by remember { mutableStateOf(obdManager.hasBluetoothConnectPermission()) }
    var pairedDevices by remember { mutableStateOf<List<ObdPairedDevice>>(emptyList()) }
    var wifiHost by remember(userPreferences.obdWifiHost) { mutableStateOf(userPreferences.obdWifiHost) }
    var wifiPortText by remember(userPreferences.obdWifiPort) { mutableStateOf(userPreferences.obdWifiPort.toString()) }
    var ecoRpmText by remember(userPreferences.obdShiftRpmEco) { mutableStateOf(userPreferences.obdShiftRpmEco.toString()) }
    var sportRpmText by remember(userPreferences.obdShiftRpmSport) { mutableStateOf(userPreferences.obdShiftRpmSport.toString()) }
    var coolantAlertText by remember(userPreferences.obdCoolantAlertC) { mutableStateOf(userPreferences.obdCoolantAlertC.toString()) }
    var lowVoltageText by remember(userPreferences.obdLowVoltageAlert) {
        mutableStateOf(String.format(Locale.US, "%.1f", userPreferences.obdLowVoltageAlert))
    }
    var fuelLowText by remember(userPreferences.obdFuelLowAlertPct) { mutableStateOf(userPreferences.obdFuelLowAlertPct.toString()) }
    var showClearDtcConfirm by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            results[Manifest.permission.BLUETOOTH_CONNECT] == true
        } else {
            true
        }
        hasBtPermission = granted
        if (granted) {
            pairedDevices = obdManager.getPairedBluetoothDevices()
        }
    }

    LaunchedEffect(hasBtPermission, userPreferences.obdConnectionMode) {
        if (hasBtPermission && userPreferences.obdConnectionMode == ObdConnectionMode.BLUETOOTH) {
            pairedDevices = obdManager.getPairedBluetoothDevices()
        }
    }

    val statusColor = when (obdState.connectionStatus) {
        ObdConnectionStatus.CONNECTED -> accents.emerald
        ObdConnectionStatus.CONNECTING, ObdConnectionStatus.INITIALIZING -> accents.amber
        ObdConnectionStatus.ERROR -> accents.coral
        ObdConnectionStatus.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_obd_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = statusColor
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "OBD-II Araç Bağlantısı (ELM327)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = buildString {
                            append(obdState.connectionStatus.label)
                            obdState.connectedDeviceLabel?.let { append(" • ").append(it) }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (obdState.isBusy) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                }
            }

            // Connection Mode Picker
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ObdConnectionMode.entries.forEach { mode ->
                    FilterChip(
                        selected = userPreferences.obdConnectionMode == mode,
                        onClick = { scope.launch { prefsRepo.setObdConnectionMode(mode) } },
                        leadingIcon = {
                            Icon(
                                imageVector = if (mode == ObdConnectionMode.BLUETOOTH) Icons.Rounded.Bluetooth else Icons.Rounded.Wifi,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(mode.label) },
                        modifier = Modifier.testTag("obd_mode_${mode.name.lowercase(Locale.US)}")
                    )
                }
            }

            if (userPreferences.obdConnectionMode == ObdConnectionMode.BLUETOOTH) {
                if (!hasBtPermission) {
                    OutlinedButton(
                        onClick = {
                            val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                arrayOf(
                                    Manifest.permission.BLUETOOTH_CONNECT,
                                    Manifest.permission.BLUETOOTH_SCAN
                                )
                            } else {
                                arrayOf(Manifest.permission.BLUETOOTH)
                            }
                            permissionLauncher.launch(perms)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("obd_request_bt_permission_button")
                    ) {
                        Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bluetooth İzni Ver")
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (userPreferences.obdBluetoothName.isNotBlank()) {
                                "Seçili: ${userPreferences.obdBluetoothName}"
                            } else {
                                "Eşleşmiş ELM327 cihazı seçin"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { pairedDevices = obdManager.getPairedBluetoothDevices() },
                            modifier = Modifier.testTag("obd_refresh_bt_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Eşleşmiş cihazları yenile")
                        }
                    }
                    if (pairedDevices.isEmpty()) {
                        Text(
                            text = "Eşleşmiş Bluetooth cihazı bulunamadı. Telefon Bluetooth ayarlarından ELM327 adaptörünüzü eşleştirin (PIN genelde 1234 veya 0000).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            pairedDevices.forEach { device ->
                                val isSelected = userPreferences.obdBluetoothAddress == device.address
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        scope.launch {
                                            prefsRepo.setObdBluetoothDevice(device.address, device.name)
                                        }
                                    },
                                    label = { Text(device.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag("obd_bt_device_${device.address.takeLast(4)}")
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = wifiHost,
                        onValueChange = { wifiHost = it },
                        label = { Text("IP Adresi") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.6f)
                            .testTag("obd_wifi_host_input")
                    )
                    OutlinedTextField(
                        value = wifiPortText,
                        onValueChange = { wifiPortText = it.filter(Char::isDigit).take(5) },
                        label = { Text("Port") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("obd_wifi_port_input")
                    )
                }
            }

            // Connect / Disconnect + Auto-Connect
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (obdState.isConnected || obdState.isBusy) {
                            obdManager.disconnect(speakSummary = true)
                        } else {
                            scope.launch {
                                if (userPreferences.obdConnectionMode == ObdConnectionMode.WIFI) {
                                    prefsRepo.setObdWifiEndpoint(
                                        host = wifiHost,
                                        port = wifiPortText.toIntOrNull() ?: 35000
                                    )
                                }
                                obdManager.connect(
                                    modeOverride = userPreferences.obdConnectionMode,
                                    btAddressOverride = userPreferences.obdBluetoothAddress,
                                    wifiHostOverride = wifiHost,
                                    wifiPortOverride = wifiPortText.toIntOrNull() ?: 35000
                                )
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (obdState.isConnected) accents.coral else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("obd_connect_toggle_button")
                ) {
                    Icon(Icons.Rounded.Power, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        when {
                            obdState.isConnected -> "Bağlantıyı Kes"
                            obdState.isBusy -> "Durdur"
                            else -> "OBD'ye Bağlan"
                        }
                    )
                }
            }

            obdState.errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = accents.coral
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Android Auto açılınca otomatik bağlan", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = userPreferences.obdAutoConnect,
                    onCheckedChange = { scope.launch { prefsRepo.setObdAutoConnect(it) } },
                    modifier = Modifier.testTag("obd_auto_connect_switch")
                )
            }

            // Live Telemetry Summary when connected
            if (obdState.isConnected) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, accents.emerald.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Canlı Veriler",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = accents.emerald
                        )
                        Text(
                            text = buildString {
                                append("RPM: ").append(obdState.snapshot.rpm ?: "—")
                                append("  •  Hız: ").append(obdState.snapshot.speedKmh?.let { "$it km/s" } ?: "—")
                                append("  •  Su: ").append(obdState.snapshot.coolantTempC?.let { "$it°C" } ?: "—")
                                append("\nAkü: ").append(
                                    obdState.snapshot.batteryVoltage?.let {
                                        String.format(Locale.forLanguageTag("tr-TR"), "%.1f V", it)
                                    } ?: "—"
                                )
                                append("  •  Yakıt: ").append(
                                    obdState.snapshot.fuelLevelPct?.let { "%${it.roundToInt()}" } ?: "—"
                                )
                                append("  •  Eko Skor: ").append(obdState.ecoMetrics.ecoScore)
                            },
                            fontFamily = MonoFontFamily,
                            style = MaterialTheme.typography.bodySmall
                        )
                        obdState.ecoMetrics.lastTripSummary?.let { summary ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Eco, contentDescription = null, tint = accents.emerald, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(summary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            // DTC Diagnostics + Gemini Voice Explainer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { obdManager.readDtcs() },
                    enabled = obdState.isConnected && !obdState.isReadingDtcs,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("obd_read_dtc_button")
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Arıza Tara", maxLines = 1)
                }
                Button(
                    onClick = { obdManager.explainDtcsWithGemini(speakAloud = true) },
                    enabled = obdState.dtcCodes.isNotEmpty(),
                    modifier = Modifier
                        .weight(1.1f)
                        .height(48.dp)
                        .testTag("obd_explain_dtc_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("AI Yorumla", maxLines = 1)
                }
                if (obdState.dtcCodes.isNotEmpty()) {
                    IconButton(
                        onClick = { showClearDtcConfirm = true },
                        modifier = Modifier.testTag("obd_clear_dtc_button")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Arıza kodlarını temizle", tint = accents.coral)
                    }
                }
            }

            if (obdState.dtcCodes.isNotEmpty()) {
                Text(
                    text = "Bulunan Kodlar: ${obdState.dtcCodes.joinToString(" • ")}",
                    fontFamily = MonoFontFamily,
                    color = accents.coral,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold
                )
            }

            when (val ai = obdState.dtcExplanationState) {
                ObdDtcExplanationState.Idle -> Unit
                ObdDtcExplanationState.Loading -> Text("Arıza kodları analiz ediliyor...", style = MaterialTheme.typography.bodySmall)
                is ObdDtcExplanationState.Streaming -> Text(ai.text, style = MaterialTheme.typography.bodySmall)
                is ObdDtcExplanationState.Success -> Text(ai.text, style = MaterialTheme.typography.bodySmall)
                is ObdDtcExplanationState.Error -> Text(ai.message, style = MaterialTheme.typography.bodySmall, color = accents.coral)
            }

            // Shift Light Mode & Alert Thresholds
            Text(
                text = "Vites Değişim Işığı & Uyarı Eşikleri",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ObdShiftMode.entries.forEach { mode ->
                    FilterChip(
                        selected = userPreferences.obdShiftMode == mode,
                        onClick = { scope.launch { prefsRepo.setObdShiftMode(mode) } },
                        label = { Text("${mode.label} Modu") },
                        modifier = Modifier.testTag("obd_shift_mode_${mode.name.lowercase(Locale.US)}")
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = ecoRpmText,
                    onValueChange = { ecoRpmText = it.filter(Char::isDigit).take(4) },
                    label = { Text("Eko RPM") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = sportRpmText,
                    onValueChange = { sportRpmText = it.filter(Char::isDigit).take(4) },
                    label = { Text("Spor RPM") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = coolantAlertText,
                    onValueChange = { coolantAlertText = it.filter(Char::isDigit).take(3) },
                    label = { Text("Hararet °C") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = lowVoltageText,
                    onValueChange = { lowVoltageText = it.take(4) },
                    label = { Text("Düşük Akü V") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = fuelLowText,
                    onValueChange = { fuelLowText = it.filter(Char::isDigit).take(2) },
                    label = { Text("Yakıt %") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            prefsRepo.setObdShiftThresholds(
                                ecoRpm = ecoRpmText.toIntOrNull() ?: 2600,
                                sportRpm = sportRpmText.toIntOrNull() ?: 5200
                            )
                            prefsRepo.setObdAlertThresholds(
                                coolantC = coolantAlertText.toIntOrNull() ?: 103,
                                lowVoltage = lowVoltageText.replace(',', '.').toDoubleOrNull() ?: 11.8,
                                fuelLowPct = fuelLowText.toIntOrNull() ?: 15
                            )
                        }
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("obd_save_thresholds_button")
                ) {
                    Text("Kaydet")
                }
            }

            // Engine Hours & Auto Maintenance Summary
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                val engineHours = String.format(Locale.forLanguageTag("tr-TR"), "%.1f saat", userPreferences.obdTotalEngineHours)
                val dueCount = obdState.dueReminders.size
                Text(
                    text = "Motor saati: $engineHours • Yaklaşan bakım: $dueCount",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (dueCount > 0) accents.amber else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showClearDtcConfirm) {
        AlertDialog(
            onDismissRequest = { showClearDtcConfirm = false },
            title = { Text("Arıza Kodlarını Temizle") },
            text = {
                Text("Bu işlem motor arıza ışığını sıfırlar. Sorunun kaynağı giderilmediyse kod tekrar belirebilir. Devam edilsin mi?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDtcConfirm = false
                        obdManager.clearDtcs()
                    }
                ) {
                    Text("Temizle", color = accents.coral)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDtcConfirm = false }) {
                    Text("Vazgeç")
                }
            }
        )
    }
}
