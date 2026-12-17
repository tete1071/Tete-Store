package com.example.auto

import android.Manifest
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.car.app.CarAppService
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.connection.CarConnection
import androidx.car.app.hardware.CarHardwareManager
import androidx.car.app.hardware.common.CarValue
import androidx.car.app.hardware.common.OnCarDataAvailableListener
import androidx.car.app.hardware.info.Speed
import androidx.car.app.validation.HostValidator
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.YolDostuApplication

class AutoDriveCarAppService : CarAppService() {

    override fun createHostValidator(): HostValidator {
        return if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            HostValidator.Builder(applicationContext)
                .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
                .build()
        }
    }

    override fun onCreateSession(): Session {
        return AutoDriveSession(application as YolDostuApplication)
    }
}

class AutoDriveSession(
    private val app: YolDostuApplication
) : Session(), DefaultLifecycleObserver {

    private var speedListener: OnCarDataAvailableListener<Speed>? = null

    init {
        lifecycle.addObserver(this)
    }

    override fun onCreateScreen(intent: Intent): Screen {
        return AutoDashboardScreen(carContext, app)
    }

    override fun onStart(owner: LifecycleOwner) {
        CarConnection(carContext).type.observe(this) { connectionType ->
            app.telemetryHolder.updateAutoConnection(
                connectionType == CarConnection.CONNECTION_TYPE_PROJECTION
            )
        }

        if (carContext.carAppApiLevel >= 3 &&
            ContextCompat.checkSelfPermission(
                carContext,
                "com.google.android.gms.permission.CAR_SPEED"
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            runCatching {
                val carInfo = carContext.getCarService(CarHardwareManager::class.java).carInfo
                val listener = OnCarDataAvailableListener<Speed> { speedData ->
                    val displaySpeedMps = speedData.displaySpeedMetersPerSecond
                    val rawSpeedMps = speedData.rawSpeedMetersPerSecond
                    val speedValue = when {
                        displaySpeedMps.status == CarValue.STATUS_SUCCESS && displaySpeedMps.value != null ->
                            displaySpeedMps.value!! * 3.6f
                        rawSpeedMps.status == CarValue.STATUS_SUCCESS && rawSpeedMps.value != null ->
                            rawSpeedMps.value!! * 3.6f
                        else -> null
                    }
                    app.telemetryHolder.updateCarHardwareSpeed(speedValue)
                }
                speedListener = listener
                carInfo.addSpeedListener(carContext.mainExecutor, listener)
            }
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        speedListener?.let { listener ->
            runCatching {
                carContext.getCarService(CarHardwareManager::class.java)
                    .carInfo
                    .removeSpeedListener(listener)
            }
            speedListener = null
        }
        app.telemetryHolder.updateCarHardwareSpeed(null)
    }
}
