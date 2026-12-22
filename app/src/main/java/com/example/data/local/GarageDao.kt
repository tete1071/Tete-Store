package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GarageDao {
    @Query("SELECT * FROM maintenance_reminders ORDER BY isCompleted ASC, COALESCE(dueDateMillis, 9999999999999) ASC")
    fun observeReminders(): Flow<List<MaintenanceReminderEntity>>

    @Query("SELECT * FROM maintenance_reminders ORDER BY createdAtMillis DESC")
    suspend fun getRemindersOnce(): List<MaintenanceReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: MaintenanceReminderEntity): Long

    @Update
    suspend fun updateReminder(reminder: MaintenanceReminderEntity)

    @Query("DELETE FROM maintenance_reminders WHERE id = :id")
    suspend fun deleteReminder(id: Long)

    @Query("SELECT * FROM fuel_logs ORDER BY timestampMillis DESC")
    fun observeFuelLogs(): Flow<List<FuelLogEntity>>

    @Query("SELECT * FROM fuel_logs ORDER BY timestampMillis DESC")
    suspend fun getFuelLogsOnce(): List<FuelLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFuelLog(log: FuelLogEntity): Long

    @Query("DELETE FROM fuel_logs WHERE id = :id")
    suspend fun deleteFuelLog(id: Long)

    @Query("SELECT * FROM route_pins ORDER BY timestampMillis DESC")
    fun observeAllPins(): Flow<List<RoutePinEntity>>

    @Query("SELECT * FROM route_pins WHERE tripId = :tripId ORDER BY timestampMillis ASC")
    fun observePinsForTrip(tripId: Long): Flow<List<RoutePinEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPin(pin: RoutePinEntity): Long

    @Query("DELETE FROM route_pins WHERE id = :id")
    suspend fun deletePin(id: Long)
}
