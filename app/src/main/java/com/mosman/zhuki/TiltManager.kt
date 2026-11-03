package com.mosman.zhuki

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.sqrt

class TiltManager(context: Context) : SensorEventListener {

    var tiltX = 0f; private set
    var tiltY = 0f; private set

    private val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var registered = false

    fun register() {
        if (sensor != null && !registered) {
            sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
            registered = true
        }
    }

    fun unregister() {
        if (registered) {
            sm.unregisterListener(this)
            registered = false
        }
    }

    override fun onSensorChanged(e: SensorEvent) {
        val gx = e.values[0]; val gy = e.values[1]; val gz = e.values[2]
        val norm = sqrt(gx * gx + gy * gy + gz * gz)
        if (norm == 0f) return
        tiltX = -(gx / norm)
        tiltY = +(gy / norm)
    }

    override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
}