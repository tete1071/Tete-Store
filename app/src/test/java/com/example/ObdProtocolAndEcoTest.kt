package com.example

import com.example.data.local.FuelType
import com.example.data.local.ObdShiftMode
import com.example.obd.ObdAlertEvaluator
import com.example.obd.ObdAlertSeverity
import com.example.obd.ObdAlertType
import com.example.obd.ObdEcoScoreCalculator
import com.example.obd.ObdProtocol
import com.example.obd.ObdShiftAdvice
import com.example.obd.ObdSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObdProtocolAndEcoTest {

    @Test
    fun parsesCoreMode01PidsAndAtVoltage() {
        assertEquals(1750, ObdProtocol.parseRpm("41 0C 1B 58"))
        assertEquals(82, ObdProtocol.parseSpeedKmh("41 0D 52"))
        assertEquals(90, ObdProtocol.parseCoolantTempC("41 05 82"))
        assertEquals(25, ObdProtocol.parseIntakeTempC("41 0F 41"))
        assertEquals(50.0f, ObdProtocol.parseThrottlePct("41 11 80")!!, 0.5f)
        assertEquals(25.0f, ObdProtocol.parseEngineLoadPct("41 04 40")!!, 0.5f)
        assertEquals(12.34f, ObdProtocol.parseMafGramsPerSec("41 10 04 D2")!!, 0.01f)
        assertEquals(50.0f, ObdProtocol.parseFuelLevelPct("41 2F 80")!!, 0.5f)
        assertEquals(13.8f, ObdProtocol.parseControlModuleVoltage("41 42 35 E8")!!, 0.01f)
        assertEquals(14.1f, ObdProtocol.parseAtVoltage("14.1V\r>")!!, 0.01f)
        assertEquals(300, ObdProtocol.parseEngineRuntimeSec("41 1F 01 2C"))
        assertEquals(1024, ObdProtocol.parseDistanceSinceClearKm("41 31 04 00"))
        assertEquals(4.5f, ObdProtocol.parseFuelRateLph("41 5E 00 5A")!!, 0.01f)
        assertNull(ObdProtocol.parseRpm("NO DATA"))
        assertNull(ObdProtocol.parseSpeedKmh("UNABLE TO CONNECT"))
    }

    @Test
    fun parsesMode03DtcsAcrossAllPrefixes() {
        val singleFrame = ObdProtocol.parseMode03Dtcs("43 01 33 03 00 00 00")
        assertEquals(listOf("P0133", "P0300"), singleFrame)

        val multiPrefix = ObdProtocol.parseMode03Dtcs("43 41 20 81 05 C1 00")
        assertEquals(listOf("C0120", "B0105", "U0100"), multiPrefix)

        assertTrue(ObdProtocol.parseMode03Dtcs("43 00 00 00 00 00 00").isEmpty())
    }

    @Test
    fun ecoCalculatorTracksFuelConsumptionAndShiftAdvice() {
        val calc = ObdEcoScoreCalculator()
        val first = calc.update(
            snapshot = ObdSnapshot(rpm = 2700, speedKmh = 90, throttlePct = 28f, fuelRateLph = 6.3f),
            fuelType = FuelType.GASOLINE,
            pricePerUnit = 46.5,
            shiftMode = ObdShiftMode.ECO,
            ecoShiftRpm = 2600,
            sportShiftRpm = 5200,
            nowMillis = 10_000L
        )
        assertEquals(7.0f, first.instantLPer100Km!!, 0.1f)
        assertEquals(ObdShiftAdvice.SHIFT_UP, first.shiftAdvice)

        val second = calc.update(
            snapshot = ObdSnapshot(rpm = 6050, speedKmh = 100, throttlePct = 70f, fuelRateLph = 12.0f),
            fuelType = FuelType.GASOLINE,
            pricePerUnit = 46.5,
            shiftMode = ObdShiftMode.SPORT,
            ecoShiftRpm = 2600,
            sportShiftRpm = 5200,
            nowMillis = 12_000L
        )
        assertEquals(ObdShiftAdvice.REDLINE, second.shiftAdvice)
        assertTrue(second.tripDistanceKm > 0.05)
        assertTrue(second.tripFuelLiters > 0.005)
        assertTrue(second.tripFuelCostTl > 0.2)
    }

    @Test
    fun alertEvaluatorEnforcesThresholdsAndCooldowns() {
        val evaluator = ObdAlertEvaluator()

        val overheat = evaluator.evaluate(
            snapshot = ObdSnapshot(coolantTempC = 106, batteryVoltage = 13.8f, rpm = 2100),
            coolantAlertC = 103,
            lowVoltageAlert = 11.8,
            fuelLowAlertPct = 15,
            nowMillis = 100_000L
        )
        assertNotNull(overheat)
        assertEquals(ObdAlertType.OVERHEATING, overheat!!.type)
        assertEquals(ObdAlertSeverity.CRITICAL, overheat.severity)

        // Suppressed within cooldown
        val suppressed = evaluator.evaluate(
            snapshot = ObdSnapshot(coolantTempC = 107, batteryVoltage = 13.8f, rpm = 2100),
            coolantAlertC = 103,
            lowVoltageAlert = 11.8,
            fuelLowAlertPct = 15,
            nowMillis = 110_000L
        )
        assertNull(suppressed)

        val lowVolt = evaluator.evaluate(
            snapshot = ObdSnapshot(coolantTempC = 88, batteryVoltage = 11.4f, rpm = 1200),
            coolantAlertC = 103,
            lowVoltageAlert = 11.8,
            fuelLowAlertPct = 15,
            nowMillis = 120_000L
        )
        assertEquals(ObdAlertType.LOW_VOLTAGE, lowVolt?.type)

        val coldHighRpm = evaluator.evaluate(
            snapshot = ObdSnapshot(coolantTempC = 42, batteryVoltage = 13.9f, rpm = 4100),
            coolantAlertC = 103,
            lowVoltageAlert = 11.8,
            fuelLowAlertPct = 15,
            nowMillis = 130_000L
        )
        assertEquals(ObdAlertType.COLD_HIGH_RPM, coldHighRpm?.type)

        val lowFuel = evaluator.evaluate(
            snapshot = ObdSnapshot(coolantTempC = 88, batteryVoltage = 14.0f, rpm = 2000, fuelLevelPct = 11f),
            coolantAlertC = 103,
            lowVoltageAlert = 11.8,
            fuelLowAlertPct = 15,
            nowMillis = 140_000L
        )
        assertEquals(ObdAlertType.LOW_FUEL, lowFuel?.type)
    }
}
