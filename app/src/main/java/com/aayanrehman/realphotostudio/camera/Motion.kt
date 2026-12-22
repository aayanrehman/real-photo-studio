package com.aayanrehman.realphotostudio.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.sqrt

/** Tells if the phone is still: on a wall, a table or a tripod. */
class Motion(context: Context) : SensorEventListener, AutoCloseable {
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val gyroscope: Sensor? = sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private var turn = 1f

    /** Null when the phone has no gyroscope. */
    val still: Boolean? get() = if (gyroscope == null) null else turn < 0.03f

    init {
        if (gyroscope != null) sensors.registerListener(this, gyroscope, SensorManager.SENSOR_DELAY_UI)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val (x, y, z) = event.values
        // A quick move counts at once. The value needs about one second to become low again.
        val now = sqrt(x * x + y * y + z * z)
        turn = maxOf(now, turn * 0.85f + now * 0.15f)
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
    override fun close() = sensors.unregisterListener(this)
}
