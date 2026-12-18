package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trips")
data class TripEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long = startTimeMillis,
    val durationSeconds: Long = 0L,
    val distanceMeters: Double = 0.0,
    val avgSpeedKmh: Float = 0f,
    val maxSpeedKmh: Float = 0f,
    val pointCount: Int = 0,
    val startAddress: String? = null,
    val endAddress: String? = null,
    val startLat: Double? = null,
    val startLon: Double? = null,
    val endLat: Double? = null,
    val endLon: Double? = null,
    val drivingScore: Int = 100,
    val harshBrakingCount: Int = 0,
    val rapidAccelCount: Int = 0,
    val speedLimitExceedCount: Int = 0,
    val idleSeconds: Long = 0L,
    val movingSeconds: Long = 0L,
    val elevationGainMeters: Double = 0.0,
    val estimatedFuelCost: Double = 0.0
)
