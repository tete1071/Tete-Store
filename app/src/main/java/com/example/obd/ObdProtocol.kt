package com.example.obd

import com.example.data.local.FuelType
import com.example.data.local.ObdShiftMode
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure, unit-testable ELM327 AT / OBD-II Mode 01 & Mode 03 response parsers.
 */
object ObdProtocol {

    private val NON_HEX_CLEAN = Regex("[^0-9A-Fa-f]")
    private val VOLTAGE_REGEX = Regex("(\\d{1,2}\\.\\d{1,2})")

    /**
     * Normalizes an ELM327 response line by removing whitespace, prompts, and echo noise,
     * returning null if the adapter reported NO DATA / ERROR / UNABLE TO CONNECT.
     */
    fun normalizeResponse(raw: String): String? {
        val upper = raw.uppercase(Locale.US)
            .replace("\r", " ")
            .replace("\n", " ")
            .replace(">", " ")
            .trim()
        if (upper.isBlank()) return null
        if (
            "NO DATA" in upper ||
            "UNABLE TO CONNECT" in upper ||
            "BUS INIT: ...ERROR" in upper ||
            "CAN ERROR" in upper ||
            "STOPPED" in upper ||
            upper == "?" ||
            upper == "ERROR"
        ) {
            return null
        }
        return upper
    }

    /**
     * Extracts payload bytes after a Mode 01 header like "41 0C" or "410C".
     */
    fun extractMode01Bytes(raw: String, pidHex: String): IntArray? {
        val clean = normalizeResponse(raw) ?: return null
        val hexOnly = clean.replace(NON_HEX_CLEAN, "")
        val header = "41${pidHex.uppercase(Locale.US)}"
        val idx = hexOnly.indexOf(header)
        if (idx < 0) return null
        val payloadHex = hexOnly.substring(idx + header.length)
        if (payloadHex.length < 2) return null
        val count = payloadHex.length / 2
        return IntArray(count) { i ->
            payloadHex.substring(i * 2, i * 2 + 2).toInt(16)
        }
    }

    /** PID 010C: Engine RPM = ((A * 256) + B) / 4 */
    fun parseRpm(raw: String): Int? {
        val b = extractMode01Bytes(raw, "0C") ?: return null
        if (b.size < 2) return null
        val rpm = ((b[0] * 256) + b[1]) / 4
        return rpm.takeIf { it in 0..16_000 }
    }

    /** PID 010D: Vehicle Speed (km/h) = A */
    fun parseSpeedKmh(raw: String): Int? {
        val b = extractMode01Bytes(raw, "0D") ?: return null
        return b[0].takeIf { it in 0..320 }
    }

    /** PID 0105: Coolant Temperature (°C) = A - 40 */
    fun parseCoolantTempC(raw: String): Int? {
        val b = extractMode01Bytes(raw, "05") ?: return null
        val temp = b[0] - 40
        return temp.takeIf { it in -40..215 }
    }

    /** PID 010F: Intake Air Temperature (°C) = A - 40 */
    fun parseIntakeTempC(raw: String): Int? {
        val b = extractMode01Bytes(raw, "0F") ?: return null
        val temp = b[0] - 40
        return temp.takeIf { it in -40..215 }
    }

    /** PID 0111: Throttle Position (%) = A * 100 / 255 */
    fun parseThrottlePct(raw: String): Float? {
        val b = extractMode01Bytes(raw, "11") ?: return null
        return (b[0] * 100f / 255f).coerceIn(0f, 100f)
    }

    /** PID 0104: Calculated Engine Load (%) = A * 100 / 255 */
    fun parseEngineLoadPct(raw: String): Float? {
        val b = extractMode01Bytes(raw, "04") ?: return null
        return (b[0] * 100f / 255f).coerceIn(0f, 100f)
    }

    /** PID 0110: MAF Air Flow Rate (g/s) = ((A * 256) + B) / 100 */
    fun parseMafGramsPerSec(raw: String): Float? {
        val b = extractMode01Bytes(raw, "10") ?: return null
        if (b.size < 2) return null
        val maf = ((b[0] * 256) + b[1]) / 100f
        return maf.takeIf { it in 0f..655.35f }
    }

    /** PID 012F: Fuel Tank Level Input (%) = A * 100 / 255 */
    fun parseFuelLevelPct(raw: String): Float? {
        val b = extractMode01Bytes(raw, "2F") ?: return null
        return (b[0] * 100f / 255f).coerceIn(0f, 100f)
    }

    /** PID 0142: Control Module Voltage (V) = ((A * 256) + B) / 1000 */
    fun parseControlModuleVoltage(raw: String): Float? {
        val b = extractMode01Bytes(raw, "42") ?: return null
        if (b.size < 2) return null
        val volts = ((b[0] * 256) + b[1]) / 1000f
        return volts.takeIf { it in 5f..25f }
    }

    /** ELM327 ATRV: e.g. "12.6V" or "14.2V" */
    fun parseAtVoltage(raw: String): Float? {
        val clean = normalizeResponse(raw) ?: return null
        val match = VOLTAGE_REGEX.find(clean) ?: return null
        val volts = match.groupValues[1].toFloatOrNull() ?: return null
        return volts.takeIf { it in 5f..25f }
    }

    /** PID 011F: Run time since engine start (seconds) = A * 256 + B */
    fun parseEngineRuntimeSec(raw: String): Int? {
        val b = extractMode01Bytes(raw, "1F") ?: return null
        if (b.size < 2) return null
        return (b[0] * 256) + b[1]
    }

    /** PID 0131: Distance traveled since codes cleared (km) = A * 256 + B */
    fun parseDistanceSinceClearKm(raw: String): Int? {
        val b = extractMode01Bytes(raw, "31") ?: return null
        if (b.size < 2) return null
        return (b[0] * 256) + b[1]
    }

    /** PID 015E: Engine Fuel Rate (L/h) = ((A * 256) + B) / 20 */
    fun parseFuelRateLph(raw: String): Float? {
        val b = extractMode01Bytes(raw, "5E") ?: return null
        if (b.size < 2) return null
        val rate = ((b[0] * 256) + b[1]) / 20f
        return rate.takeIf { it in 0f..3212.75f }
    }

    /**
     * Mode 03: Parses stored Diagnostic Trouble Codes (P/C/B/U).
     * Handles both single-frame ("43 01 33 00 00 00 00") and multi-frame CAN/ISO responses.
     */
    fun parseMode03Dtcs(raw: String): List<String> {
        val clean = normalizeResponse(raw) ?: return emptyList()
        val lines = raw.uppercase(Locale.US)
            .split('\r', '\n')
            .map { it.replace(">", "").trim() }
            .filter { it.isNotBlank() && "SEARCHING" !in it && "NO DATA" !in it }

        val hexStream = StringBuilder()
        var foundHeader = false
        for (line in lines) {
            val hex = line.replace(NON_HEX_CLEAN, "")
            val idx = hex.indexOf("43")
            if (!foundHeader && idx >= 0) {
                foundHeader = true
                // Skip optional ISO 15765 DTC count byte only when response length is odd pair count
                val after43 = hex.substring(idx + 2)
                if (after43.length >= 6 && after43.length % 4 == 2) {
                    hexStream.append(after43.substring(2))
                } else {
                    hexStream.append(after43)
                }
            } else if (foundHeader && hex.isNotBlank()) {
                hexStream.append(hex)
            }
        }

        val combined = hexStream.toString()
        val codes = LinkedHashSet<String>()
        var offset = 0
        while (offset + 4 <= combined.length) {
            val chunk = combined.substring(offset, offset + 4)
            offset += 4
            if (chunk == "0000") continue
            val firstNibble = chunk[0].digitToIntOrNull(16) ?: continue
            val prefix = when ((firstNibble shr 2) and 0x3) {
                0 -> 'P'
                1 -> 'C'
                2 -> 'B'
                else -> 'U'
            }
            val secondDigit = firstNibble and 0x3
            codes.add("$prefix$secondDigit${chunk.substring(1)}")
        }
        return codes.toList()
    }
}

/**
 * Computes real fuel flow, L/100km, trip fuel/cost, eco-driving score (0-100), and shift advice
 * from live OBD-II snapshots.
 */
class ObdEcoScoreCalculator {

    private var lastSampleMillis: Long = 0L
    private var prevSpeedKmh: Float? = null
    private var prevThrottlePct: Float? = null
    private var tripDistanceKm: Double = 0.0
    private var tripFuelLiters: Double = 0.0
    private var harshAccelCount: Int = 0
    private var hardBrakeCount: Int = 0
    private var highRpmCount: Int = 0
    private var penaltyPoints: Double = 0.0
    private var lastHarshEventMillis: Long = 0L
    private var lastHighRpmMillis: Long = 0L

    fun reset() {
        lastSampleMillis = 0L
        prevSpeedKmh = null
        prevThrottlePct = null
        tripDistanceKm = 0.0
        tripFuelLiters = 0.0
        harshAccelCount = 0
        hardBrakeCount = 0
        highRpmCount = 0
        penaltyPoints = 0.0
        lastHarshEventMillis = 0L
        lastHighRpmMillis = 0L
    }

    fun update(
        snapshot: ObdSnapshot,
        fuelType: FuelType,
        pricePerUnit: Double,
        shiftMode: ObdShiftMode,
        ecoShiftRpm: Int,
        sportShiftRpm: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): ObdEcoMetrics {
        val dtSec = if (lastSampleMillis > 0L) {
            ((nowMillis - lastSampleMillis) / 1000.0).coerceIn(0.0, 5.0)
        } else {
            0.0
        }
        lastSampleMillis = nowMillis

        // 1. Live fuel rate (L/h): prefer direct PID 015E, otherwise derive from MAF (0110)
        val fuelRateLph: Float? = snapshot.fuelRateLph ?: snapshot.mafGramsPerSec?.let { maf ->
            val (afr, densityGramsPerLiter) = when (fuelType) {
                FuelType.DIESEL -> 14.5f to 832f
                FuelType.LPG -> 15.5f to 540f
                else -> 14.7f to 745f
            }
            ((maf * 3600f) / (afr * densityGramsPerLiter)).coerceIn(0f, 120f)
        }

        val speedKmh = snapshot.speedKmh?.toFloat()
        val instantL100: Float? = if (fuelRateLph != null && speedKmh != null && speedKmh >= 5f) {
            ((fuelRateLph / speedKmh) * 100f).coerceIn(0f, 45f)
        } else {
            null
        }

        // 2. Integrate trip distance and consumed liters
        if (dtSec > 0.0) {
            if (speedKmh != null && speedKmh >= 1f) {
                tripDistanceKm += (speedKmh * (dtSec / 3600.0))
            }
            if (fuelRateLph != null) {
                tripFuelLiters += (fuelRateLph * (dtSec / 3600.0))
            }
        }

        // 3. Smooth throttle / braking / high-RPM penalties (cooldown-gated)
        val prevSpd = prevSpeedKmh
        val prevThr = prevThrottlePct
        if (dtSec >= 0.25 && speedKmh != null && prevSpd != null) {
            val accelKmhPerSec = (speedKmh - prevSpd) / dtSec.toFloat()
            val thrDelta = if (snapshot.throttlePct != null && prevThr != null) {
                snapshot.throttlePct - prevThr
            } else {
                0f
            }
            if (nowMillis - lastHarshEventMillis >= 4_000L) {
                if (accelKmhPerSec > 10.5f || (thrDelta > 32f && speedKmh > 12f)) {
                    harshAccelCount += 1
                    penaltyPoints += 4.5
                    lastHarshEventMillis = nowMillis
                } else if (accelKmhPerSec < -12.0f) {
                    hardBrakeCount += 1
                    penaltyPoints += 5.0
                    lastHarshEventMillis = nowMillis
                }
            }
        }

        val targetShiftRpm = if (shiftMode == ObdShiftMode.SPORT) sportShiftRpm else ecoShiftRpm
        val rpm = snapshot.rpm
        val shiftAdvice = when {
            rpm == null || rpm < 900 -> ObdShiftAdvice.NONE
            rpm >= (targetShiftRpm + 750).coerceAtMost(6900) -> ObdShiftAdvice.REDLINE
            rpm >= targetShiftRpm -> ObdShiftAdvice.SHIFT_UP
            rpm in (targetShiftRpm - 600) until targetShiftRpm -> ObdShiftAdvice.OPTIMAL
            else -> ObdShiftAdvice.NONE
        }

        if (rpm != null && rpm > ecoShiftRpm + 1100 && shiftMode == ObdShiftMode.ECO && nowMillis - lastHighRpmMillis >= 6_000L) {
            highRpmCount += 1
            penaltyPoints += 2.5
            lastHighRpmMillis = nowMillis
        }

        // Slight recovery for steady cruising
        if (speedKmh != null && speedKmh in 45f..100f && abs((snapshot.throttlePct ?: 25f) - (prevThr ?: 25f)) < 5f && dtSec > 0.0) {
            penaltyPoints = (penaltyPoints - dtSec * 0.12).coerceAtLeast(0.0)
        }

        prevSpeedKmh = speedKmh
        prevThrottlePct = snapshot.throttlePct

        val avgL100 = if (tripDistanceKm >= 0.25 && tripFuelLiters > 0.0) {
            ((tripFuelLiters / tripDistanceKm) * 100.0).toFloat().coerceIn(0f, 45f)
        } else {
            null
        }
        val score = (100.0 - penaltyPoints).roundToInt().coerceIn(15, 100)
        val cost = tripFuelLiters * pricePerUnit

        return ObdEcoMetrics(
            instantLPer100Km = instantL100,
            instantLPerHour = fuelRateLph,
            avgLPer100Km = avgL100,
            tripFuelLiters = tripFuelLiters,
            tripFuelCostTl = cost,
            tripDistanceKm = tripDistanceKm,
            ecoScore = score,
            harshAccelCount = harshAccelCount,
            hardBrakeCount = hardBrakeCount,
            highRpmCount = highRpmCount,
            shiftAdvice = shiftAdvice
        )
    }

    fun buildTripSummary(metrics: ObdEcoMetrics): String? {
        if (metrics.tripDistanceKm < 0.3) return null
        val dist = String.format(Locale.forLanguageTag("tr-TR"), "%.1f km", metrics.tripDistanceKm)
        val parts = mutableListOf("OBD sürüş özeti: $dist")
        metrics.avgLPer100Km?.let {
            parts.add("ortalama ${String.format(Locale.forLanguageTag("tr-TR"), "%.1f", it)} litre")
        }
        if (metrics.tripFuelCostTl >= 1.0) {
            parts.add("yaklaşık ${metrics.tripFuelCostTl.roundToInt()} TL")
        }
        parts.add("eko skor ${metrics.ecoScore}")
        return parts.joinToString(", ") + "."
    }
}

/**
 * Evaluates live OBD telemetry against safety thresholds with per-alert cooldowns.
 */
class ObdAlertEvaluator {

    private val lastAlertMillis = HashMap<ObdAlertType, Long>()
    private var nextId = 1L

    fun reset() {
        lastAlertMillis.clear()
    }

    fun evaluate(
        snapshot: ObdSnapshot,
        coolantAlertC: Int,
        lowVoltageAlert: Double,
        fuelLowAlertPct: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): ObdAlert? {
        val coolant = snapshot.coolantTempC
        if (coolant != null && coolant >= coolantAlertC && canFire(ObdAlertType.OVERHEATING, nowMillis, 45_000L)) {
            return create(
                ObdAlertType.OVERHEATING,
                ObdAlertSeverity.CRITICAL,
                "Hararet Uyarısı",
                "Motor suyu sıcaklığı $coolant dereceye ulaştı. Mümkünse güvenli bir yerde durup soğumasını bekleyin.",
                nowMillis
            )
        }

        val voltage = snapshot.batteryVoltage
        if (voltage != null && voltage <= lowVoltageAlert.toFloat() && canFire(ObdAlertType.LOW_VOLTAGE, nowMillis, 90_000L)) {
            val formatted = String.format(Locale.forLanguageTag("tr-TR"), "%.1f", voltage)
            return create(
                ObdAlertType.LOW_VOLTAGE,
                ObdAlertSeverity.WARNING,
                "Akü Voltajı Düşük",
                "Akü voltajı $formatted volt seviyesinde. Şarj sistemini ve aküyü kontrol ettirin.",
                nowMillis
            )
        }

        val rpm = snapshot.rpm
        if (coolant != null && coolant < 60 && rpm != null && rpm >= 3600 && canFire(ObdAlertType.COLD_HIGH_RPM, nowMillis, 40_000L)) {
            return create(
                ObdAlertType.COLD_HIGH_RPM,
                ObdAlertSeverity.WARNING,
                "Motor Soğuk — Yüksek Devir",
                "Motor henüz $coolant derecede, ısınana kadar devri düşük tutmanız motor sağlığını korur.",
                nowMillis
            )
        }

        val fuelPct = snapshot.fuelLevelPct
        if (fuelPct != null && fuelPct <= fuelLowAlertPct.toFloat() && canFire(ObdAlertType.LOW_FUEL, nowMillis, 8 * 60_000L)) {
            return create(
                ObdAlertType.LOW_FUEL,
                ObdAlertSeverity.INFO,
                "Yakıt Seviyesi Düşük",
                "Yakıt seviyesi yüzde ${fuelPct.roundToInt()} civarına düştü. Yakındaki istasyonları kontrol edelim.",
                nowMillis
            )
        }

        return null
    }

    private fun canFire(type: ObdAlertType, now: Long, cooldownMs: Long): Boolean {
        val prev = lastAlertMillis[type] ?: return true
        return (now - prev) >= cooldownMs
    }

    private fun create(
        type: ObdAlertType,
        severity: ObdAlertSeverity,
        title: String,
        message: String,
        nowMillis: Long
    ): ObdAlert {
        lastAlertMillis[type] = nowMillis
        return ObdAlert(
            id = nextId++,
            type = type,
            severity = severity,
            title = title,
            message = message,
            timestampMillis = nowMillis
        )
    }
}
