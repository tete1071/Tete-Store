package com.example.location

import com.example.data.local.TrackPointEntity
import com.example.data.local.TripEntity
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class TripAnalysisResult(
    val drivingScore: Int,
    val harshBrakingCount: Int,
    val rapidAccelCount: Int,
    val speedLimitExceedCount: Int,
    val idleSeconds: Long,
    val movingSeconds: Long,
    val elevationGainMeters: Double,
    val minAltitudeMeters: Double?,
    val maxAltitudeMeters: Double?,
    val stopSpots: List<TrackPointEntity>,
    val maxSpeedPoint: TrackPointEntity?
)

object TripAnalyticsCalculator {

    private const val MOVING_THRESHOLD_KMH = 3.5f
    private const val HARSH_BRAKE_MPS2 = -3.0
    private const val RAPID_ACCEL_MPS2 = 2.8

    fun analyze(
        points: List<TrackPointEntity>,
        speedLimitKmh: Int = 90
    ): TripAnalysisResult {
        if (points.isEmpty()) {
            return TripAnalysisResult(
                drivingScore = 100,
                harshBrakingCount = 0,
                rapidAccelCount = 0,
                speedLimitExceedCount = 0,
                idleSeconds = 0L,
                movingSeconds = 0L,
                elevationGainMeters = 0.0,
                minAltitudeMeters = null,
                maxAltitudeMeters = null,
                stopSpots = emptyList(),
                maxSpeedPoint = null
            )
        }

        var harshBrakes = 0
        var rapidAccels = 0
        var limitExceeds = 0
        var inLimitExceedZone = false
        var idleSec = 0L
        var movingSec = 0L
        var elevationGain = 0.0
        var lastStableAltitude = points.first().altitudeMeters
        var lastAccelEventTime = 0L
        var lastBrakeEventTime = 0L

        val stopSpots = mutableListOf<TrackPointEntity>()
        var stopStartTime: Long? = null
        var stopAnchor: TrackPointEntity? = null

        var minAlt = points.first().altitudeMeters
        var maxAlt = points.first().altitudeMeters
        var maxSpeedPt = points.first()

        for (i in points.indices) {
            val pt = points[i]
            if (pt.altitudeMeters < minAlt) minAlt = pt.altitudeMeters
            if (pt.altitudeMeters > maxAlt) maxAlt = pt.altitudeMeters
            if (pt.speedKmh > maxSpeedPt.speedKmh) maxSpeedPt = pt

            if (speedLimitKmh > 0 && pt.speedKmh > speedLimitKmh) {
                if (!inLimitExceedZone) {
                    limitExceeds++
                    inLimitExceedZone = true
                }
            } else {
                inLimitExceedZone = false
            }

            if (i == 0) continue
            val prev = points[i - 1]
            val dtSec = ((pt.timestampMillis - prev.timestampMillis) / 1000.0).coerceAtLeast(0.0)
            if (dtSec <= 0.0 || dtSec > 120.0) continue

            val avgSegSpeed = (prev.speedKmh + pt.speedKmh) / 2f
            if (avgSegSpeed < MOVING_THRESHOLD_KMH) {
                idleSec += dtSec.roundToInt().toLong()
                if (stopStartTime == null) {
                    stopStartTime = prev.timestampMillis
                    stopAnchor = pt
                }
            } else {
                movingSec += dtSec.roundToInt().toLong()
                val startT = stopStartTime
                val anchor = stopAnchor
                if (startT != null && anchor != null && (prev.timestampMillis - startT) >= 12_000L) {
                    stopSpots.add(anchor)
                }
                stopStartTime = null
                stopAnchor = null
            }

            // Acceleration / braking in m/s^2
            if (dtSec in 0.4..12.0) {
                val dvMps = (pt.speedKmh - prev.speedKmh) / 3.6
                val accelMps2 = dvMps / dtSec
                if (accelMps2 <= HARSH_BRAKE_MPS2 && (pt.timestampMillis - lastBrakeEventTime) >= 4_000L) {
                    harshBrakes++
                    lastBrakeEventTime = pt.timestampMillis
                } else if (accelMps2 >= RAPID_ACCEL_MPS2 && (pt.timestampMillis - lastAccelEventTime) >= 4_000L) {
                    rapidAccels++
                    lastAccelEventTime = pt.timestampMillis
                }
            }

            // Filtered elevation gain (>= 2.5m delta to reduce GPS noise)
            val altDelta = pt.altitudeMeters - lastStableAltitude
            if (altDelta >= 2.5) {
                elevationGain += altDelta
                lastStableAltitude = pt.altitudeMeters
            } else if (altDelta <= -2.5) {
                lastStableAltitude = pt.altitudeMeters
            }
        }

        val score = (100 - (harshBrakes * 6) - (rapidAccels * 4) - (limitExceeds * 5))
            .coerceIn(25, 100)

        return TripAnalysisResult(
            drivingScore = score,
            harshBrakingCount = harshBrakes,
            rapidAccelCount = rapidAccels,
            speedLimitExceedCount = limitExceeds,
            idleSeconds = idleSec,
            movingSeconds = movingSec,
            elevationGainMeters = elevationGain,
            minAltitudeMeters = minAlt,
            maxAltitudeMeters = maxAlt,
            stopSpots = stopSpots,
            maxSpeedPoint = maxSpeedPt
        )
    }

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        return 2 * r * atan2(sqrt(a), sqrt(max(0.0, 1.0 - a)))
    }

    fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dLon = Math.toRadians(lon2 - lon1)
        val y = sin(dLon) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLon)
        val deg = Math.toDegrees(atan2(y, x)).toFloat()
        return (deg + 360f) % 360f
    }

    fun findSimilarTrips(target: TripEntity, allTrips: List<TripEntity>): List<TripEntity> {
        val sLat = target.startLat ?: return emptyList()
        val sLon = target.startLon ?: return emptyList()
        val eLat = target.endLat ?: return emptyList()
        val eLon = target.endLon ?: return emptyList()

        return allTrips.filter { candidate ->
            if (candidate.id == target.id) return@filter false
            val csLat = candidate.startLat ?: return@filter false
            val csLon = candidate.startLon ?: return@filter false
            val ceLat = candidate.endLat ?: return@filter false
            val ceLon = candidate.endLon ?: return@filter false

            val startNear = haversineMeters(sLat, sLon, csLat, csLon) <= 1_800.0
            val endNear = haversineMeters(eLat, eLon, ceLat, ceLon) <= 1_800.0
            startNear && endNear
        }
    }
}
