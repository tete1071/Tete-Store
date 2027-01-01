package com.example.obd

import com.example.data.local.MaintenanceReminderEntity
import com.example.data.local.ObdConnectionMode
import com.example.data.local.ObdShiftMode
import com.example.data.poi.NearbyPoi

enum class ObdConnectionStatus(val label: String) {
    DISCONNECTED("Bağlı Değil"),
    CONNECTING("Bağlanıyor..."),
    INITIALIZING("ELM327 Hazırlanıyor..."),
    CONNECTED("Bağlı"),
    ERROR("Bağlantı Hatası")
}

enum class ObdShiftAdvice {
    NONE,
    OPTIMAL,
    SHIFT_UP,
    REDLINE
}

enum class ObdAlertType {
    OVERHEATING,
    LOW_VOLTAGE,
    COLD_HIGH_RPM,
    LOW_FUEL,
    MAINTENANCE_DUE,
    LONG_DRIVE_REST
}

enum class ObdAlertSeverity {
    INFO,
    WARNING,
    CRITICAL
}

data class ObdAlert(
    val id: Long,
    val type: ObdAlertType,
    val severity: ObdAlertSeverity,
    val title: String,
    val message: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class ObdPairedDevice(
    val name: String,
    val address: String
)

data class ObdSnapshot(
    val rpm: Int? = null,
    val speedKmh: Int? = null,
    val coolantTempC: Int? = null,
    val throttlePct: Float? = null,
    val engineLoadPct: Float? = null,
    val intakeTempC: Int? = null,
    val mafGramsPerSec: Float? = null,
    val fuelRateLph: Float? = null,
    val fuelLevelPct: Float? = null,
    val batteryVoltage: Float? = null,
    val engineRuntimeSec: Int? = null,
    val distanceSinceClearKm: Int? = null,
    val updatedAtMillis: Long = 0L
) {
    val hasAnyTelemetry: Boolean
        get() = rpm != null || speedKmh != null || coolantTempC != null ||
            batteryVoltage != null || fuelLevelPct != null || engineLoadPct != null
}

data class ObdEcoMetrics(
    val instantLPer100Km: Float? = null,
    val instantLPerHour: Float? = null,
    val avgLPer100Km: Float? = null,
    val tripFuelLiters: Double = 0.0,
    val tripFuelCostTl: Double = 0.0,
    val tripDistanceKm: Double = 0.0,
    val ecoScore: Int = 100,
    val harshAccelCount: Int = 0,
    val hardBrakeCount: Int = 0,
    val highRpmCount: Int = 0,
    val shiftAdvice: ObdShiftAdvice = ObdShiftAdvice.NONE,
    val lastTripSummary: String? = null
)

sealed interface ObdDtcExplanationState {
    data object Idle : ObdDtcExplanationState
    data object Loading : ObdDtcExplanationState
    data class Streaming(val text: String) : ObdDtcExplanationState
    data class Success(val text: String) : ObdDtcExplanationState
    data class Error(val message: String) : ObdDtcExplanationState
}

data class ObdUiState(
    val connectionStatus: ObdConnectionStatus = ObdConnectionStatus.DISCONNECTED,
    val connectionMode: ObdConnectionMode = ObdConnectionMode.BLUETOOTH,
    val connectedDeviceLabel: String? = null,
    val adapterBanner: String? = null,
    val errorMessage: String? = null,
    val snapshot: ObdSnapshot = ObdSnapshot(),
    val ecoMetrics: ObdEcoMetrics = ObdEcoMetrics(),
    val shiftMode: ObdShiftMode = ObdShiftMode.ECO,
    val dtcCodes: List<String> = emptyList(),
    val isReadingDtcs: Boolean = false,
    val dtcExplanationState: ObdDtcExplanationState = ObdDtcExplanationState.Idle,
    val activeAlert: ObdAlert? = null,
    val dueReminders: List<MaintenanceReminderEntity> = emptyList(),
    val suggestedPoi: NearbyPoi? = null,
    val suggestedPoiReason: String? = null
) {
    val isConnected: Boolean
        get() = connectionStatus == ObdConnectionStatus.CONNECTED

    val isBusy: Boolean
        get() = connectionStatus == ObdConnectionStatus.CONNECTING ||
            connectionStatus == ObdConnectionStatus.INITIALIZING
}
