package com.example.data.local

import kotlinx.coroutines.flow.Flow

class GarageRepository(private val garageDao: GarageDao) {
    val reminders: Flow<List<MaintenanceReminderEntity>> = garageDao.observeReminders()
    val fuelLogs: Flow<List<FuelLogEntity>> = garageDao.observeFuelLogs()
    val allPins: Flow<List<RoutePinEntity>> = garageDao.observeAllPins()

    fun observePinsForTrip(tripId: Long): Flow<List<RoutePinEntity>> =
        garageDao.observePinsForTrip(tripId)

    suspend fun addReminder(reminder: MaintenanceReminderEntity): Long =
        garageDao.insertReminder(reminder)

    suspend fun toggleReminderCompleted(reminder: MaintenanceReminderEntity) {
        garageDao.updateReminder(reminder.copy(isCompleted = !reminder.isCompleted))
    }

    suspend fun deleteReminder(id: Long) = garageDao.deleteReminder(id)

    suspend fun addFuelLog(log: FuelLogEntity): Long = garageDao.insertFuelLog(log)

    suspend fun deleteFuelLog(id: Long) = garageDao.deleteFuelLog(id)

    suspend fun addRoutePin(pin: RoutePinEntity): Long = garageDao.insertPin(pin)

    suspend fun deleteRoutePin(id: Long) = garageDao.deletePin(id)
}
