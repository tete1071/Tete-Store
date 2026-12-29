package com.example.location

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import android.os.SystemClock
import android.util.Log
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

    private val dbWriteMutex = Mutex()
    private val activeTripPrefs by lazy {
        context.getSharedPreferences(ACTIVE_TRIP_PREFS, Context.MODE_PRIVATE)
    }

    private var timerJob: Job? = null
    private var tripStartMillis: Long = 0L
    private var lastRecordedLocation: Location? = null
    private var lastLocationTimeMillis: Long = 0L
    private var lastFixElapsedMillis: Long = 0L
    private var lastAnyFixElapsedMillis: Long = 0L
    private var lastGoodLocation: Location? = null
    private var smoothedGpsSpeedKmh: Float = 0f
    private var lastGpsSpeedKmh: Float = 0f
    private var pendingGpsSpikeSpeedKmh: Float = -1f
    private var pendingGpsSpikeCount: Int = 0
    private var smoothedCarSpeedKmh: Float? = null
    private var pendingCarSpikeSpeedKmh: Float = -1f
    private var pendingCarSpikeCount: Int = 0
    private var lastCarSpeedElapsedMs: Long = 0L
    private var carZeroWhileMovingCount: Int = 0
    private var smoothedBearingDeg: Float? = null
    private var startAddressLabel: String? = null
    private var startLat: Double? = null
    private var startLon: Double? = null
    @Volatile
    private var manualSpeedLimitKmh: Int = 90
    private var liveMovingSecondsAccum: Long = 0L

    @Volatile
    private var isStartingTrip: Boolean = false
    @Volatile
    private var isAutoStartedTrip: Boolean = false
    @Volatile
    private var manualStopWhileAutoConnected: Boolean = false
    private var stoppedElapsedSec: Long = 0L
    private var lastSnapshotSaveMs: Long = 0L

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
                    voiceAlertManager?.isWittyModeEnabled = prefs.wittyVoiceEnabled
                    voiceAlertManager?.driverName = prefs.driverName
                    manualSpeedLimitKmh = prefs.speedLimitKmh
                    _state.update { current ->
                        current.copy(speedLimitKmh = current.autoDetectedSpeedLimitKmh ?: prefs.speedLimitKmh)
                    }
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
        } catch (err: Throwable) {
            Log.w("TelemetryStateHolder", "startForegroundService for TripTrackingService blocked", err)
            false
        }
        if (!serviceStarted) return

        isStartingTrip = true
        liveMovingSecondsAccum = 0L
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

                val newId = dbWriteMutex.withLock {
                    tripRepository.createTrip(
                        TripEntity(
                            title = title,
                            startTimeMillis = now,
                            endTimeMillis = now,
                            startAddress = startAddressLabel,
                            startLat = initLat,
                            startLon = initLon
                        )
                    )
                }
                persistActiveTripSnapshot(
                    tripId = newId,
                    startMillis = now,
                    distanceMeters = 0.0,
                    maxSpeedKmh = _state.value.currentSpeedKmh,
                    pointCount = 0,
                    startAddress = startAddressLabel,
                    sLat = initLat,
                    sLon = initLon,
                    autoStarted = isAutoTriggered,
                    force = true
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

                dbWriteMutex.withLock {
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
                }

                if (!manual && eLat != null && eLon != null) {
                    userPreferencesRepository?.saveParkedCar(eLat, eLon, endAddress)
                    voiceAlertManager?.announceParkedCarSaved()
                }
                if (current.distanceMeters > 50.0) {
                    userPreferencesRepository?.incrementOdometerMeters(current.distanceMeters)
                }
            }
        }

        clearActiveTripSnapshot()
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
        if (!location.latitude.isFinite() || !location.longitude.isFinite()) return
        val nowWall = System.currentTimeMillis()
        val fixElapsedMs = if (location.elapsedRealtimeNanos > 0L) {
            location.elapsedRealtimeNanos / 1_000_000L
        } else {
            SystemClock.elapsedRealtime()
        }
        val prevGood = lastGoodLocation
        val prevLoc = lastRecordedLocation
        val dtSec = if (lastFixElapsedMillis > 0L && fixElapsedMs > lastFixElapsedMillis) {
            (fixElapsedMs - lastFixElapsedMillis) / 1000.0
        } else if (prevLoc != null && location.time > prevLoc.time) {
            (location.time - prevLoc.time) / 1000.0
        } else {
            0.0
        }

        // Deduplicate exact same fix delivered by both TripTrackingService and AutoDriveSession
        if (lastAnyFixElapsedMillis > 0L && kotlin.math.abs(fixElapsedMs - lastAnyFixElapsedMillis) <= 50L) {
            return
        }
        // Reject stale fixes out-of-order (from batched delivery)
        if (lastFixElapsedMillis > 0L && fixElapsedMs < lastFixElapsedMillis - 200L) {
            return
        }
        lastAnyFixElapsedMillis = fixElapsedMs

        val accuracyVal = if (location.hasAccuracy()) location.accuracy else Float.MAX_VALUE
        val hasReliableAccuracy = !location.hasAccuracy() || accuracyVal <= MAX_ACCEPTABLE_ACCURACY_M
        val hasSpeedUsableAccuracy = !location.hasAccuracy() || accuracyVal <= MAX_DOPPLER_POS_ACCURACY_M
        val jumpFromGoodMeters = if (prevGood != null) prevGood.distanceTo(location).toDouble() else 0.0
        val rawSegmentMeters = if (prevLoc != null) prevLoc.distanceTo(location).toDouble() else 0.0

        // Expire stale car hardware speed (> 4s since last sample) so speedometer falls back to live GPS
        val nowElapsed = SystemClock.elapsedRealtime()
        val isCarSpeedFresh = smoothedCarSpeedKmh != null && lastCarSpeedElapsedMs > 0L &&
            (nowElapsed - lastCarSpeedElapsedMs) <= CAR_SPEED_STALE_MS
        val rawHardwareSpeed = if (isCarSpeedFresh) smoothedCarSpeedKmh else null
        if (!isCarSpeedFresh && _state.value.carHardwareSpeedKmh != null) {
            smoothedCarSpeedKmh = null
            carZeroWhileMovingCount = 0
            _state.update { it.copy(carHardwareSpeedKmh = null) }
        }

        // Reject impossible GPS teleport jumps (> 55 m/s ≈ 198 km/h unless hardware speed confirms it)
        val isTeleportJump = prevGood != null && dtSec in 0.1..15.0 && run {
            val impliedMps = jumpFromGoodMeters / dtSec
            val maxAllowedMps = if (rawHardwareSpeed != null && rawHardwareSpeed > 110f) {
                (rawHardwareSpeed / 3.6) * 1.45 + 15.0
            } else {
                MAX_TELEPORT_SPEED_MPS
            }
            jumpFromGoodMeters > 45.0 && impliedMps > maxAllowedMps
        }

        val acceptPosition = hasReliableAccuracy && !isTeleportJump

        // Doppler speed (location.speed) stays accurate even during brief urban position drift (±45–65m)
        val hasReliableSpeed = hasSpeedUsableAccuracy && !isTeleportJump &&
            location.hasSpeed() && location.speed.isFinite() && location.speed >= 0f &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !location.hasSpeedAccuracy() || location.speedAccuracyMetersPerSecond <= MAX_SPEED_ACCURACY_MPS)

        val candidateGpsSpeedKmh: Float? = when {
            hasReliableSpeed -> {
                val s = location.speed * 3.6f
                when {
                    s < STATIONARY_SPEED_DEADBAND_KMH -> 0f
                    s > MAX_REALISTIC_SPEED_KMH -> null
                    else -> s
                }
            }
            acceptPosition && dtSec >= 0.8 && rawSegmentMeters > 3.0 -> {
                val s = ((rawSegmentMeters / dtSec) * 3.6).toFloat()
                when {
                    s < STATIONARY_SPEED_DEADBAND_KMH -> 0f
                    s > MAX_REALISTIC_SPEED_KMH -> null
                    else -> s
                }
            }
            acceptPosition && dtSec >= 0.8 && rawSegmentMeters <= 3.0 -> 0f
            else -> null
        }

        // Physical acceleration clamp + 2-sample confirmation to eliminate single-frame 165 km/h spikes
        if (candidateGpsSpeedKmh != null) {
            val prevSpeed = smoothedGpsSpeedKmh
            val maxAllowedJump = if (dtSec > 0.2) {
                (dtSec * MAX_ACCEL_KMH_PER_SEC).toFloat().coerceIn(14f, 36f)
            } else {
                18f
            }
            val isAbsurdSpike = candidateGpsSpeedKmh > prevSpeed + maxAllowedJump &&
                candidateGpsSpeedKmh > 35f &&
                kotlin.math.abs(candidateGpsSpeedKmh - prevSpeed) > 28f

            if (isAbsurdSpike) {
                val matchesPending = pendingGpsSpikeCount > 0 &&
                    kotlin.math.abs(candidateGpsSpeedKmh - pendingGpsSpikeSpeedKmh) <= 22f
                if (matchesPending) {
                    pendingGpsSpikeCount += 1
                    if (pendingGpsSpikeCount >= 2) {
                        smoothedGpsSpeedKmh = prevSpeed * 0.45f + candidateGpsSpeedKmh * 0.55f
                        pendingGpsSpikeCount = 0
                        pendingGpsSpikeSpeedKmh = -1f
                    }
                } else {
                    pendingGpsSpikeSpeedKmh = candidateGpsSpeedKmh
                    pendingGpsSpikeCount = 1
                }
            } else {
                pendingGpsSpikeCount = 0
                pendingGpsSpikeSpeedKmh = -1f
                smoothedGpsSpeedKmh = if (candidateGpsSpeedKmh <= 0f) {
                    if (prevSpeed < 8f) 0f else prevSpeed * 0.55f
                } else if (prevSpeed <= 0f) {
                    candidateGpsSpeedKmh
                } else {
                    prevSpeed * 0.45f + candidateGpsSpeedKmh * 0.55f
                }
            }
        }
        val gpsSpeedKmh = if (smoothedGpsSpeedKmh < STATIONARY_SPEED_DEADBAND_KMH) 0f else smoothedGpsSpeedKmh
        lastGpsSpeedKmh = gpsSpeedKmh

        // Guard against stuck-zero car hardware speed reported by head units while vehicle is clearly moving on GPS
        val hardwareSpeed: Float? = if (rawHardwareSpeed != null) {
            if (rawHardwareSpeed < 1.0f && gpsSpeedKmh >= STUCK_ZERO_GPS_THRESHOLD_KMH) {
                carZeroWhileMovingCount += 1
                if (carZeroWhileMovingCount >= 2) null else rawHardwareSpeed
            } else {
                carZeroWhileMovingCount = 0
                rawHardwareSpeed
            }
        } else {
            carZeroWhileMovingCount = 0
            null
        }
        val effectiveSpeed = hardwareSpeed ?: gpsSpeedKmh

        // Smooth bearing & freeze below 8 km/h so slow traffic never spins the 3D map
        val bearing = if (acceptPosition && location.hasBearing() && (effectiveSpeed >= MIN_BEARING_SPEED_KMH || smoothedBearingDeg == null)) {
            val rawBrg = ((location.bearing % 360f) + 360f) % 360f
            val prevBrg = smoothedBearingDeg
            val nextBrg = if (prevBrg == null) {
                rawBrg
            } else {
                val delta = ((rawBrg - prevBrg + 540f) % 360f) - 180f
                ((prevBrg + delta * 0.35f) % 360f + 360f) % 360f
            }
            smoothedBearingDeg = nextBrg
            nextBrg
        } else {
            smoothedBearingDeg ?: _state.value.bearingDegrees
        }
        val accuracy = if (location.hasAccuracy()) location.accuracy else _state.value.accuracyMeters
        val signalWeak = !hasReliableAccuracy || (location.hasAccuracy() && accuracyVal > WEAK_SIGNAL_ACCURACY_M)
        val timeSinceGoodMs = if (lastFixElapsedMillis > 0L) (fixElapsedMs - lastFixElapsedMillis).coerceAtLeast(0L) else 0L
        val tunnelHoldActive = !acceptPosition &&
            smoothedGpsSpeedKmh >= 18f &&
            timeSinceGoodMs in 1_500L..TUNNEL_HOLD_MAX_MS

        if (acceptPosition) {
            lastGoodLocation = location
            lastFixElapsedMillis = fixElapsedMs
        }

        val limit = _state.value.speedLimitKmh
        if (limit > 0 && acceptPosition && effectiveSpeed > limit + 2f) {
            voiceAlertManager?.announceSpeedLimitExceeded(effectiveSpeed.roundToInt(), limit)
        }

        val computedSlope = if (prevLoc != null && acceptPosition && location.hasAltitude() && prevLoc.hasAltitude()) {
            computeSlopePercent(location.altitude - prevLoc.altitude, rawSegmentMeters)
        } else null
        val prevSlope = _state.value.roadSlopePercent
        val smoothedSlope = when {
            computedSlope == null -> prevSlope
            prevSlope == null -> computedSlope
            else -> prevSlope * 0.65f + computedSlope * 0.35f
        }

        val current = _state.value
        val publishLat = if (acceptPosition) location.latitude else current.lastLatitude
        val publishLon = if (acceptPosition) location.longitude else current.lastLongitude
        val publishAlt = if (acceptPosition) location.altitude else current.lastAltitudeMeters

        if (!current.isTracking) {
            _state.update {
                it.copy(
                    currentSpeedKmh = effectiveSpeed,
                    lastLatitude = publishLat,
                    lastLongitude = publishLon,
                    lastAltitudeMeters = publishAlt,
                    bearingDegrees = bearing,
                    accuracyMeters = accuracy,
                    roadSlopePercent = smoothedSlope,
                    isGpsSignalWeak = signalWeak,
                    isTunnelHold = tunnelHoldActive
                )
            }
            if (acceptPosition) {
                lastRecordedLocation = location
                lastLocationTimeMillis = nowWall
            }
            return
        }

        val now = nowWall

        val maxSegmentForDt = if (dtSec > 0.2) dtSec * (MAX_TELEPORT_SPEED_MPS) else 0.0
        val acceptDistance = prevLoc != null &&
            acceptPosition &&
            rawSegmentMeters >= 3.0 &&
            (maxSegmentForDt <= 0.0 || rawSegmentMeters <= maxSegmentForDt) &&
            (effectiveSpeed >= 1.5f || rawSegmentMeters > max(accuracyVal, 20f))

        val addedMeters = if (acceptDistance) rawSegmentMeters else 0.0
        val newDistance = current.distanceMeters + addedMeters
        val elapsed = max(1L, (now - tripStartMillis) / 1000L)
        val newAvg = computeAverageSpeedKmh(newDistance, elapsed, liveMovingSecondsAccum)
        val newMax = if (acceptPosition || hardwareSpeed != null) {
            max(current.maxSpeedKmh, effectiveSpeed)
        } else {
            current.maxSpeedKmh
        }

        val shouldPersistPoint = acceptPosition && (prevLoc == null || rawSegmentMeters >= 4.0 || dtSec >= 3.0)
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

            val nextPointCount = current.pointCount + 1
            scope.launch {
                dbWriteMutex.withLock {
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
                            pointCount = nextPointCount,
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
            }
            persistActiveTripSnapshot(
                tripId = tripId,
                startMillis = tripStartMillis,
                distanceMeters = newDistance,
                maxSpeedKmh = newMax,
                pointCount = nextPointCount,
                startAddress = startAddressLabel,
                sLat = startLat,
                sLon = startLon,
                autoStarted = isAutoStartedTrip
            )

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
                    roadSlopePercent = smoothedSlope,
                    isGpsSignalWeak = signalWeak,
                    isTunnelHold = false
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
                    lastLatitude = publishLat,
                    lastLongitude = publishLon,
                    lastAltitudeMeters = publishAlt,
                    bearingDegrees = bearing,
                    accuracyMeters = accuracy,
                    liveEstimatedCost = latestPrefs.vehicleProfile.estimateCost(newDistance),
                    roadSlopePercent = smoothedSlope,
                    isGpsSignalWeak = signalWeak,
                    isTunnelHold = tunnelHoldActive
                )
            }
        }
        launchTimer.onSpeedSample(effectiveSpeed)
        recordSpeedSample(effectiveSpeed)
        evaluateWittyRoadCondition(effectiveSpeed, smoothedSlope)
    }

    private fun evaluateWittyRoadCondition(speedKmh: Float, slopePercent: Float?) {
        val current = _state.value
        if (!current.isTracking || voiceAlertManager == null) return
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        when {
            slopePercent != null && slopePercent >= 6.5f && speedKmh >= 20f -> {
                voiceAlertManager.maybeAnnounceRoadCondition(RoadCondition.STEEP_CLIMB)
            }
            slopePercent != null && slopePercent <= -6.5f && speedKmh >= 25f -> {
                voiceAlertManager.maybeAnnounceRoadCondition(RoadCondition.STEEP_DESCENT)
            }
            current.elapsedSeconds >= 180L && current.avgSpeedKmh in 4f..22f && current.liveIdleSeconds >= 45L -> {
                voiceAlertManager.maybeAnnounceRoadCondition(RoadCondition.TRAFFIC_STOP_AND_GO)
            }
            current.elapsedSeconds >= 300L && speedKmh in 82f..115f && current.avgSpeedKmh >= 60f -> {
                voiceAlertManager.maybeAnnounceRoadCondition(RoadCondition.SMOOTH_CRUISE)
            }
            hour in 23..4 && current.elapsedSeconds >= 60L && speedKmh >= 30f -> {
                voiceAlertManager.maybeAnnounceRoadCondition(RoadCondition.NIGHT_DRIVE)
            }
        }
    }

    fun updateCarHardwareSpeed(speedKmh: Float?) {
        if (speedKmh == null) {
            smoothedCarSpeedKmh = null
            pendingCarSpikeCount = 0
            pendingCarSpikeSpeedKmh = -1f
            _state.update { it.copy(carHardwareSpeedKmh = null) }
            return
        }
        if (!speedKmh.isFinite() || speedKmh < 0f || speedKmh > MAX_REALISTIC_SPEED_KMH) return

        val nowElapsed = SystemClock.elapsedRealtime()
        val prev = smoothedCarSpeedKmh
        val dtSec = if (lastCarSpeedElapsedMs > 0L) ((nowElapsed - lastCarSpeedElapsedMs) / 1000.0) else 0.0
        lastCarSpeedElapsedMs = nowElapsed

        val acceptedSpeed: Float = if (prev == null) {
            speedKmh
        } else {
            val isSpike = dtSec < 1.5 && kotlin.math.abs(speedKmh - prev) > 45f && speedKmh > 40f
            if (isSpike) {
                val matchesPending = pendingCarSpikeCount > 0 && kotlin.math.abs(speedKmh - pendingCarSpikeSpeedKmh) <= 20f
                if (matchesPending) {
                    pendingCarSpikeCount += 1
                    if (pendingCarSpikeCount >= 2) {
                        pendingCarSpikeCount = 0
                        pendingCarSpikeSpeedKmh = -1f
                        prev * 0.35f + speedKmh * 0.65f
                    } else {
                        prev
                    }
                } else {
                    pendingCarSpikeSpeedKmh = speedKmh
                    pendingCarSpikeCount = 1
                    prev
                }
            } else {
                pendingCarSpikeCount = 0
                pendingCarSpikeSpeedKmh = -1f
                if (speedKmh < STATIONARY_SPEED_DEADBAND_KMH) 0f else prev * 0.25f + speedKmh * 0.75f
            }
        }
        smoothedCarSpeedKmh = acceptedSpeed

        // Don't let a stuck 0.0 km/h head-unit reading freeze the speedometer when GPS is clearly moving
        val isStuckZero = acceptedSpeed < 1.0f && lastGpsSpeedKmh >= STUCK_ZERO_GPS_THRESHOLD_KMH
        if (isStuckZero) {
            carZeroWhileMovingCount += 1
        } else {
            carZeroWhileMovingCount = 0
        }
        val useHardwareAsDisplay = !(isStuckZero && carZeroWhileMovingCount >= 2)

        _state.update { state ->
            val displaySpeed = if (useHardwareAsDisplay) acceptedSpeed else lastGpsSpeedKmh
            val updatedMax = if (state.isTracking) max(state.maxSpeedKmh, displaySpeed) else state.maxSpeedKmh
            if (state.speedLimitKmh > 0 && displaySpeed > state.speedLimitKmh + 2f) {
                voiceAlertManager?.announceSpeedLimitExceeded(displaySpeed.roundToInt(), state.speedLimitKmh)
            }
            state.copy(
                carHardwareSpeedKmh = if (useHardwareAsDisplay) acceptedSpeed else null,
                currentSpeedKmh = displaySpeed,
                maxSpeedKmh = updatedMax
            )
        }
        launchTimer.onSpeedSample(if (useHardwareAsDisplay) acceptedSpeed else lastGpsSpeedKmh)
        recordSpeedSample(if (useHardwareAsDisplay) acceptedSpeed else lastGpsSpeedKmh)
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

    fun updateRoadInfo(roadName: String?, maxSpeedKmh: Int?) {
        val cleanName = roadName?.trim()?.takeIf { it.isNotBlank() }
        val validLimit = maxSpeedKmh?.takeIf { it in 20..180 }
        _state.update { current ->
            // Restore the driver's manual speed limit when entering a road with no maxspeed tag
            val nextLimit = validLimit ?: manualSpeedLimitKmh
            current.copy(
                currentRoadName = cleanName ?: current.currentRoadName,
                autoDetectedSpeedLimitKmh = validLimit,
                speedLimitKmh = nextLimit
            )
        }
    }

    fun setSpeedLimit(limitKmh: Int) {
        val safe = limitKmh.coerceIn(0, 200)
        manualSpeedLimitKmh = safe
        _state.update { it.copy(speedLimitKmh = safe, autoDetectedSpeedLimitKmh = null) }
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
            manualSpeedLimitKmh = nextValue
            current.copy(speedLimitKmh = nextValue, autoDetectedSpeedLimitKmh = null)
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
                    if (state.currentSpeedKmh >= 2f) {
                        liveMovingSecondsAccum += 1L
                    }
                    val avg = computeAverageSpeedKmh(state.distanceMeters, elapsed, liveMovingSecondsAccum)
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

    fun restoreActiveTripIfNeeded() {
        if (_state.value.isTracking || isStartingTrip) return
        val savedTripId = activeTripPrefs.getLong(KEY_TRIP_ID, -1L)
        if (savedTripId <= 0L) return
        val savedStartMs = activeTripPrefs.getLong(KEY_START_MS, 0L)
        if (savedStartMs <= 0L || System.currentTimeMillis() - savedStartMs > MAX_RECOVERABLE_TRIP_MS) {
            clearActiveTripSnapshot()
            return
        }
        isStartingTrip = true
        scope.launch {
            try {
                val trip = tripRepository.getTripOnce(savedTripId)
                if (trip == null) {
                    clearActiveTripSnapshot()
                    return@launch
                }
                val pts = tripRepository.getTrackPointsOnce(savedTripId)
                val restoredDist = max(trip.distanceMeters, activeTripPrefs.getFloat(KEY_DIST_M, 0f).toDouble())
                val restoredMax = max(trip.maxSpeedKmh, activeTripPrefs.getFloat(KEY_MAX_SPD, 0f))
                val restoredElapsed = max(1L, (System.currentTimeMillis() - savedStartMs) / 1000L)
                tripStartMillis = savedStartMs
                startAddressLabel = trip.startAddress ?: activeTripPrefs.getString(KEY_START_ADDR, null)
                startLat = trip.startLat ?: pts.firstOrNull()?.latitude
                startLon = trip.startLon ?: pts.firstOrNull()?.longitude
                isAutoStartedTrip = activeTripPrefs.getBoolean(KEY_AUTO_STARTED, false)

                val analysis = TripAnalyticsCalculator.analyze(pts, _state.value.speedLimitKmh)
                _state.update {
                    it.copy(
                        isTracking = true,
                        activeTripId = savedTripId,
                        distanceMeters = restoredDist,
                        maxSpeedKmh = restoredMax,
                        elapsedSeconds = restoredElapsed,
                        avgSpeedKmh = ((restoredDist / restoredElapsed) * 3.6).toFloat(),
                        pointCount = max(trip.pointCount, pts.size),
                        livePoints = pts.takeLast(500),
                        liveDrivingScore = analysis.drivingScore,
                        liveMovingSeconds = analysis.movingSeconds,
                        liveIdleSeconds = analysis.idleSeconds,
                        liveEstimatedCost = latestPrefs.vehicleProfile.estimateCost(restoredDist)
                    )
                }
                startTimer()
            } finally {
                isStartingTrip = false
            }
        }
    }

    private fun persistActiveTripSnapshot(
        tripId: Long,
        startMillis: Long,
        distanceMeters: Double,
        maxSpeedKmh: Float,
        pointCount: Int,
        startAddress: String?,
        sLat: Double?,
        sLon: Double?,
        autoStarted: Boolean,
        force: Boolean = false
    ) {
        val now = System.currentTimeMillis()
        if (!force && now - lastSnapshotSaveMs < SNAPSHOT_SAVE_INTERVAL_MS) return
        lastSnapshotSaveMs = now
        activeTripPrefs.edit()
            .putLong(KEY_TRIP_ID, tripId)
            .putLong(KEY_START_MS, startMillis)
            .putFloat(KEY_DIST_M, distanceMeters.toFloat())
            .putFloat(KEY_MAX_SPD, maxSpeedKmh)
            .putInt(KEY_POINT_COUNT, pointCount)
            .putString(KEY_START_ADDR, startAddress)
            .putBoolean(KEY_AUTO_STARTED, autoStarted)
            .apply()
    }

    private fun clearActiveTripSnapshot() {
        lastSnapshotSaveMs = 0L
        activeTripPrefs.edit().clear().apply()
    }

    companion object {
        private const val MAX_SPEED_HISTORY_POINTS = 60
        private const val MAX_ACCEPTABLE_ACCURACY_M = 45f
        private const val MAX_DOPPLER_POS_ACCURACY_M = 65f
        private const val WEAK_SIGNAL_ACCURACY_M = 28f
        private const val TUNNEL_HOLD_MAX_MS = 12_000L
        private const val CAR_SPEED_STALE_MS = 4_000L
        private const val STUCK_ZERO_GPS_THRESHOLD_KMH = 6.0f
        private const val MAX_SPEED_ACCURACY_MPS = 4.5f
        private const val MAX_TELEPORT_SPEED_MPS = 55.0
        private const val MIN_BEARING_SPEED_KMH = 8.0f
        private const val STATIONARY_SPEED_DEADBAND_KMH = 1.5f
        private const val MAX_REALISTIC_SPEED_KMH = 260f
        private const val MAX_ACCEL_KMH_PER_SEC = 18.0
        private const val SNAPSHOT_SAVE_INTERVAL_MS = 10_000L
        private const val MAX_RECOVERABLE_TRIP_MS = 18L * 60L * 60L * 1000L

        private const val ACTIVE_TRIP_PREFS = "yoldostu_active_trip"
        private const val KEY_TRIP_ID = "trip_id"
        private const val KEY_START_MS = "start_ms"
        private const val KEY_DIST_M = "distance_m"
        private const val KEY_MAX_SPD = "max_speed_kmh"
        private const val KEY_POINT_COUNT = "point_count"
        private const val KEY_START_ADDR = "start_addr"
        private const val KEY_AUTO_STARTED = "auto_started"

        fun computeSlopePercent(altDeltaMeters: Double, segmentDistanceMeters: Double): Float? {
            if (segmentDistanceMeters < 15.0) return null
            return ((altDeltaMeters / segmentDistanceMeters) * 100.0).toFloat().coerceIn(-35f, 35f)
        }

        fun computeAverageSpeedKmh(
            distanceMeters: Double,
            elapsedSeconds: Long,
            movingSeconds: Long
        ): Float {
            if (distanceMeters <= 0.0) return 0f
            val divisor = if (movingSeconds >= 5L) movingSeconds else elapsedSeconds
            if (divisor <= 0L) return 0f
            return ((distanceMeters / divisor) * 3.6).toFloat()
        }
    }
}
