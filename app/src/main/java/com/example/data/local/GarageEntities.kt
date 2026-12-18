package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "maintenance_reminders")
data class MaintenanceReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val dueDateMillis: Long? = null,
    val dueOdometerKm: Int? = null,
    val notes: String = "",
    val isCompleted: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "fuel_logs")
data class FuelLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long = System.currentTimeMillis(),
    val fuelType: String,
    val litersOrKwh: Double,
    val totalCost: Double,
    val odometerKm: Int? = null,
    val stationName: String = ""
)

@Entity(
    tableName = "route_pins",
    indices = [Index(value = ["tripId"])]
)
data class RoutePinEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: Long? = null,
    val latitude: Double,
    val longitude: Double,
    val label: String,
    val category: String,
    val timestampMillis: Long = System.currentTimeMillis()
)
