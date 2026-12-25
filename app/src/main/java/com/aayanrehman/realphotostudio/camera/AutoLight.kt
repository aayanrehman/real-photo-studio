package com.aayanrehman.realphotostudio.camera

import com.aayanrehman.realphotostudio.director.LightReading
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Sets the brightness for the face, in small steps, as a usual phone camera does.
 * It never uses the brightness of the skin alone. It looks for a face that is pure white, and for a strong light behind a face.
 */
class AutoLight {
    private var wanted = 0
    private var since = 0L
    private var lastStep = 0L
    /** After a step down, it does not go up again in the same light. Without this, the picture goes up and down again and again. */
    private var ceiling = Int.MAX_VALUE
    private var setAt: Float? = null

    /** The new exposure step. [sceneEv] is the light of the place without our own change. */
    fun update(light: LightReading, sceneEv: Float?, exposure: Int, limits: CameraLimits, nowMs: Long): Int {
        if (limits.exposure.isEmpty() || limits.exposure.first == limits.exposure.last) return exposure
        val step = (STEP_EV / limits.exposureStep).roundToInt().coerceAtLeast(1)
        val face = light.face
        val newPlace = setAt != null && sceneEv != null && abs(sceneEv - setAt!!) >= 1f
        if (newPlace) {
            ceiling = Int.MAX_VALUE
            if (exposure == 0) setAt = null
        }
        val next = when {
            face != null && light.blownFace > 0.12f -> -1
            face != null && light.blownBackground > 0.18f && light.blownFace <= 0.05f && light.frame - face > 45f -> 1
            // A new place starts from the usual brightness.
            newPlace && exposure != 0 -> if (exposure > 0) -1 else 1
            else -> 0
        }
        val returning = newPlace && next * exposure < 0
        if (next != wanted) {
            wanted = next
            since = nowMs
        }
        if (next == 0 || nowMs - since < SETTLE_MS || nowMs - lastStep < STEP_MS) return exposure
        val lowest = maxOf(limits.exposure.first, -(DOWN_EV / limits.exposureStep).roundToInt())
        val highest = minOf(limits.exposure.last, (UP_EV / limits.exposureStep).roundToInt(), ceiling)
        var new = exposure + next * step
        // On the way back, stop at zero.
        if (returning && new * exposure < 0) new = 0
        new = if (next > 0) minOf(new, maxOf(highest, exposure)) else maxOf(new, minOf(lowest, exposure))
        if (new == exposure) return exposure
        lastStep = nowMs
        if (!returning) {
            setAt = sceneEv
            if (next < 0) ceiling = new
        } else if (new == 0) {
            setAt = null
        }
        return new
    }

    private companion object {
        const val STEP_EV = 1f / 3f
        const val UP_EV = 1f
        const val DOWN_EV = 1.5f
        const val SETTLE_MS = 500L
        const val STEP_MS = 350L
    }
}
