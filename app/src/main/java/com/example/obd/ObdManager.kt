package com.example.obd

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.ai.DrivingContextSnapshot
import com.example.ai.GeminiRoadAssistant
import com.example.data.local.GarageRepository
import com.example.data.local.MaintenanceReminderEntity
import com.example.data.local.ObdConnectionMode
import com.example.data.local.ObdShiftMode
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import com.example.data.poi.NearbyPoi
import com.example.data.poi.OverpassPoiRepository
import com.example.data.poi.PoiCategory
import com.example.data.poi.PoiUiState
import com.example.location.TelemetryStateHolder
import com.example.location.VoiceAlertManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale
import java.util.UUID
import kotlin.math.min
import kotlin.math.roundToInt

private const val TAG = "ObdManager"
private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

/**
 * Manages real ELM327 OBD-II connections over Bluetooth Classic RFCOMM (SPP) or Wi-Fi TCP.
 * Strictly zero mock/simulated data: all telemetry comes directly from the connected adapter.
 */
class ObdManager(
    private val context: Context,
    private val telemetryHolder: TelemetryStateHolder,
    private val voiceAlertManager: VoiceAlertManager,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val garageRepository: GarageRepository,
    private val poiRepository: OverpassPoiRepository,
    private val geminiRoadAssistant: GeminiRoadAssistant
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ioMutex = Mutex()
    private val ecoCalculator = ObdEcoScoreCalculator()
    private val alertEvaluator = ObdAlertEvaluator()

    private val _state = MutableStateFlow(ObdUiState())
    val state: StateFlow<ObdUiState> = _state.asStateFlow()

    @Volatile
    private var btSocket: BluetoothSocket? = null

    @Volatile
    private var wifiSocket: Socket? = null

    @Volatile
    private var inputStream: InputStream? = null

    @Volatile
    private var outputStream: OutputStream? = null

    @Volatile
    private var activePrefs: UserPreferences = UserPreferences()

    private var connectionJob: Job? = null
    private var userRequestedStop = false
    private var lastEngineRuntimeSec: Int? = null
    private var lastDistanceSinceClearKm: Int? = null
    private var lastMaintenanceCheckMillis: Long = 0L
    private var lastLowFuelPoiSuggestMillis: Long = 0L
    private var lastLongDriveRestSuggestMillis: Long = 0L
    private var announcedDueReminderIds = mutableSetOf<Long>()
    private var lastAlertDismissJob: Job? = null

    init {
        scope.launch {
            userPreferencesRepository.preferences.collect { prefs ->
                activePrefs = prefs
                _state.update { current ->
                    current.copy(
                        connectionMode = prefs.obdConnectionMode,
                        shiftMode = prefs.obdShiftMode
                    )
                }
            }
        }
    }

    fun hasBluetoothConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun getPairedBluetoothDevices(): List<ObdPairedDevice> {
        if (!hasBluetoothConnectPermission()) return emptyList()
        val adapter = getBluetoothAdapter() ?: return emptyList()
        if (!adapter.isEnabled) return emptyList()
        return runCatching {
            adapter.bondedDevices.orEmpty()
                .map { device ->
                    ObdPairedDevice(
                        name = device.name?.takeIf { it.isNotBlank() } ?: device.address,
                        address = device.address
                    )
                }
                .sortedBy { it.name.lowercase(Locale.getDefault()) }
        }.getOrDefault(emptyList())
    }

    fun startAutoConnectIfEnabled() {
        scope.launch {
            val prefs = userPreferencesRepository.preferences.first()
            activePrefs = prefs
            if (!prefs.obdAutoConnect) return@launch
            val canConnectBt = prefs.obdConnectionMode == ObdConnectionMode.BLUETOOTH &&
                prefs.obdBluetoothAddress.isNotBlank() &&
                hasBluetoothConnectPermission()
            val canConnectWifi = prefs.obdConnectionMode == ObdConnectionMode.WIFI &&
                prefs.obdWifiHost.isNotBlank()
            if ((canConnectBt || canConnectWifi) && !_state.value.isConnected && !_state.value.isBusy) {
                connect()
            }
        }
    }

    fun connect(
        modeOverride: ObdConnectionMode? = null,
        btAddressOverride: String? = null,
        wifiHostOverride: String? = null,
        wifiPortOverride: Int? = null
    ) {
        userRequestedStop = false
        connectionJob?.cancel()
        connectionJob = scope.launch {
            val prefs = userPreferencesRepository.preferences.first()
            activePrefs = prefs
            val mode = modeOverride ?: prefs.obdConnectionMode
            val btAddress = btAddressOverride?.trim().orEmpty().ifBlank { prefs.obdBluetoothAddress }
            val btName = prefs.obdBluetoothName.ifBlank { btAddress }
            val wifiHost = wifiHostOverride?.trim().orEmpty().ifBlank { prefs.obdWifiHost }
            val wifiPort = wifiPortOverride ?: prefs.obdWifiPort

            var attempt = 0
            while (isActive && !userRequestedStop) {
                try {
                    _state.update {
                        it.copy(
                            connectionStatus = ObdConnectionStatus.CONNECTING,
                            connectionMode = mode,
                            errorMessage = null
                        )
                    }

                    val deviceLabel = openTransport(mode, btAddress, btName, wifiHost, wifiPort)

                    _state.update {
                        it.copy(
                            connectionStatus = ObdConnectionStatus.INITIALIZING,
                            connectedDeviceLabel = deviceLabel
                        )
                    }

                    val banner = initializeElm327()
                    ecoCalculator.reset()
                    alertEvaluator.reset()
                    lastEngineRuntimeSec = null
                    lastDistanceSinceClearKm = null
                    attempt = 0

                    _state.update {
                        it.copy(
                            connectionStatus = ObdConnectionStatus.CONNECTED,
                            connectedDeviceLabel = deviceLabel,
                            adapterBanner = banner,
                            errorMessage = null
                        )
                    }
                    voiceAlertManager.speakExternalRemark("OBD adaptörü bağlandı.")
                    refreshDueReminders(announceNew = true)
                    runPollingLoop()
                    break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    closeSocketsQuietly()
                    telemetryHolder.updateCarHardwareSpeed(null)
                    val msg = friendlyError(e, mode)
                    Log.w(TAG, "OBD connection attempt $attempt failed: ${e.message}")
                    _state.update {
                        it.copy(
                            connectionStatus = ObdConnectionStatus.ERROR,
                            errorMessage = msg,
                            snapshot = ObdSnapshot()
                        )
                    }
                    attempt++
                    if (userRequestedStop || attempt >= 4 || !activePrefs.obdAutoConnect) {
                        break
                    }
                    val backoffMs = min(15_000L, 2_500L * attempt)
                    delay(backoffMs)
                }
            }
        }
    }

    fun disconnect(speakSummary: Boolean = true) {
        userRequestedStop = true
        connectionJob?.cancel()
        connectionJob = null
        val summary = ecoCalculator.buildTripSummary(_state.value.ecoMetrics)
        closeSocketsQuietly()
        telemetryHolder.updateCarHardwareSpeed(null)
        _state.update {
            it.copy(
                connectionStatus = ObdConnectionStatus.DISCONNECTED,
                connectedDeviceLabel = null,
                adapterBanner = null,
                snapshot = ObdSnapshot(),
                ecoMetrics = it.ecoMetrics.copy(
                    instantLPer100Km = null,
                    instantLPerHour = null,
                    shiftAdvice = ObdShiftAdvice.NONE,
                    lastTripSummary = summary ?: it.ecoMetrics.lastTripSummary
                )
            )
        }
        if (speakSummary && summary != null) {
            voiceAlertManager.speakExternalRemark(summary)
        }
    }

    fun toggleShiftMode() {
        val next = if (_state.value.shiftMode == ObdShiftMode.ECO) {
            ObdShiftMode.SPORT
        } else {
            ObdShiftMode.ECO
        }
        scope.launch {
            userPreferencesRepository.setObdShiftMode(next)
        }
    }

    fun dismissActiveAlert() {
        _state.update { it.copy(activeAlert = null) }
    }

    fun dismissSuggestedPoi() {
        _state.update { it.copy(suggestedPoi = null, suggestedPoiReason = null) }
    }

    fun readDtcs() {
        if (!_state.value.isConnected) {
            _state.update {
                it.copy(
                    dtcExplanationState = ObdDtcExplanationState.Error(
                        "Arıza kodu okumak için önce OBD adaptörüne bağlanın."
                    )
                )
            }
            return
        }
        scope.launch {
            _state.update { it.copy(isReadingDtcs = true) }
            try {
                val raw = sendCommand("03", timeoutMs = 4_500L)
                val codes = ObdProtocol.parseMode03Dtcs(raw)
                _state.update {
                    it.copy(
                        dtcCodes = codes,
                        isReadingDtcs = false,
                        dtcExplanationState = if (codes.isEmpty()) {
                            ObdDtcExplanationState.Success("Kayıtlı arıza kodu bulunamadı.")
                        } else {
                            ObdDtcExplanationState.Idle
                        }
                    )
                }
                if (codes.isEmpty()) {
                    voiceAlertManager.speakExternalRemark("Kayıtlı arıza kodu bulunmadı.")
                } else {
                    voiceAlertManager.speakExternalRemark(
                        "${codes.size} adet arıza kodu bulundu: ${codes.take(3).joinToString(", ")}."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "readDtcs failed", e)
                _state.update {
                    it.copy(
                        isReadingDtcs = false,
                        dtcExplanationState = ObdDtcExplanationState.Error("Arıza kodları okunamadı.")
                    )
                }
            }
        }
    }

    fun clearDtcs() {
        if (!_state.value.isConnected) return
        scope.launch {
            _state.update { it.copy(isReadingDtcs = true) }
            try {
                sendCommand("04", timeoutMs = 4_500L)
                _state.update {
                    it.copy(
                        dtcCodes = emptyList(),
                        isReadingDtcs = false,
                        dtcExplanationState = ObdDtcExplanationState.Success("Arıza kodları temizlendi.")
                    )
                }
                voiceAlertManager.speakExternalRemark("Arıza kodları silindi.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "clearDtcs failed", e)
                _state.update {
                    it.copy(
                        isReadingDtcs = false,
                        dtcExplanationState = ObdDtcExplanationState.Error("Arıza kodları silinemedi.")
                    )
                }
            }
        }
    }

    fun explainDtcsWithGemini(speakAloud: Boolean = true) {
        val codes = _state.value.dtcCodes
        if (codes.isEmpty()) {
            _state.update {
                it.copy(
                    dtcExplanationState = ObdDtcExplanationState.Error("Yorumlanacak arıza kodu yok. Önce tarama yapın.")
                )
            }
            return
        }
        scope.launch {
            _state.update { it.copy(dtcExplanationState = ObdDtcExplanationState.Loading) }
            val telemetry = telemetryHolder.state.value
            val snap = DrivingContextSnapshot(
                driverName = activePrefs.driverName,
                speedKmh = telemetry.currentSpeedKmh.roundToInt(),
                speedLimitKmh = telemetry.speedLimitKmh,
                avgSpeedKmh = telemetry.avgSpeedKmh.roundToInt(),
                distanceKm = telemetry.distanceMeters / 1000.0,
                elapsedMinutes = (telemetry.elapsedSeconds / 60L).toInt(),
                slopePercent = telemetry.roadSlopePercent,
                weatherSummary = null,
                carModel = activePrefs.carModelLabel,
                wittyMode = false
            )
            try {
                val explanation = geminiRoadAssistant.explainDtcCodes(
                    codes = codes,
                    snapshot = snap,
                    coolantTempC = _state.value.snapshot.coolantTempC,
                    batteryVoltage = _state.value.snapshot.batteryVoltage,
                    onPartialText = { partial ->
                        _state.update { it.copy(dtcExplanationState = ObdDtcExplanationState.Streaming(partial)) }
                    }
                )
                if (explanation.isNotBlank()) {
                    _state.update { it.copy(dtcExplanationState = ObdDtcExplanationState.Success(explanation)) }
                    if (speakAloud) {
                        voiceAlertManager.speakExternalRemark(explanation)
                    }
                } else {
                    _state.update {
                        it.copy(dtcExplanationState = ObdDtcExplanationState.Error("AI açıklaması boş döndü."))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "explainDtcsWithGemini failed", e)
                _state.update {
                    it.copy(
                        dtcExplanationState = ObdDtcExplanationState.Error(
                            "Arıza kodu yorumlanamadı. İnternet bağlantısını kontrol edin."
                        )
                    )
                }
            }
        }
    }

    private suspend fun runPollingLoop() {
        var cycle = 0
        while (kotlinx.coroutines.currentCoroutineContext().isActive && !userRequestedStop) {
            val prev = _state.value.snapshot
            val rpm = ObdProtocol.parseRpm(sendCommand("010C"))
            val speed = ObdProtocol.parseSpeedKmh(sendCommand("010D"))
            val throttle = ObdProtocol.parseThrottlePct(sendCommand("0111"))

            // Poll slower PIDs on staggered cycles to keep RPM & speed crisp
            val coolant = if (cycle % 4 == 0) ObdProtocol.parseCoolantTempC(sendCommand("0105")) else prev.coolantTempC
            val engineLoad = if (cycle % 2 == 0) ObdProtocol.parseEngineLoadPct(sendCommand("0104")) else prev.engineLoadPct
            val maf = if (cycle % 2 == 0) ObdProtocol.parseMafGramsPerSec(sendCommand("0110")) else prev.mafGramsPerSec
            val fuelRate = if (cycle % 3 == 0) ObdProtocol.parseFuelRateLph(sendCommand("015E")) else prev.fuelRateLph
            val intake = if (cycle % 8 == 0) ObdProtocol.parseIntakeTempC(sendCommand("010F")) else prev.intakeTempC
            val fuelPct = if (cycle % 10 == 0) ObdProtocol.parseFuelLevelPct(sendCommand("012F")) else prev.fuelLevelPct
            val voltage = if (cycle % 6 == 0) {
                ObdProtocol.parseControlModuleVoltage(sendCommand("0142"))
                    ?: ObdProtocol.parseAtVoltage(sendCommand("ATRV"))
            } else {
                prev.batteryVoltage
            }
            val runtimeSec = if (cycle % 12 == 0) ObdProtocol.parseEngineRuntimeSec(sendCommand("011F")) else prev.engineRuntimeSec
            val distClearKm = if (cycle % 20 == 0) ObdProtocol.parseDistanceSinceClearKm(sendCommand("0131")) else prev.distanceSinceClearKm

            val now = System.currentTimeMillis()
            val updatedSnap = ObdSnapshot(
                rpm = rpm ?: prev.rpm,
                speedKmh = speed ?: prev.speedKmh,
                coolantTempC = coolant,
                throttlePct = throttle ?: prev.throttlePct,
                engineLoadPct = engineLoad,
                intakeTempC = intake,
                mafGramsPerSec = maf,
                fuelRateLph = fuelRate,
                fuelLevelPct = fuelPct,
                batteryVoltage = voltage,
                engineRuntimeSec = runtimeSec,
                distanceSinceClearKm = distClearKm,
                updatedAtMillis = now
            )

            // Upgrade speedometer & 0-100 launch timer with true vehicle speed
            speed?.let { telemetryHolder.updateCarHardwareSpeed(it.toFloat()) }

            val prefs = activePrefs
            val eco = ecoCalculator.update(
                snapshot = updatedSnap,
                fuelType = prefs.vehicleProfile.fuelType,
                pricePerUnit = prefs.vehicleProfile.pricePerUnit,
                shiftMode = prefs.obdShiftMode,
                ecoShiftRpm = prefs.obdShiftRpmEco,
                sportShiftRpm = prefs.obdShiftRpmSport,
                nowMillis = now
            )

            val alert = alertEvaluator.evaluate(
                snapshot = updatedSnap,
                coolantAlertC = prefs.obdCoolantAlertC,
                lowVoltageAlert = prefs.obdLowVoltageAlert,
                fuelLowAlertPct = prefs.obdFuelLowAlertPct,
                nowMillis = now
            )

            _state.update {
                it.copy(
                    snapshot = updatedSnap,
                    ecoMetrics = eco
                )
            }

            if (alert != null) {
                publishAlert(alert)
                if (alert.type == ObdAlertType.LOW_FUEL) {
                    maybeSuggestNearbyPoi(PoiCategory.FUEL, "Yakıt seviyeniz düştü")
                }
            }

            syncEngineHoursAndOdometer(runtimeSec, distClearKm, now)

            if (cycle % 25 == 0) {
                val elapsedMin = (telemetryHolder.state.value.elapsedSeconds / 60L).toInt()
                if (elapsedMin >= prefs.breakReminderMinutes) {
                    maybeSuggestLongDriveRest(elapsedMin, now)
                }
            }

            cycle++
            delay(320L)
        }
    }

    private suspend fun syncEngineHoursAndOdometer(
        runtimeSec: Int?,
        distClearKm: Int?,
        nowMillis: Long
    ) {
        if (runtimeSec != null) {
            val prevRun = lastEngineRuntimeSec
            if (prevRun != null && runtimeSec > prevRun && (runtimeSec - prevRun) < 600) {
                userPreferencesRepository.addObdEngineHours((runtimeSec - prevRun) / 3600.0)
            }
            lastEngineRuntimeSec = runtimeSec
        }
        if (distClearKm != null) {
            val prevDist = lastDistanceSinceClearKm
            if (prevDist != null && distClearKm > prevDist && (distClearKm - prevDist) < 50) {
                val deltaKm = (distClearKm - prevDist).toDouble()
                userPreferencesRepository.incrementOdometerMeters(deltaKm * 1000.0)
            }
            lastDistanceSinceClearKm = distClearKm
        }
        if (nowMillis - lastMaintenanceCheckMillis >= 60_000L) {
            lastMaintenanceCheckMillis = nowMillis
            refreshDueReminders(announceNew = true)
        }
    }

    private suspend fun refreshDueReminders(announceNew: Boolean) {
        val odoKm = activePrefs.odometerKm
        val now = System.currentTimeMillis()
        val all = runCatching { garageRepository.getRemindersOnce() }.getOrDefault(emptyList())
        val due = all.filter { reminder ->
            !reminder.isCompleted && (
                (reminder.dueOdometerKm != null && odoKm > 0 && odoKm >= reminder.dueOdometerKm - 300) ||
                    (reminder.dueDateMillis != null && reminder.dueDateMillis <= now + 3 * 24 * 60 * 60_000L)
                )
        }
        _state.update { it.copy(dueReminders = due) }

        if (announceNew) {
            val fresh = due.firstOrNull { announcedDueReminderIds.add(it.id) }
            if (fresh != null) {
                val reason = if (fresh.dueOdometerKm != null && odoKm >= fresh.dueOdometerKm) {
                    "kilometresi doldu"
                } else {
                    "zamanı yaklaşıyor"
                }
                publishAlert(
                    ObdAlert(
                        id = System.currentTimeMillis(),
                        type = ObdAlertType.MAINTENANCE_DUE,
                        severity = ObdAlertSeverity.INFO,
                        title = "Bakım Hatırlatması",
                        message = "${fresh.title} için $reason."
                    )
                )
            }
        }
    }

    private suspend fun maybeSuggestLongDriveRest(elapsedMinutes: Int, nowMillis: Long) {
        if (nowMillis - lastLongDriveRestSuggestMillis < 45 * 60_000L) return
        lastLongDriveRestSuggestMillis = nowMillis
        maybeSuggestNearbyPoi(
            category = PoiCategory.REST,
            reason = "$elapsedMinutes dakikadır yoldasınız, kısa bir mola iyi gelebilir"
        )
    }

    private suspend fun maybeSuggestNearbyPoi(category: PoiCategory, reason: String) {
        val now = System.currentTimeMillis()
        if (category == PoiCategory.FUEL && now - lastLowFuelPoiSuggestMillis < 12 * 60_000L) return
        if (category == PoiCategory.FUEL) lastLowFuelPoiSuggestMillis = now

        val loc = telemetryHolder.state.value
        val lat = loc.lastLatitude ?: return
        val lon = loc.lastLongitude ?: return

        runCatching { poiRepository.fetchNearbyPois(lat, lon) }
        val items = (poiRepository.state.value as? PoiUiState.Success)?.items.orEmpty()
        val nearest = items.firstOrNull { it.category == category } ?: return
        val km = String.format(Locale.forLanguageTag("tr-TR"), "%.1f", nearest.distanceMeters / 1000.0)
        _state.update {
            it.copy(
                suggestedPoi = nearest,
                suggestedPoiReason = "$reason • ${nearest.name} ($km km)"
            )
        }
        voiceAlertManager.speakExternalRemark("$reason. En yakın ${category.label.lowercase(Locale.forLanguageTag("tr-TR"))}: ${nearest.name}, yaklaşık $km kilometre.")
    }

    private fun publishAlert(alert: ObdAlert) {
        _state.update { it.copy(activeAlert = alert) }
        voiceAlertManager.speakExternalRemark(alert.message)
        lastAlertDismissJob?.cancel()
        lastAlertDismissJob = scope.launch {
            delay(if (alert.severity == ObdAlertSeverity.CRITICAL) 12_000L else 8_000L)
            _state.update { current ->
                if (current.activeAlert?.id == alert.id) current.copy(activeAlert = null) else current
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun openTransport(
        mode: ObdConnectionMode,
        btAddress: String,
        btName: String,
        wifiHost: String,
        wifiPort: Int
    ): String = withContext(Dispatchers.IO) {
        closeSocketsQuietly()
        when (mode) {
            ObdConnectionMode.BLUETOOTH -> {
                if (!hasBluetoothConnectPermission()) {
                    throw SecurityException("Bluetooth izni verilmedi.")
                }
                if (btAddress.isBlank()) {
                    throw IllegalStateException("Ayarlardan eşleşmiş bir ELM327 cihazı seçin.")
                }
                val adapter = getBluetoothAdapter()
                    ?: throw IllegalStateException("Bu cihazda Bluetooth desteği bulunamadı.")
                if (!adapter.isEnabled) {
                    throw IllegalStateException("Bluetooth kapalı. Lütfen açıp tekrar deneyin.")
                }
                val device = adapter.getRemoteDevice(btAddress)
                runCatching { adapter.cancelDiscovery() }
                val socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                btSocket = socket
                socket.connect()
                inputStream = socket.inputStream
                outputStream = socket.outputStream
                btName.ifBlank { device.name ?: btAddress }
            }

            ObdConnectionMode.WIFI -> {
                val socket = Socket()
                wifiSocket = socket
                socket.connect(InetSocketAddress(wifiHost, wifiPort), 5_000)
                socket.soTimeout = 3_500
                inputStream = socket.getInputStream()
                outputStream = socket.getOutputStream()
                "$wifiHost:$wifiPort"
            }
        }
    }

    private suspend fun initializeElm327(): String {
        val banner = sendCommand("ATZ", timeoutMs = 4_000L).trim().take(48)
        delay(250L)
        sendCommand("ATE0")
        sendCommand("ATL0")
        sendCommand("ATS0")
        sendCommand("ATH0")
        sendCommand("ATSP0", timeoutMs = 4_000L)
        // Warm up bus protocol search
        sendCommand("0100", timeoutMs = 5_000L)
        return banner.ifBlank { "ELM327" }
    }

    private suspend fun sendCommand(command: String, timeoutMs: Long = 2_200L): String =
        ioMutex.withLock {
            withContext(Dispatchers.IO) {
                val out = outputStream ?: throw IllegalStateException("OBD bağlantısı kapalı")
                val input = inputStream ?: throw IllegalStateException("OBD bağlantısı kapalı")
                // Drain stale bytes if any
                while (input.available() > 0) {
                    input.read()
                }
                out.write((command.trim() + "\r").toByteArray(Charsets.US_ASCII))
                out.flush()

                val sb = StringBuilder()
                val start = System.currentTimeMillis()
                while (System.currentTimeMillis() - start < timeoutMs) {
                    if (input.available() > 0) {
                        val b = input.read()
                        if (b == -1) break
                        val ch = b.toChar()
                        if (ch == '>') break
                        sb.append(ch)
                    } else {
                        delay(18L)
                    }
                }
                sb.toString().trim()
            }
        }

    private fun closeSocketsQuietly() {
        runCatching { inputStream?.close() }
        runCatching { outputStream?.close() }
        runCatching { btSocket?.close() }
        runCatching { wifiSocket?.close() }
        inputStream = null
        outputStream = null
        btSocket = null
        wifiSocket = null
    }

    private fun getBluetoothAdapter(): BluetoothAdapter? {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter
    }

    private fun friendlyError(e: Exception, mode: ObdConnectionMode): String {
        val raw = e.message.orEmpty()
        return when {
            e is SecurityException -> "Bluetooth izni gerekli. Ayarlardan izin verin."
            raw.contains("Ayarlardan", ignoreCase = true) ||
                raw.contains("Bluetooth", ignoreCase = true) -> raw
            mode == ObdConnectionMode.WIFI -> "Wi-Fi adaptörüne ($raw) ulaşılamadı. Cihazın OBD ağına bağlı olduğunu kontrol edin."
            else -> "OBD adaptörüne bağlanılamadı. Kontak açık ve cihaz eşleşmiş olmalı."
        }
    }
}
