package com.example.data.local

import kotlinx.coroutines.flow.Flow

class TripRepository(private val tripDao: TripDao) {
    val allTrips: Flow<List<TripEntity>> = tripDao.observeAllTrips()

    fun observeTrip(tripId: Long): Flow<TripEntity?> = tripDao.observeTripById(tripId)

    fun observeTrackPoints(tripId: Long): Flow<List<TrackPointEntity>> =
        tripDao.observeTrackPoints(tripId)

    suspend fun createTrip(trip: TripEntity): Long = tripDao.insertTrip(trip)

    suspend fun updateTrip(trip: TripEntity) = tripDao.updateTrip(trip)

    suspend fun addTrackPoint(point: TrackPointEntity) = tripDao.insertTrackPoint(point)

    suspend fun deleteTrip(tripId: Long) = tripDao.deleteTripById(tripId)
}
