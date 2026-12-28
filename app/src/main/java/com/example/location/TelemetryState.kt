package com.example.location

import com.example.data.local.TrackPointEntity

data class TelemetryState(
    val isTracking: Boolean = false,
    val activeTripId: Long? = null,
    val currentSpeedKmh: Float = 0f,
    val avgSpeedKmh: Float = 0f,
    val maxSpeedKmh: Float = 0f,
    val distanceMeters: Double = 0.0,
    val elapsedSeconds: Long = 0L,
    val pointCount: Int = 0,
    val livePoints: List<TrackPointEntity> = emptyList(),
    val lastLatitude: Double? = null,
    val lastLongitude: Double? = null,
    val lastAltitudeMeters: Double? = null,
    val bearingDegrees: Float? = null,
    val accuracyMeters: Float? = null,
    val speedLimitKmh: Int = 90,
    val isAutoConnected: Boolean = false,
    val carHardwareSpeedKmh: Float? = null,
    val liveDrivingScore: Int = 100,
    val liveMovingSeconds: Long = 0L,
    val liveIdleSeconds: Long = 0L,
    val liveEstimatedCost: Double = 0.0,
    val roadSlopePercent: Float? = null,
    val continuousDrivingSeconds: Long = 0L,
    val breakReminderTriggered: Boolean = false,
    val isGpsSignalWeak: Boolean = false,
    val isTunnelHold: Boolean = false,
    val currentRoadName: String? = null,
    val autoDetectedSpeedLimitKmh: Int? = null
)
