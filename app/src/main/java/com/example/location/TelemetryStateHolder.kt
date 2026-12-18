package com.example.location

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import com.example.data.local.TrackPointEntity
import com.example.data.local.TripEntity
import com.example.data.local.TripRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

class TelemetryStateHolder(
    private val context: Context,
    private val tripRepository: TripRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(TelemetryState())
    val state: StateFlow<TelemetryState> = _state.asStateFlow()

    private var timerJob: Job? = null
    private var tripStartMillis: Long = 0L
    private var lastRecordedLocation: Location? = null
    private var lastLocationTimeMillis: Long = 0L

    @Volatile
    private var isStartingTrip: Boolean = false
    @Volatile
    private var isAutoStartedTrip: Boolean = false
    @Volatile
    private var manualStopWhileAutoConnected: Boolean = false

    fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
    }

    fun startTripRecording(isAutoTriggered: Boolean = false) {
        if (_state.value.isTracking || isStartingTrip) return
        if (!hasLocationPermission()) return

        val intent = Intent(context, TripTrackingService::class.java).apply {
            action = TripTrackingService.ACTION_START
        }
        val serviceStarted = try {
            ContextCompat.startForegroundService(context, intent)
            true
        } catch (_: Exception) {
            false
        }
        if (!serviceStarted) return

        isStartingTrip = true
        isAutoStartedTrip = isAutoTriggered
        manualStopWhileAutoConnected = false

        val now = System.currentTimeMillis()
        tripStartMillis = now
        lastRecordedLocation = null
        lastLocationTimeMillis = 0L

        val formatter = SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.forLanguageTag("tr-TR"))
        val title = "${formatter.format(Date(now))} Sürüşü"

        scope.launch {
            try {
                val newId = tripRepository.createTrip(
                    TripEntity(
                        title = title,
                        startTimeMillis = now,
                        endTimeMillis = now
                    )
                )
                _state.update {
                    it.copy(
                        isTracking = true,
                        activeTripId = newId,
                        avgSpeedKmh = 0f,
                        maxSpeedKmh = it.currentSpeedKmh,
                        distanceMeters = 0.0,
                        elapsedSeconds = 0L,
                        pointCount = 0,
                        livePoints = emptyList()
                    )
                }
                startTimer()
            } finally {
                isStartingTrip = false
            }
        }
    }

    fun stopTripRecording(manual: Boolean = true) {
        if (manual && _state.value.isAutoConnected) {
            manualStopWhileAutoConnected = true
        }
        isAutoStartedTrip = false

        val current = _state.value
        if (!current.isTracking) return

        timerJob?.cancel()
        timerJob = null

        val tripId = current.activeTripId
        val endTime = System.currentTimeMillis()
        if (tripId != null) {
            scope.launch {
                val existingTitle = SimpleDateFormat(
                    "dd MMM yyyy • HH:mm",
                    Locale.forLanguageTag("tr-TR")
                ).format(Date(tripStartMillis)) + " Sürüşü"
                tripRepository.updateTrip(
                    TripEntity(
                        id = tripId,
                        title = existingTitle,
                        startTimeMillis = tripStartMillis,
                        endTimeMillis = endTime,
                        durationSeconds = current.elapsedSeconds,
                        distanceMeters = current.distanceMeters,
                        avgSpeedKmh = current.avgSpeedKmh,
                        maxSpeedKmh = current.maxSpeedKmh,
                        pointCount = current.pointCount
                    )
                )
            }
        }

        _state.update {
            it.copy(
                isTracking = false,
                activeTripId = null
            )
        }

        val stopIntent = Intent(context, TripTrackingService::class.java).apply {
            action = TripTrackingService.ACTION_STOP
        }
        runCatching { context.startService(stopIntent) }
    }

    fun toggleTripRecording() {
        if (_state.value.isTracking) stopTripRecording(manual = true) else startTripRecording(isAutoTriggered = false)
    }

    fun ensureAutoTripStarted() {
        if (_state.value.isAutoConnected && !_state.value.isTracking && !manualStopWhileAutoConnected) {
            startTripRecording(isAutoTriggered = true)
        }
    }

    fun onLocationUpdate(location: Location) {
        val now = System.currentTimeMillis()
        val prevLoc = lastRecordedLocation
        val dtSec = if (lastLocationTimeMillis > 0L) {
            (now - lastLocationTimeMillis) / 1000.0
        } else 0.0

        val rawSegmentMeters = if (prevLoc != null) prevLoc.distanceTo(location).toDouble() else 0.0
        val gpsSpeedKmh = when {
            location.hasSpeed() && location.speed >= 0f -> {
                val s = location.speed * 3.6f
                if (s < 1.5f) 0f else s
            }
            dtSec > 0.3 && rawSegmentMeters > 1.5 -> {
                val s = ((rawSegmentMeters / dtSec) * 3.6).toFloat()
                if (s > 280f) 0f else s
            }
            else -> 0f
        }

        val hardwareSpeed = _state.value.carHardwareSpeedKmh
        val effectiveSpeed = hardwareSpeed ?: gpsSpeedKmh

        val bearing = if (location.hasBearing()) location.bearing else _state.value.bearingDegrees
        val accuracy = if (location.hasAccuracy()) location.accuracy else _state.value.accuracyMeters

        val current = _state.value
        if (!current.isTracking) {
            _state.update {
                it.copy(
                    currentSpeedKmh = effectiveSpeed,
                    lastLatitude = location.latitude,
                    lastLongitude = location.longitude,
                    lastAltitudeMeters = location.altitude,
                    bearingDegrees = bearing,
                    accuracyMeters = accuracy
                )
            }
            lastRecordedLocation = location
            lastLocationTimeMillis = now
            return
        }

        val acceptDistance = if (prevLoc != null) {
            val accuracyThreshold = max(location.accuracy, 25f)
            rawSegmentMeters >= 2.5 && (location.accuracy <= 50f || rawSegmentMeters > accuracyThreshold * 0.4)
        } else {
            false
        }

        val addedMeters = if (acceptDistance) rawSegmentMeters else 0.0
        val newDistance = current.distanceMeters + addedMeters
        val elapsed = max(1L, (now - tripStartMillis) / 1000L)
        val newAvg = ((newDistance / elapsed) * 3.6).toFloat()
        val newMax = max(current.maxSpeedKmh, effectiveSpeed)

        val shouldPersistPoint = prevLoc == null || rawSegmentMeters >= 4.0 || dtSec >= 3.0
        val tripId = current.activeTripId

        if (shouldPersistPoint && tripId != null) {
            val point = TrackPointEntity(
                tripId = tripId,
                latitude = location.latitude,
                longitude = location.longitude,
                speedKmh = effectiveSpeed,
                altitudeMeters = location.altitude,
                timestampMillis = now
            )
            lastRecordedLocation = location
            lastLocationTimeMillis = now

            scope.launch {
                tripRepository.addTrackPoint(point)
                tripRepository.updateTrip(
                    TripEntity(
                        id = tripId,
                        title = SimpleDateFormat(
                            "dd MMM yyyy • HH:mm",
                            Locale.forLanguageTag("tr-TR")
                        ).format(Date(tripStartMillis)) + " Sürüşü",
                        startTimeMillis = tripStartMillis,
                        endTimeMillis = now,
                        durationSeconds = elapsed,
                        distanceMeters = newDistance,
                        avgSpeedKmh = newAvg,
                        maxSpeedKmh = newMax,
                        pointCount = current.pointCount + 1
                    )
                )
            }

            _state.update {
                it.copy(
                    currentSpeedKmh = effectiveSpeed,
                    avgSpeedKmh = newAvg,
                    maxSpeedKmh = newMax,
                    distanceMeters = newDistance,
                    elapsedSeconds = elapsed,
                    pointCount = it.pointCount + 1,
                    livePoints = (it.livePoints + point).takeLast(500),
                    lastLatitude = location.latitude,
                    lastLongitude = location.longitude,
                    lastAltitudeMeters = location.altitude,
                    bearingDegrees = bearing,
                    accuracyMeters = accuracy
                )
            }
        } else {
            _state.update {
                it.copy(
                    currentSpeedKmh = effectiveSpeed,
                    avgSpeedKmh = newAvg,
                    maxSpeedKmh = newMax,
                    distanceMeters = newDistance,
                    elapsedSeconds = elapsed,
                    lastLatitude = location.latitude,
                    lastLongitude = location.longitude,
                    lastAltitudeMeters = location.altitude,
                    bearingDegrees = bearing,
                    accuracyMeters = accuracy
                )
            }
        }
    }

    fun updateCarHardwareSpeed(speedKmh: Float?) {
        _state.update { state ->
            val updatedCurrent = speedKmh ?: state.currentSpeedKmh
            val updatedMax = if (state.isTracking) max(state.maxSpeedKmh, updatedCurrent) else state.maxSpeedKmh
            state.copy(
                carHardwareSpeedKmh = speedKmh,
                currentSpeedKmh = updatedCurrent,
                maxSpeedKmh = updatedMax
            )
        }
    }

    fun updateAutoConnection(connected: Boolean) {
        val wasConnected = _state.value.isAutoConnected
        _state.update {
            it.copy(
                isAutoConnected = connected,
                carHardwareSpeedKmh = if (!connected) null else it.carHardwareSpeedKmh
            )
        }
        if (connected) {
            if (!wasConnected) {
                manualStopWhileAutoConnected = false
            }
            if (!_state.value.isTracking && !manualStopWhileAutoConnected) {
                startTripRecording(isAutoTriggered = true)
            }
        } else if (wasConnected) {
            manualStopWhileAutoConnected = false
            if (_state.value.isTracking && isAutoStartedTrip) {
                stopTripRecording(manual = false)
            }
        }
    }

    fun setSpeedLimit(limitKmh: Int) {
        _state.update { it.copy(speedLimitKmh = limitKmh) }
    }

    fun cycleSpeedLimit() {
        val presets = listOf(50, 80, 90, 110, 130, 0)
        _state.update { current ->
            val idx = presets.indexOf(current.speedLimitKmh)
            val next = presets[(idx + 1) % presets.size]
            current.copy(speedLimitKmh = next)
        }
    }

    fun resetSessionMetrics() {
        if (_state.value.isTracking) return
        _state.update {
            it.copy(
                avgSpeedKmh = 0f,
                maxSpeedKmh = 0f,
                distanceMeters = 0.0,
                elapsedSeconds = 0L,
                pointCount = 0,
                livePoints = emptyList()
            )
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (isActive && _state.value.isTracking) {
                val elapsed = max(0L, (System.currentTimeMillis() - tripStartMillis) / 1000L)
                _state.update { state ->
                    val avg = if (elapsed > 0) ((state.distanceMeters / elapsed) * 3.6).toFloat() else 0f
                    state.copy(elapsedSeconds = elapsed, avgSpeedKmh = avg)
                }
                delay(1000L)
            }
        }
    }
}
