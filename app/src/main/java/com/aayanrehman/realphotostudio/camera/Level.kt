package com.aayanrehman.realphotostudio.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import com.aayanrehman.realphotostudio.director.Tilt
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Measures how the user holds the phone. It gives the level line, the angle for food, and the correct side up of a photo. */
class Level(context: Context) : SensorEventListener, AutoCloseable {
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val sensor: Sensor? = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val calm = FloatArray(3)
    private var started = false

    /** For the back camera. Null when the phone has no sensor, or before the first value. */
    @Volatile var tilt: Tilt? = null
        private set

    /** One of the `Surface.ROTATION` values. The app stays upright, but the photo follows the phone. */
    @Volatile var rotation: Int = Surface.ROTATION_0
        private set

    init {
        if (sensor != null) sensors.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
    }

    override fun onSensorChanged(event: SensorEvent) {
        // The hand always shakes a little.
        for (i in 0..2) calm[i] = if (started) calm[i] * 0.7f + event.values[i] * 0.3f else event.values[i]
        started = true
        tilt = tiltOf(calm[0], calm[1], calm[2])
        rotation = rotationOf(calm[0], calm[1], calm[2], rotation)
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
    override fun close() = sensors.unregisterListener(this)
}

/** The values are the direction "up", as the phone sees it: x to the right, y to the top, z out of the screen. */
internal fun tiltOf(x: Float, y: Float, z: Float): Tilt? {
    val size = sqrt(x * x + y * y + z * z)
    if (size < 1f) return null
    val down = Math.toDegrees(asin((z / size).coerceIn(-1f, 1f)).toDouble()).toFloat()
    val turn = Math.toDegrees(atan2(x, y).toDouble()).toFloat()
    // The user can also hold the phone sideways. Then the nearest quarter turn is level.
    return Tilt(down, turn - (turn / 90f).roundToInt() * 90f)
}

/** The new rotation. It changes only when the phone is clearly on a different side. */
internal fun rotationOf(x: Float, y: Float, z: Float, now: Int): Int {
    val size = sqrt(x * x + y * y + z * z)
    // A phone that points straight down has no upper side. Keep the last one.
    if (size < 1f || abs(z) / size > 0.85f) return now
    val strong = maxOf(abs(x), abs(y))
    val weak = minOf(abs(x), abs(y))
    if (strong < weak * 1.4f) return now
    return when {
        abs(x) > abs(y) -> if (x > 0) Surface.ROTATION_90 else Surface.ROTATION_270
        y > 0 -> Surface.ROTATION_0
        else -> Surface.ROTATION_180
    }
}
