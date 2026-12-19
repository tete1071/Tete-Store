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
import com.example.data.local.UserPreferences
import com.example.data.local.UserPreferencesRepository
import kotlinx.coroutines.CoroutineExceptionHandler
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
import kotlin.math.roundToInt

class TelemetryStateHolder(
    private val context: Context,
    private val tripRepository: TripRepository,
    private val userPreferencesRepository: UserPreferencesRepository? = null,
    private val voiceAlertManager: VoiceAlertManager? = null
) {
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> }
    )

    private val _state = MutableStateFlow(TelemetryState())
    val state: StateFlow<TelemetryState> = _state.asStateFlow()

    private val _speedHistory = MutableStateFlow<List<Float>>(emptyList())
    val speedHistory: StateFlow<List<Float>> = _speedHistory.asStateFlow()

    @Volatile
    private var latestPrefs: UserPreferences = UserPreferences()

    private var timerJob: Job? = null
    private var tripStartMillis: Long = 0L
    private var lastRecordedLocation: Location? = null
    private var lastLocationTimeMillis: Long = 0L
    private var startAddressLabel: String? = null
    private var startLat: Double? = null
    private var startLon: Double? = null

    @Volatile
    private var isStartingTrip: Boolean = false
    @Volatile
    private var isAutoStartedTrip: Boolean = false
    @Volatile
    private var manualStopWhileAutoConnected: Boolean = false
    private var stoppedElapsedSec: Long = 0L

    val launchTimer = LaunchTimerTracker(
        scope = scope,
        onNewBest = { bestSec ->
            scope.launch {
                userPreferencesRepository?.saveBestZeroToHundredSec(bestSec)
            }
        }
    )

    init {
        userPreferencesRepository?.let { repo ->
            scope.launch {
                repo.preferences.collect { prefs ->
                    latestPrefs = prefs
                    voiceAlertManager?.isEnabled = prefs.voiceAlertsEnabled
                    voiceAlertManager?.isSpeedLimitAlertEnabled = prefs.speedLimitAlertEnabled
                    voiceAlertManager?.driverName = prefs.driverName
                    _state.update { it.copy(speedLimitKmh = prefs.speedLimitKmh) }
                    launchTimer.syncBest(prefs.bestZeroToHundredSec)
                }
            }
        }
    }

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
        } catch (_: Throwable) {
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
        startAddressLabel = null
        startLat = _state.value.lastLatitude
        startLon = _state.value.lastLongitude

        val formatter = SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.forLanguageTag("tr-TR"))
        val title = "${formatter.format(Date(now))} Sürüşü"

        scope.launch {
            try {
                val initLat = startLat
                val initLon = startLon
                if (initLat != null && initLon != null) {
                    startAddressLabel = GeocoderHelper.reverseGeocodeLabel(context, initLat, initLon)
                }

                val newId = tripRepository.createTrip(
                    TripEntity(
                        title = title,
                        startTimeMillis = now,
                        endTimeMillis = now,
                        startAddress = startAddressLabel,
                        startLat = initLat,
                        startLon = initLon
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
                        livePoints = emptyList(),
                        liveDrivingScore = 100,
                        liveMovingSeconds = 0L,
                        liveIdleSeconds = 0L,
                        liveEstimatedCost = 0.0
                    )
                }
                startTimer()
                if (isAutoTriggered) {
                    voiceAlertManager?.announceAutoTripStarted()
                }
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
        val endLat = current.lastLatitude
        val endLon = current.lastLongitude

        if (tripId != null) {
            scope.launch {
                val allPoints = tripRepository.getTrackPointsOnce(tripId).ifEmpty { current.livePoints }
                val analysis = TripAnalyticsCalculator.analyze(allPoints, current.speedLimitKmh)
                val firstPt = allPoints.firstOrNull()
                val lastPt = allPoints.lastOrNull()
                val sLat = startLat ?: firstPt?.latitude
                val sLon = startLon ?: firstPt?.longitude
                val eLat = endLat ?: lastPt?.latitude
                val eLon = endLon ?: lastPt?.longitude

                if (startAddressLabel == null && sLat != null && sLon != null) {
                    startAddressLabel = GeocoderHelper.reverseGeocodeLabel(context, sLat, sLon)
                }
                val endAddress = if (eLat != null && eLon != null) {
                    GeocoderHelper.reverseGeocodeLabel(context, eLat, eLon)
                } else null

                val cost = latestPrefs.vehicleProfile.estimateCost(current.distanceMeters)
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
                        pointCount = max(current.pointCount, allPoints.size),
                        startAddress = startAddressLabel,
                        endAddress = endAddress,
                        startLat = sLat,
                        startLon = sLon,
                        endLat = eLat,
                        endLon = eLon,
                        drivingScore = analysis.drivingScore,
                        harshBrakingCount = analysis.harshBrakingCount,
                        rapidAccelCount = analysis.rapidAccelCount,
                        speedLimitExceedCount = analysis.speedLimitExceedCount,
                        idleSeconds = analysis.idleSeconds,
                        movingSeconds = analysis.movingSeconds,
                        elevationGainMeters = analysis.elevationGainMeters,
                        estimatedFuelCost = cost
                    )
                )

                if (!manual && eLat != null && eLon != null) {
                    userPreferencesRepository?.saveParkedCar(eLat, eLon, endAddress)
                    voiceAlertManager?.announceParkedCarSaved()
                }
                if (current.distanceMeters > 50.0) {
                    userPreferencesRepository?.incrementOdometerMeters(current.distanceMeters)
                }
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

        val limit = _state.value.speedLimitKmh
        if (limit > 0 && effectiveSpeed > limit + 2f) {
            voiceAlertManager?.announceSpeedLimitExceeded(effectiveSpeed.roundToInt(), limit)
        }

        val computedSlope = if (prevLoc != null && location.hasAltitude() && prevLoc.hasAltitude()) {
            computeSlopePercent(location.altitude - prevLoc.altitude, rawSegmentMeters)
        } else null
        val smoothedSlope = when {
            computedSlope == null -> _state.value.roadSlopePercent
            _state.value.roadSlopePercent == null -> computedSlope
            else -> _state.value.roadSlopePercent!! * 0.65f + computedSlope * 0.35f
        }

        val current = _state.value
        if (!current.isTracking) {
            _state.update {
                it.copy(
                    currentSpeedKmh = effectiveSpeed,
                    lastLatitude = location.latitude,
                    lastLongitude = location.longitude,
                    lastAltitudeMeters = location.altitude,
                    bearingDegrees = bearing,
                    accuracyMeters = accuracy,
                    roadSlopePercent = smoothedSlope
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

            if (startLat == null) {
                startLat = location.latitude
                startLon = location.longitude
                scope.launch {
                    startAddressLabel = GeocoderHelper.reverseGeocodeLabel(
                        context,
                        location.latitude,
                        location.longitude
                    )
                }
            }

            val updatedLivePoints = (current.livePoints + point).takeLast(500)
            val liveAnalysis = TripAnalyticsCalculator.analyze(updatedLivePoints, current.speedLimitKmh)
            val liveCost = latestPrefs.vehicleProfile.estimateCost(newDistance)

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
                        pointCount = current.pointCount + 1,
                        startAddress = startAddressLabel,
                        startLat = startLat,
                        startLon = startLon,
                        endLat = location.latitude,
                        endLon = location.longitude,
                        drivingScore = liveAnalysis.drivingScore,
                        harshBrakingCount = liveAnalysis.harshBrakingCount,
                        rapidAccelCount = liveAnalysis.rapidAccelCount,
                        speedLimitExceedCount = liveAnalysis.speedLimitExceedCount,
                        idleSeconds = liveAnalysis.idleSeconds,
                        movingSeconds = liveAnalysis.movingSeconds,
                        elevationGainMeters = liveAnalysis.elevationGainMeters,
                        estimatedFuelCost = liveCost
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
                    livePoints = updatedLivePoints,
                    lastLatitude = location.latitude,
                    lastLongitude = location.longitude,
                    lastAltitudeMeters = location.altitude,
                    bearingDegrees = bearing,
                    accuracyMeters = accuracy,
                    liveDrivingScore = liveAnalysis.drivingScore,
                    liveMovingSeconds = liveAnalysis.movingSeconds,
                    liveIdleSeconds = liveAnalysis.idleSeconds,
                    liveEstimatedCost = liveCost,
                    roadSlopePercent = smoothedSlope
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
                    accuracyMeters = accuracy,
                    liveEstimatedCost = latestPrefs.vehicleProfile.estimateCost(newDistance),
                    roadSlopePercent = smoothedSlope
                )
            }
        }
        launchTimer.onSpeedSample(effectiveSpeed)
        recordSpeedSample(effectiveSpeed)
    }

    fun updateCarHardwareSpeed(speedKmh: Float?) {
        _state.update { state ->
            val updatedCurrent = speedKmh ?: state.currentSpeedKmh
            val updatedMax = if (state.isTracking) max(state.maxSpeedKmh, updatedCurrent) else state.maxSpeedKmh
            if (state.speedLimitKmh > 0 && updatedCurrent > state.speedLimitKmh + 2f) {
                voiceAlertManager?.announceSpeedLimitExceeded(updatedCurrent.roundToInt(), state.speedLimitKmh)
            }
            state.copy(
                carHardwareSpeedKmh = speedKmh,
                currentSpeedKmh = updatedCurrent,
                maxSpeedKmh = updatedMax
            )
        }
        if (speedKmh != null) {
            launchTimer.onSpeedSample(speedKmh)
            recordSpeedSample(speedKmh)
        }
    }

    private fun recordSpeedSample(speedKmh: Float) {
        val clamped = speedKmh.coerceIn(0f, 320f)
        _speedHistory.update { existing ->
            (existing + clamped).takeLast(MAX_SPEED_HISTORY_POINTS)
        }
    }

    fun armLaunchTimer() {
        launchTimer.arm(_state.value.currentSpeedKmh)
    }

    fun resetLaunchTimer() {
        launchTimer.reset()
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
            } else {
                val lat = _state.value.lastLatitude
                val lon = _state.value.lastLongitude
                if (lat != null && lon != null) {
                    scope.launch {
                        val addr = GeocoderHelper.reverseGeocodeLabel(context, lat, lon)
                        userPreferencesRepository?.saveParkedCar(lat, lon, addr)
                    }
                }
            }
        }
    }

    fun saveManualParkedCar() {
        val lat = _state.value.lastLatitude ?: return
        val lon = _state.value.lastLongitude ?: return
        scope.launch {
            val addr = GeocoderHelper.reverseGeocodeLabel(context, lat, lon)
            userPreferencesRepository?.saveParkedCar(lat, lon, addr)
        }
    }

    fun setSpeedLimit(limitKmh: Int) {
        val safe = limitKmh.coerceIn(0, 200)
        _state.update { it.copy(speedLimitKmh = safe) }
        scope.launch {
            userPreferencesRepository?.setSpeedLimitKmh(safe)
        }
    }

    fun cycleSpeedLimit() {
        val presets = listOf(50, 70, 82, 90, 110, 120, 130, 0)
        var nextValue = 90
        _state.update { current ->
            val idx = presets.indexOf(current.speedLimitKmh)
            nextValue = presets[(idx + 1) % presets.size]
            current.copy(speedLimitKmh = nextValue)
        }
        scope.launch {
            userPreferencesRepository?.setSpeedLimitKmh(nextValue)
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
                livePoints = emptyList(),
                liveDrivingScore = 100,
                liveMovingSeconds = 0L,
                liveIdleSeconds = 0L,
                liveEstimatedCost = 0.0
            )
        }
    }

    fun acknowledgeBreakReminder() {
        stoppedElapsedSec = 0L
        _state.update {
            it.copy(
                continuousDrivingSeconds = 0L,
                breakReminderTriggered = false
            )
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (isActive && _state.value.isTracking) {
                val elapsed = max(0L, (System.currentTimeMillis() - tripStartMillis) / 1000L)
                var shouldAnnounceBreak = false
                val thresholdMinutes = latestPrefs.breakReminderMinutes.coerceAtLeast(15)

                _state.update { state ->
                    val avg = if (elapsed > 0) ((state.distanceMeters / elapsed) * 3.6).toFloat() else 0f
                    var contSec = state.continuousDrivingSeconds
                    var triggered = state.breakReminderTriggered

                    if (state.currentSpeedKmh >= 5f) {
                        stoppedElapsedSec = 0L
                        contSec += 1L
                        if (!triggered && contSec >= thresholdMinutes * 60L) {
                            triggered = true
                            shouldAnnounceBreak = true
                        }
                    } else {
                        stoppedElapsedSec += 1L
                        if (stoppedElapsedSec >= 600L) {
                            contSec = 0L
                            triggered = false
                        }
                    }

                    state.copy(
                        elapsedSeconds = elapsed,
                        avgSpeedKmh = avg,
                        continuousDrivingSeconds = contSec,
                        breakReminderTriggered = triggered
                    )
                }

                if (shouldAnnounceBreak) {
                    voiceAlertManager?.announceBreakReminder(thresholdMinutes)
                }
                delay(1000L)
            }
        }
    }

    companion object {
        private const val MAX_SPEED_HISTORY_POINTS = 60

        fun computeSlopePercent(altDeltaMeters: Double, segmentDistanceMeters: Double): Float? {
            if (segmentDistanceMeters < 15.0) return null
            return ((altDeltaMeters / segmentDistanceMeters) * 100.0).toFloat().coerceIn(-35f, 35f)
        }
    }
}
