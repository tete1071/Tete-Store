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
import kotlin.math.hypot
import kotlin.math.max

data class MotionTelemetry(
    val lateralG: Float = 0f,
    val longitudinalG: Float = 0f,
    val peakG: Float = 0f,
    val hasSensor: Boolean = true
)

class MotionSensorTracker(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val linearSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val accelSensor: Sensor? = if (linearSensor == null) {
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    } else null

    private val _state = MutableStateFlow(
        MotionTelemetry(hasSensor = linearSensor != null || accelSensor != null)
    )
    val state: StateFlow<MotionTelemetry> = _state.asStateFlow()

    private val gravity = FloatArray(3)
    private var smoothX = 0f
    private var smoothY = 0f
    private var isStarted = false

    fun start() {
        if (isStarted) return
        val sensor = linearSensor ?: accelSensor ?: return
        isStarted = sensorManager?.registerListener(
            this,
            sensor,
            SensorManager.SENSOR_DELAY_UI
        ) == true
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
        val rawX: Float
        val rawY: Float
        if (event.sensor.type == Sensor.TYPE_LINEAR_ACCELERATION) {
            rawX = event.values[0]
            rawY = event.values[1]
        } else {
            val alpha = 0.85f
            gravity[0] = alpha * gravity[0] + (1f - alpha) * event.values[0]
            gravity[1] = alpha * gravity[1] + (1f - alpha) * event.values[1]
            gravity[2] = alpha * gravity[2] + (1f - alpha) * event.values[2]
            rawX = event.values[0] - gravity[0]
            rawY = event.values[1] - gravity[1]
        }

        val gx = (rawX / 9.80665f).coerceIn(-2.5f, 2.5f)
        val gy = (rawY / 9.80665f).coerceIn(-2.5f, 2.5f)

        smoothX = smoothX * 0.72f + gx * 0.28f
        smoothY = smoothY * 0.72f + gy * 0.28f
        val mag = hypot(smoothX, smoothY)

        _state.update { current ->
            current.copy(
                lateralG = smoothX,
                longitudinalG = smoothY,
                peakG = max(current.peakG, mag)
            )
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
