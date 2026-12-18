package com.example.data.local

import kotlinx.coroutines.flow.Flow

class TripRepository(private val tripDao: TripDao) {
    val allTrips: Flow<List<TripEntity>> = tripDao.observeAllTrips()

    fun observeTrip(tripId: Long): Flow<TripEntity?> = tripDao.observeTripById(tripId)

    suspend fun getTripOnce(tripId: Long): TripEntity? = tripDao.getTripById(tripId)

    fun observeTrackPoints(tripId: Long): Flow<List<TrackPointEntity>> =
        tripDao.observeTrackPoints(tripId)

    suspend fun getTrackPointsOnce(tripId: Long): List<TrackPointEntity> =
        tripDao.getTrackPointsOnce(tripId)

    suspend fun createTrip(trip: TripEntity): Long = tripDao.insertTrip(trip)

    suspend fun updateTrip(trip: TripEntity) = tripDao.updateTrip(trip)

    suspend fun updateTripAddresses(tripId: Long, startAddress: String?, endAddress: String?) =
        tripDao.updateTripAddresses(tripId, startAddress, endAddress)

    suspend fun addTrackPoint(point: TrackPointEntity) = tripDao.insertTrackPoint(point)

    suspend fun deleteTrip(tripId: Long) = tripDao.deleteTripById(tripId)
}
