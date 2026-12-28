package com.example.location

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Pure offline NOAA-style solar elevation approximation.
 * Determines whether the sun is above civil twilight (-4°) at a GPS coordinate and timestamp.
 */
object SolarCalculator {

    fun isDaytime(
        latitude: Double?,
        longitude: Double?,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val cal = Calendar.getInstance(TimeZone.getDefault()).apply {
            timeInMillis = nowMillis
        }
        if (latitude == null || longitude == null || !latitude.isFinite() || !longitude.isFinite()) {
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            return hour in 7..18
        }

        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = nowMillis
        }
        val dayOfYear = utcCal.get(Calendar.DAY_OF_YEAR)
        val utcHour = utcCal.get(Calendar.HOUR_OF_DAY) +
            utcCal.get(Calendar.MINUTE) / 60.0 +
            utcCal.get(Calendar.SECOND) / 3600.0

        val gamma = (2.0 * PI / 365.0) * (dayOfYear - 1 + (utcHour - 12.0) / 24.0)

        // Equation of time (minutes)
        val eqTime = 229.18 * (
            0.000075 +
                0.001868 * cos(gamma) -
                0.032077 * sin(gamma) -
                0.014615 * cos(2.0 * gamma) -
                0.040849 * sin(2.0 * gamma)
            )

        // Solar declination (radians)
        val decl = 0.006918 -
            0.399912 * cos(gamma) +
            0.070257 * sin(gamma) -
            0.006758 * cos(2.0 * gamma) +
            0.000907 * sin(2.0 * gamma) -
            0.002697 * cos(3.0 * gamma) +
            0.00148 * sin(3.0 * gamma)

        val timeOffset = eqTime + 4.0 * longitude
        val trueSolarTimeMin = (utcHour * 60.0 + timeOffset).let { ((it % 1440.0) + 1440.0) % 1440.0 }
        val hourAngleDeg = trueSolarTimeMin / 4.0 - 180.0
        val hourAngleRad = hourAngleDeg * PI / 180.0
        val latRad = latitude.coerceIn(-89.0, 89.0) * PI / 180.0

        val cosZenith = (sin(latRad) * sin(decl) + cos(latRad) * cos(decl) * cos(hourAngleRad))
            .coerceIn(-1.0, 1.0)
        val zenithDeg = acos(cosZenith) * 180.0 / PI
        val elevationDeg = 90.0 - zenithDeg

        // Civil twilight threshold (-3.5°) gives natural dusk/dawn switching in car displays
        return elevationDeg >= -3.5
    }
}
