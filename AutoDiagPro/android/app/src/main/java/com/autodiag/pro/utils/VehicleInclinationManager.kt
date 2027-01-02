package com.autodiag.pro.utils

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.atan2
import kotlin.math.sqrt

data class InclinationData(
    val pitchDeg: Float = 0f,
    val rollDeg: Float = 0f,
    val isAvailable: Boolean = false
)

class VehicleInclinationManager(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val rotationVectorSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        ?: sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)

    private val _inclination = MutableStateFlow(InclinationData())
    val inclination: StateFlow<InclinationData> = _inclination

    private var pitchOffset = 0f
    private var rollOffset = 0f

    init {
        rotationVectorSensor?.let { sensor ->
            sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
        }
    }

    fun calibrateZero() {
        val current = _inclination.value
        pitchOffset = current.pitchDeg
        rollOffset = current.rollDeg
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR || event.sensor.type == Sensor.TYPE_GRAVITY) {
            if (event.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                val rotMatrix = FloatArray(9)
                SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                val orientation = FloatArray(3)
                SensorManager.getOrientation(rotMatrix, orientation)
                val roll = Math.toDegrees(orientation[1].toDouble()).toFloat()
                val pitch = Math.toDegrees(orientation[2].toDouble()).toFloat()
                _inclination.value = InclinationData(
                    pitchDeg = pitch - pitchOffset,
                    rollDeg = roll - rollOffset,
                    isAvailable = true
                )
            } else {
                val gx = event.values[0].toDouble()
                val gy = event.values[1].toDouble()
                val gz = event.values[2].toDouble()
                val roll = Math.toDegrees(atan2(gx, gz)).toFloat()
                val pitch = Math.toDegrees(atan2(-gy, sqrt(gx * gx + gz * gz))).toFloat()
                _inclination.value = InclinationData(
                    pitchDeg = pitch - pitchOffset,
                    rollDeg = roll - rollOffset,
                    isAvailable = true
                )
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
