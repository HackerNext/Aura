package com.aura.director.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.atan2

data class HorizonState(
    val rollDegrees: Float = 0f,
    val isLandscape: Boolean = false,
    val isLevel: Boolean = true
)

class HorizonSensor(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val gravitySensor = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)
        ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val _state = MutableStateFlow(HorizonState())
    val state: StateFlow<HorizonState> = _state.asStateFlow()

    private var smoothedRoll = 0f

    fun start() {
        gravitySensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val x = event.values[0]
        val y = event.values[1]
        val angleRad = atan2(x.toDouble(), y.toDouble())
        val angleDeg = Math.toDegrees(angleRad).toFloat()

        val isLandscape = abs(angleDeg) in 45f..135f
        val relativeTilt = when {
            angleDeg in 45f..135f -> angleDeg - 90f
            angleDeg in -135f..-45f -> angleDeg + 90f
            else -> angleDeg
        }.coerceIn(-45f, 45f)

        smoothedRoll = smoothedRoll * 0.8f + relativeTilt * 0.2f
        _state.value = HorizonState(
            rollDegrees = smoothedRoll,
            isLandscape = isLandscape,
            isLevel = abs(smoothedRoll) < 2.2f
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
