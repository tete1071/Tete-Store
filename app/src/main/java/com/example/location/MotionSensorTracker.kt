package com.example.location

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt

data class MotionTelemetry(
    val lateralG: Float = 0f,
    val longitudinalG: Float = 0f,
    val peakG: Float = 0f,
    val pitchDeg: Float = 0f,
    val rollDeg: Float = 0f,
    val hasSensor: Boolean = true
)

class MotionSensorTracker(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val linearSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val accelSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val _state = MutableStateFlow(
        MotionTelemetry(hasSensor = linearSensor != null || accelSensor != null)
    )
    val state: StateFlow<MotionTelemetry> = _state.asStateFlow()

    private val gravity = FloatArray(3)
    private var hasGravitySample = false
    private var smoothX = 0f
    private var smoothY = 0f
    private var smoothPitch = 0f
    private var smoothRoll = 0f
    private var isStarted = false

    fun start() {
        if (isStarted) return
        val linear = linearSensor
        val accel = accelSensor
        if (linear == null && accel == null) return

        var registered = false
        if (linear != null) {
            registered = sensorManager?.registerListener(
                this,
                linear,
                SensorManager.SENSOR_DELAY_UI
            ) == true || registered
        }
        if (accel != null) {
            registered = sensorManager?.registerListener(
                this,
                accel,
                SensorManager.SENSOR_DELAY_UI
            ) == true || registered
        }
        isStarted = registered
    }

    fun stop() {
        if (!isStarted) return
        sensorManager?.unregisterListener(this)
        isStarted = false
    }

    fun resetPeak() {
        _state.update { it.copy(peakG = 0f) }
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_LINEAR_ACCELERATION -> {
                updateGForces(event.values[0], event.values[1])
            }
            Sensor.TYPE_ACCELEROMETER -> {
                val ax = event.values[0]
                val ay = event.values[1]
                val az = event.values[2]
                if (!hasGravitySample) {
                    gravity[0] = ax
                    gravity[1] = ay
                    gravity[2] = az
                    hasGravitySample = true
                } else {
                    val alpha = 0.85f
                    gravity[0] = alpha * gravity[0] + (1f - alpha) * ax
                    gravity[1] = alpha * gravity[1] + (1f - alpha) * ay
                    gravity[2] = alpha * gravity[2] + (1f - alpha) * az
                }

                // Real pitch & roll angles derived from smoothed gravity vector.
                val pitchRad = atan2(
                    -gravity[1].toDouble(),
                    sqrt((gravity[0] * gravity[0] + gravity[2] * gravity[2]).toDouble())
                )
                val rollRad = atan2(gravity[0].toDouble(), gravity[2].toDouble())
                val rawPitchDeg = Math.toDegrees(pitchRad).toFloat().coerceIn(-45f, 45f)
                val rawRollDeg = Math.toDegrees(rollRad).toFloat().coerceIn(-45f, 45f)

                smoothPitch = smoothPitch * 0.78f + rawPitchDeg * 0.22f
                smoothRoll = smoothRoll * 0.78f + rawRollDeg * 0.22f

                if (linearSensor == null) {
                    updateGForces(ax - gravity[0], ay - gravity[1])
                } else {
                    _state.update { current ->
                        current.copy(
                            pitchDeg = smoothPitch,
                            rollDeg = smoothRoll
                        )
                    }
                }
            }
        }
    }

    private fun updateGForces(rawX: Float, rawY: Float) {
        val gx = (rawX / 9.80665f).coerceIn(-2.5f, 2.5f)
        val gy = (rawY / 9.80665f).coerceIn(-2.5f, 2.5f)

        smoothX = smoothX * 0.72f + gx * 0.28f
        smoothY = smoothY * 0.72f + gy * 0.28f
        val mag = hypot(smoothX, smoothY)

        _state.update { current ->
            current.copy(
                lateralG = smoothX,
                longitudinalG = smoothY,
                peakG = max(current.peakG, mag),
                pitchDeg = smoothPitch,
                rollDeg = smoothRoll
            )
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
