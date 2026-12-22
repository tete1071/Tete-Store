package com.example.location

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.YolDostuApplication
import com.example.auto.AutoDashboardScreen
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlin.math.roundToInt

class TripTrackingService : Service() {

    private lateinit var fusedClient: FusedLocationProviderClient
    private lateinit var telemetryHolder: TelemetryStateHolder
    private var locationCallback: LocationCallback? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var lastNotificationUpdateMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        telemetryHolder = (application as YolDostuApplication).telemetryHolder
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                if (telemetryHolder.state.value.isTracking) {
                    telemetryHolder.stopTripRecording(manual = true)
                }
                stopLocationUpdates()
                runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                val hasFine = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
                val hasCoarse = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasFine && !hasCoarse) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                if (!startForegroundInternal()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                acquireWakeLockSafe()
                if (intent == null) {
                    telemetryHolder.restoreActiveTripIfNeeded()
                }
                startLocationUpdates()
            }
        }
        return START_STICKY
    }

    private fun startForegroundInternal(): Boolean {
        return try {
            val notification = buildNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun buildNotification(statusText: String? = null): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, TripTrackingService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, YolDostuApplication.CHANNEL_TRIP_TRACKING)
            .setSmallIcon(R.drawable.ic_car_speed)
            .setContentTitle(getString(R.string.notif_trip_title))
            .setContentText(statusText ?: getString(R.string.notif_trip_text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .addAction(R.drawable.ic_car_stop, "Durdur", stopPendingIntent)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .build()
    }

    private fun maybeUpdateNotification() {
        val now = System.currentTimeMillis()
        if (now - lastNotificationUpdateMs < NOTIF_UPDATE_INTERVAL_MS) return
        lastNotificationUpdateMs = now
        val state = telemetryHolder.state.value
        val text = if (state.isTracking) {
            "${state.currentSpeedKmh.roundToInt()} km/s • ${AutoDashboardScreen.formatDistance(state.distanceMeters)} • ${AutoDashboardScreen.formatDuration(state.elapsedSeconds)}"
        } else {
            getString(R.string.notif_trip_text)
        }
        runCatching {
            val manager = getSystemService(NotificationManager::class.java)
            manager?.notify(NOTIFICATION_ID, buildNotification(text))
        }
    }

    private fun startLocationUpdates() {
        if (locationCallback != null) return

        val hasFine = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) {
            stopSelf()
            return
        }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
            .setMinUpdateIntervalMillis(750L)
            .setMaxUpdateDelayMillis(2000L)
            .setMinUpdateDistanceMeters(1.5f)
            .setWaitForAccurateLocation(false)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.locations.forEach { location ->
                    telemetryHolder.onLocationUpdate(location)
                }
                maybeUpdateNotification()
            }
        }
        locationCallback = callback
        try {
            fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (_: Throwable) {
            stopSelf()
        }
    }

    private fun stopLocationUpdates() {
        locationCallback?.let {
            runCatching { fusedClient.removeLocationUpdates(it) }
            locationCallback = null
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep foreground tracking alive while connected to Android Auto or recording a trip.
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        stopLocationUpdates()
        releaseWakeLockSafe()
        super.onDestroy()
    }

    private fun acquireWakeLockSafe() {
        runCatching {
            val pm = getSystemService(PowerManager::class.java) ?: return
            if (wakeLock == null) {
                wakeLock = pm.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "YolDostu:TripTrackingWakeLock"
                ).apply { setReferenceCounted(false) }
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(MAX_WAKE_LOCK_MS)
            }
        }
    }

    private fun releaseWakeLockSafe() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.example.location.ACTION_START"
        const val ACTION_STOP = "com.example.location.ACTION_STOP"
        const val NOTIFICATION_ID = 2001
        private const val NOTIF_UPDATE_INTERVAL_MS = 10_000L
        private const val MAX_WAKE_LOCK_MS = 8L * 60L * 60L * 1000L
    }
}
