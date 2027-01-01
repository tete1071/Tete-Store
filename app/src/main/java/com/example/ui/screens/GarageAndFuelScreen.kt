package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import com.example.BuildConfig
import com.example.R
import com.example.auto.AutoBrandBadgeEmblem
import com.example.auto.AutoTurkishPlateBadge
import com.example.data.local.AutoWallpaperStyle
import com.example.data.local.BackupUiState
import com.example.data.local.CarBrandBadge
import com.example.data.local.CockpitThemePreset
import com.example.data.local.FuelLogEntity
import com.example.data.local.MaintenanceReminderEntity
import com.example.data.cloud.CloudSyncUiState
import com.example.data.cloud.GoogleUserProfile
import com.example.data.local.UserPreferences
import com.example.location.TelemetryState
import com.example.ui.components.BackgroundPermissionsCard
import com.example.ui.components.GoogleAccountSyncCard
import com.example.ui.theme.LocalCockpitAccents
import com.example.update.AppUpdateChecker
import com.example.update.AppUpdateUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GarageAndFuelScreen(
    reminders: List<MaintenanceReminderEntity>,
    fuelLogs: List<FuelLogEntity>,
    userPreferences: UserPreferences,
    telemetry: TelemetryState,
    onAddReminder: (title: String, category: String, dueDays: Int?, dueOdometerKm: Int?) -> Unit,
    onToggleReminder: (MaintenanceReminderEntity) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    onAddFuelLog: (liters: Double, cost: Double, odometerKm: Int?, station: String) -> Unit,
    onDeleteFuelLog: (Long) -> Unit,
    onUpdateOdometerKm: (Double) -> Unit,
    onSaveHomeHere: () -> Unit,
    onClearHome: () -> Unit,
    onSaveWorkHere: () -> Unit,
    onClearWork: () -> Unit,
    onSelectThemePreset: (CockpitThemePreset) -> Unit,
    onSelectWallpaperStyle: (AutoWallpaperStyle) -> Unit = {},
    onSelectCarBrandBadge: (CarBrandBadge) -> Unit = {},
    onSaveCarIdentity: (model: String, plate: String) -> Unit = { _, _ -> },
    onToggleCinemaNightMode: (Boolean) -> Unit = {},
    onToggleAmbientEdgeGlow: (Boolean) -> Unit = {},
    updateUiState: AppUpdateUiState = AppUpdateUiState.Idle,
    onCheckForUpdate: (String) -> Unit = {},
    onSaveUpdateRepo: (String) -> Unit = {},
    backupUiState: BackupUiState = BackupUiState.Idle,
    onExportBackup: (Uri) -> Unit = {},
    onImportBackup: (Uri) -> Unit = {},
    onToggleAutoResumeRadio: (Boolean) -> Unit,
    onSelectBreakMinutes: (Int) -> Unit,
    onSaveDriverName: (String) -> Unit = {},
    onSaveWelcomeMessage: (String) -> Unit = {},
    onTestWelcomeVoice: (String, String) -> Unit = { _, _ -> },
    onToggleSpeedLimitAlert: (Boolean) -> Unit = {},
    onSelectSpeedLimit: (Int) -> Unit = {},
    onToggleWittyVoice: (Boolean) -> Unit = {},
    onTestWittyVoice: () -> Unit = {},
    lastWittyRemark: String? = null,
    googleUser: GoogleUserProfile? = null,
    cloudSyncState: CloudSyncUiState = CloudSyncUiState.Idle,
    authError: String? = null,
    onAuthError: (String) -> Unit = {},
    onClearAuthError: () -> Unit = {},
    onCloudSyncNow: () -> Unit = {},
    onCloudRestoreNow: () -> Unit = {},
    onGoogleSignOut: () -> Unit = {},
    isMirroring: Boolean = false,
    onRequestRuntimePermissions: () -> Unit = {},
    onStartMirrorFromPhone: () -> Unit = {},
    onStopMirrorFromPhone: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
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
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showAddReminderDialog by remember { mutableStateOf(false) }
    var showAddFuelDialog by remember { mutableStateOf(false) }
    var showOdometerDialog by remember { mutableStateOf(false) }

    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("tr-TR")) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Garaj, Yakıt & Tercihler") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("garage_back_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri")
                    }
                }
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
            Column(modifier = Modifier.widthIn(max = 680.dp).fillMaxSize()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        leadingIcon = { Icon(Icons.Rounded.Build, contentDescription = null) },
                        label = { Text("Bakım & Muayene") }
                    )
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        leadingIcon = { Icon(Icons.Rounded.LocalGasStation, contentDescription = null) },
                        label = { Text("Yakıt Defteri") }
                    )
                    FilterChip(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null) },
                        label = { Text("Yerler & Tema") }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                when (selectedTab) {
                    0 -> {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text("Araç Kilometresi", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                text = if (userPreferences.odometerKm > 0.0) {
                                                    String.format(Locale.US, "%,.0f km", userPreferences.odometerKm)
                                                } else "Henüz girilmedi",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = accents.cyan
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(onClick = { showOdometerDialog = true }) {
                                                Text("Km Güncelle")
                                            }
                                            Button(
                                                onClick = { showAddReminderDialog = true },
                                                modifier = Modifier.testTag("add_reminder_button")
                                            ) {
                                                Icon(Icons.Rounded.Add, contentDescription = null)
                                                Text("Ekle")
                                            }
                                        }
                                    }
                                }
                            }

                            if (reminders.isEmpty()) {
                                item {
                                    Card(shape = RoundedCornerShape(16.dp)) {
                                        Text(
                                            text = "Henüz bakım, TÜVTÜRK muayene, lastik veya sigorta hatırlatıcısı yok. Üstteki Ekle butonundan ekleyebilirsiniz.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                }
                            } else {
                                items(reminders, key = { it.id }) { item ->
                                    val now = System.currentTimeMillis()
                                    val isDateOverdue = item.dueDateMillis != null && item.dueDateMillis < now && !item.isCompleted
                                    val isKmOverdue = item.dueOdometerKm != null && userPreferences.odometerKm > 0 && userPreferences.odometerKm >= item.dueOdometerKm && !item.isCompleted
                                    val badgeColor = when {
                                        item.isCompleted -> accents.emerald
                                        isDateOverdue || isKmOverdue -> accents.coral
                                        else -> accents.amber
                                    }
                                    val badgeLabel = when {
                                        item.isCompleted -> "Tamamlandı"
                                        isDateOverdue || isKmOverdue -> "Süresi Geldi!"
                                        else -> item.category
                                    }

                                    Card(shape = RoundedCornerShape(16.dp)) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(onClick = { onToggleReminder(item) }) {
                                                Icon(
                                                    imageVector = if (item.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                                    contentDescription = "Durum değiştir",
                                                    tint = badgeColor
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Surface(
                                                        color = badgeColor.copy(alpha = 0.16f),
                                                        shape = RoundedCornerShape(6.dp)
                                                    ) {
                                                        Text(
                                                            text = badgeLabel,
                                                            color = badgeColor,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                    item.dueDateMillis?.let {
                                                        Text(dateFmt.format(Date(it)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                    item.dueOdometerKm?.let {
                                                        Text("$it km", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                }
                                            }
                                            IconButton(onClick = { onDeleteReminder(item.id) }) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Sil", tint = accents.coral)
                                            }
                                        }
                                    }
                                }
                            }
                            item { Spacer(modifier = Modifier.height(16.dp)) }
                        }
                    }

                    1 -> {
                        val cal = Calendar.getInstance().apply {
                            set(Calendar.DAY_OF_MONTH, 1)
                            set(Calendar.HOUR_OF_DAY, 0)
                            set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        val monthStart = cal.timeInMillis
                        val monthlyTotal = remember(fuelLogs, monthStart) {
                            fuelLogs.filter { it.timestampMillis >= monthStart }.sumOf { it.totalCost }
                        }
                        val totalAllFuelCost = remember(fuelLogs) {
                            fuelLogs.sumOf { it.totalCost }
                        }
                        val fuelStats = remember(fuelLogs) {
                            val withOdo = fuelLogs.mapNotNull { log ->
                                val odo = log.odometerKm
                                if (odo != null && odo > 0) odo to log else null
                            }.sortedBy { it.first }
                            if (withOdo.size >= 2) {
                                val distKm = (withOdo.last().first - withOdo.first().first).toDouble()
                                if (distKm > 10.0) {
                                    val subsequent = withOdo.drop(1)
                                    val usedLiters = subsequent.sumOf { it.second.litersOrKwh }
                                    val usedCost = subsequent.sumOf { it.second.totalCost }
                                    ((usedLiters / distKm) * 100.0) to (usedCost / distKm)
                                } else null
                            } else null
                        }
                        val avgConsumption = fuelStats?.first
                        val costPerKm = fuelStats?.second

                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text("Bu Ay Yakıt/Şarj", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Text(
                                                    text = String.format(Locale.forLanguageTag("tr-TR"), "₺%.0f", monthlyTotal),
                                                    style = MaterialTheme.typography.titleLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = accents.amber
                                                )
                                            }
                                            Button(
                                                onClick = { showAddFuelDialog = true },
                                                modifier = Modifier.testTag("add_fuel_log_button")
                                            ) {
                                                Icon(Icons.Rounded.Add, contentDescription = null)
                                                Text("Alım Ekle")
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Km Başına Maliyet", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Text(
                                                    text = costPerKm?.let {
                                                        String.format(Locale.forLanguageTag("tr-TR"), "%.2f ₺/km", it)
                                                    } ?: "2+ km kaydı girin",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = accents.cyan
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Gerçek Ort. Tüketim", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Text(
                                                    text = avgConsumption?.let {
                                                        String.format(Locale.US, "%.1f %s/100km", it, userPreferences.vehicleProfile.fuelType.unitLabel)
                                                    } ?: String.format(Locale.US, "Profil: %.1f %s", userPreferences.vehicleProfile.consumptionPer100Km, userPreferences.vehicleProfile.fuelType.unitLabel),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = accents.emerald
                                                )
                                            }
                                            Column(modifier = Modifier.weight(0.9f)) {
                                                Text("Toplam", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Text(
                                                    text = String.format(Locale.forLanguageTag("tr-TR"), "₺%.0f", totalAllFuelCost),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            items(fuelLogs, key = { it.id }) { log ->
                                Card(shape = RoundedCornerShape(16.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${log.stationName.ifBlank { log.fuelType }} • ${String.format(Locale.US, "%.1f", log.litersOrKwh)} ${userPreferences.vehicleProfile.fuelType.unitLabel}",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "${dateFmt.format(Date(log.timestampMillis))}${log.odometerKm?.let { " • $it km" } ?: ""}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = String.format(Locale.US, "₺%.0f", log.totalCost),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = accents.cyan
                                        )
                                        IconButton(onClick = { onDeleteFuelLog(log.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Sil", tint = accents.coral)
                                        }
                                    }
                                }
                            }
                            item { Spacer(modifier = Modifier.height(16.dp)) }
                        }
                    }

                    else -> {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item {
                                BackgroundPermissionsCard(
                                    isMirroring = isMirroring,
                                    onRequestRuntimePermissions = onRequestRuntimePermissions,
                                    onStartMirrorFromPhone = onStartMirrorFromPhone,
                                    onStopMirrorFromPhone = onStopMirrorFromPhone
                                )
                            }
                            item {
                                SavedPlaceCard(
                                    title = "Ev Adresi",
                                    icon = Icons.Rounded.Home,
                                    address = userPreferences.homePlace?.address ?: userPreferences.homePlace?.let {
                                        String.format(Locale.US, "%.4f, %.4f", it.latitude, it.longitude)
                                    },
                                    hasCoords = telemetry.lastLatitude != null,
                                    accent = accents.emerald,
                                    onSaveHere = onSaveHomeHere,
                                    onClear = onClearHome,
                                    onNavigate = userPreferences.homePlace?.let { place ->
                                        {
                                            val uri = Uri.parse("geo:${place.latitude},${place.longitude}?q=${place.latitude},${place.longitude}(Ev)")
                                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                        }
                                    }
                                )
                            }
                            item {
                                SavedPlaceCard(
                                    title = "İş Adresi",
                                    icon = Icons.Rounded.Work,
                                    address = userPreferences.workPlace?.address ?: userPreferences.workPlace?.let {
                                        String.format(Locale.US, "%.4f, %.4f", it.latitude, it.longitude)
                                    },
                                    hasCoords = telemetry.lastLatitude != null,
                                    accent = accents.cyan,
                                    onSaveHere = onSaveWorkHere,
                                    onClear = onClearWork,
                                    onNavigate = userPreferences.workPlace?.let { place ->
                                        {
                                            val uri = Uri.parse("geo:${place.latitude},${place.longitude}?q=${place.latitude},${place.longitude}(İş)")
                                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                        }
                                    }
                                )
                            }
                            item {
                                var modelDraft by remember(userPreferences.carModelLabel) { mutableStateOf(userPreferences.carModelLabel) }
                                var plateDraft by remember(userPreferences.licensePlate) { mutableStateOf(userPreferences.licensePlate) }
                                Card(shape = RoundedCornerShape(16.dp)) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                AutoBrandBadgeEmblem(
                                                    badge = userPreferences.carBrandBadge,
                                                    accent = accents.cyan,
                                                    size = 38.dp
                                                )
                                                Column {
                                                    Text(
                                                        text = userPreferences.carBrandBadge.label,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = userPreferences.carModelLabel,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = accents.cyan
                                                    )
                                                }
                                            }
                                            AutoTurkishPlateBadge(plate = userPreferences.licensePlate)
                                        }
                                        if (userPreferences.carBrandBadge == CarBrandBadge.MAZDA) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(148.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                            ) {
                                                Image(
                                                    painter = painterResource(id = R.drawable.img_mazda3_sedan_white_1797619143433),
                                                    contentDescription = "2011 Mazda 3 Sedan Beyaz",
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = modelDraft,
                                                onValueChange = { modelDraft = it },
                                                label = { Text("Araç Modeli") },
                                                singleLine = true,
                                                modifier = Modifier.weight(1.3f)
                                            )
                                            OutlinedTextField(
                                                value = plateDraft,
                                                onValueChange = { plateDraft = it },
                                                label = { Text("Plaka") },
                                                singleLine = true,
                                                modifier = Modifier.weight(0.9f)
                                            )
                                        }
                                        Button(
                                            onClick = { onSaveCarIdentity(modelDraft, plateDraft) },
                                            modifier = Modifier.align(Alignment.End)
                                        ) {
                                            Text("Araç Bilgisini Kaydet")
                                        }
                                    }
                                }
                            }
                            item {
                                Card(shape = RoundedCornerShape(16.dp)) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Kokpit & Gösterge Teması", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            CockpitThemePreset.entries.forEach { preset ->
                                                FilterChip(
                                                    selected = userPreferences.themePreset == preset,
                                                    onClick = { onSelectThemePreset(preset) },
                                                    label = { Text(preset.label) }
                                                )
                                            }
                                        }
                                        Text("Android Auto Duvar Kağıdı", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            AutoWallpaperStyle.entries.forEach { style ->
                                                FilterChip(
                                                    selected = userPreferences.autoWallpaperStyle == style,
                                                    onClick = { onSelectWallpaperStyle(style) },
                                                    label = { Text(style.label) }
                                                )
                                            }
                                        }
                                        Text("Araç Markası Logosu (Açılış)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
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
                                                Text("Gece Sinema Modu", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                Text("Araç ekranında göz yormayan koyu mod", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                                    Text("Ambiyans Kenar LED Işığı", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                    Text("Android Auto'da hıza ve G-Force'a duyarlı kenar şeridi", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                            Switch(
                                                checked = userPreferences.ambientEdgeGlowEnabled,
                                                onCheckedChange = onToggleAmbientEdgeGlow
                                            )
                                        }
                                    }
                                }
                            }
                            item {
                                Card(shape = RoundedCornerShape(16.dp)) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Android Auto'da Radyo Devam Et", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                Text("Bağlanınca son dinlenen radyoyu otomatik başlatır.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Switch(
                                                checked = userPreferences.autoResumeRadio,
                                                onCheckedChange = onToggleAutoResumeRadio
                                            )
                                        }
                                        Text("Uzun Yol Mola Hatırlatıcısı", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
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
                            item {
                                var driverNameDraft by remember(userPreferences.driverName) {
                                    mutableStateOf(userPreferences.driverName)
                                }
                                var welcomeMessageDraft by remember(userPreferences.welcomeMessage) {
                                    mutableStateOf(userPreferences.welcomeMessage)
                                }
                                Card(shape = RoundedCornerShape(16.dp)) {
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
                                                    text = "Android Auto'ya bağlanınca Hitap ve karşılama mesajını ayrı ayrı seslendirir.",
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
                                            Text("Esprili Yorum Dene")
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
                            item {
                                var repoDraft by remember(userPreferences.githubUpdateRepo) {
                                    mutableStateOf(userPreferences.githubUpdateRepo)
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
                                            OutlinedButton(
                                                onClick = { onSaveUpdateRepo(repoDraft) }
                                            ) {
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
                                                Text("Güncelleme Kontrol Et", maxLines = 1)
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
                                                            onClick = {
                                                                AppUpdateChecker.openUpdateTarget(context, info)
                                                            },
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
                            item {
                                Card(shape = RoundedCornerShape(16.dp)) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Save,
                                                contentDescription = null,
                                                tint = accents.emerald
                                            )
                                            Column {
                                                Text(
                                                    text = "Tek Tuş Yedekle & Geri Yükle",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "Ayarlar, araç bilgisi, favoriler ve M3U/özel kanallar tek dosyada",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
                                                    exportBackupLauncher.launch("YolDostu_Yedek_$stamp.json")
                                                },
                                                enabled = backupUiState !is BackupUiState.Working,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("export_backup_button")
                                            ) {
                                                Icon(Icons.Rounded.Save, contentDescription = null)
                                                Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                                                Text("Yedekle", maxLines = 1)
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
                                                Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                                                Text("Geri Yükle", maxLines = 1)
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
                            item { Spacer(modifier = Modifier.height(16.dp)) }
                        }
                    }
                }
            }
        }
    }

    if (showAddReminderDialog) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Bakım") }
        var daysStr by remember { mutableStateOf("30") }
        var kmStr by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddReminderDialog = false },
            title = { Text("Yeni Bakım / Muayene Hatırlatıcısı") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Bakım", "Muayene", "Lastik", "Sigorta", "MTV").forEach { cat ->
                            FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Başlık (ör. Yağ & Filtre Değişimi)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = daysStr,
                        onValueChange = { daysStr = it },
                        label = { Text("Kaç gün sonra (opsiyonel)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = kmStr,
                        onValueChange = { kmStr = it },
                        label = { Text("Hedef Kilometre (opsiyonel)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalTitle = title.trim().ifBlank { "$category Hatırlatması" }
                        onAddReminder(finalTitle, category, daysStr.toIntOrNull(), kmStr.toIntOrNull())
                        showAddReminderDialog = false
                    }
                ) { Text("Kaydet") }
            },
            dismissButton = {
                TextButton(onClick = { showAddReminderDialog = false }) { Text("İptal") }
            }
        )
    }

    if (showAddFuelDialog) {
        var litersStr by remember { mutableStateOf("") }
        var costStr by remember { mutableStateOf("") }
        var odoStr by remember {
            mutableStateOf(
                if (userPreferences.odometerKm > 0) userPreferences.odometerKm.toInt().toString() else ""
            )
        }
        var stationStr by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddFuelDialog = false },
            title = { Text("Yakıt / Şarj Kaydı Ekle") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = litersStr,
                        onValueChange = { litersStr = it },
                        label = { Text("Miktar (${userPreferences.vehicleProfile.fuelType.unitLabel})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = costStr,
                        onValueChange = { costStr = it },
                        label = { Text("Toplam Tutar (₺)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = odoStr,
                        onValueChange = { odoStr = it },
                        label = { Text("Kilometre (opsiyonel)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = stationStr,
                        onValueChange = { stationStr = it },
                        label = { Text("İstasyon (ör. Opet / ZES)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val l = litersStr.replace(',', '.').toDoubleOrNull() ?: 0.0
                        val c = costStr.replace(',', '.').toDoubleOrNull() ?: 0.0
                        if (l > 0.0 && c > 0.0) {
                            onAddFuelLog(l, c, odoStr.toIntOrNull(), stationStr.trim())
                            showAddFuelDialog = false
                        }
                    }
                ) { Text("Kaydet") }
            },
            dismissButton = {
                TextButton(onClick = { showAddFuelDialog = false }) { Text("İptal") }
            }
        )
    }

    if (showOdometerDialog) {
        var kmInput by remember { mutableStateOf(userPreferences.odometerKm.toInt().toString()) }
        AlertDialog(
            onDismissRequest = { showOdometerDialog = false },
            title = { Text("Araç Kilometresini Güncelle") },
            text = {
                OutlinedTextField(
                    value = kmInput,
                    onValueChange = { kmInput = it },
                    label = { Text("Güncel Km") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        kmInput.toDoubleOrNull()?.let { onUpdateOdometerKm(it) }
                        showOdometerDialog = false
                    }
                ) { Text("Güncelle") }
            },
            dismissButton = {
                TextButton(onClick = { showOdometerDialog = false }) { Text("İptal") }
            }
        )
    }
}

@Composable
private fun SavedPlaceCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    address: String?,
    hasCoords: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    onSaveHere: () -> Unit,
    onClear: () -> Unit,
    onNavigate: (() -> Unit)?
) {
    Card(shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = accent)
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            Text(
                text = address ?: "Henüz kaydedilmedi",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onSaveHere, enabled = hasCoords) {
                    Text("Mevcut Konum")
                }
                if (onNavigate != null) {
                    OutlinedButton(onClick = onNavigate) {
                        Icon(Icons.Rounded.Directions, contentDescription = null)
                        Text("Git")
                    }
                    TextButton(onClick = onClear) {
                        Text("Sil")
                    }
                }
            }
        }
    }
}
