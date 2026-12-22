package com.aayanrehman.realphotostudio.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs
import kotlin.math.atan2

/** The direction of the back camera, clockwise in degrees. The zero is not the north; only differences are useful. */
class Heading(context: Context) : SensorEventListener, AutoCloseable {
    private val sensors = context.getSystemService(SensorManager::class.java)

    // Many low-cost phones have no gyroscope. The compass sensor is less exact, but good enough for twelve directions.
    private val sensor: Sensor? = listOf(Sensor.TYPE_GAME_ROTATION_VECTOR, Sensor.TYPE_ROTATION_VECTOR, Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
        .firstNotNullOfOrNull { sensors.getDefaultSensor(it) }
    private val matrix = FloatArray(9)

    val available: Boolean get() = sensor != null

    /** Null when the phone points at the floor or at the ceiling. */
    @Volatile var degrees: Float? = null
        private set

    init {
        if (sensor != null) sensors.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
    }

    override fun onSensorChanged(event: SensorEvent) {
        // Some phones send more values than Android accepts here.
        SensorManager.getRotationMatrixFromVector(matrix, event.values.copyOf(minOf(event.values.size, 4)))
        degrees = lookDegrees(matrix)
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
    override fun close() = sensors.unregisterListener(this)
}

/** The back camera looks along the negative Z axis of the phone. The third column of the matrix is that axis. */
internal fun lookDegrees(matrix: FloatArray): Float? {
    val east = -matrix[2]
    val north = -matrix[5]
    val up = -matrix[8]
    if (abs(up) > 0.75f) return null
    return (Math.toDegrees(atan2(east, north).toDouble()).toFloat() + 360f) % 360f
}

/** The shortest turn, in degrees. A positive value is to the right. */
fun turnTo(target: Float, now: Float): Float {
    val turn = (target - now) % 360f
    return if (turn > 180f) turn - 360f else if (turn < -180f) turn + 360f else turn
}
