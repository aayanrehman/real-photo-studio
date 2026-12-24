package com.aayanrehman.realphotostudio.director

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/** A point on the body. Both values use the frame height as the unit, so that angles are correct. */
data class Spot(val x: Float, val y: Float)

/** The parts of the body that the camera sees. Left and right are those of the person. */
data class BodyReading(
    /** The frame width divided by its height. */
    val aspect: Float = 0.75f,
    val leftShoulder: Spot? = null,
    val rightShoulder: Spot? = null,
    val leftElbow: Spot? = null,
    val rightElbow: Spot? = null,
    val leftWrist: Spot? = null,
    val rightWrist: Spot? = null,
    val leftHip: Spot? = null,
    val rightHip: Spot? = null,
    val leftAnkle: Spot? = null,
    val rightAnkle: Spot? = null,
    val leftEye: Spot? = null,
    val rightEye: Spot? = null,
) {
    val showsFeet: Boolean get() = leftAnkle != null && rightAnkle != null

    /** Degrees between the shoulder line and a level line. */
    val shoulderTilt: Float?
        get() {
            val a = leftShoulder ?: return null
            val b = rightShoulder ?: return null
            // A person who stands sideways has a short shoulder line. Its angle means nothing.
            if (abs(a.x - b.x) < 0.08f) return null
            return Math.toDegrees(atan2(abs(a.y - b.y), abs(a.x - b.x)).toDouble()).toFloat()
        }

    fun handNear(face: FaceReading): Boolean = listOfNotNull(leftWrist, rightWrist).any {
        hypot(it.x - face.centerX * aspect, it.y - face.centerY) < face.height * 0.6f
    }

    fun arms() = ArmPose(angle(leftShoulder, leftElbow), angle(leftElbow, leftWrist), angle(rightShoulder, rightElbow), angle(rightElbow, rightWrist))
}

/** The directions of the arms, in radians. Null means that the arm part is not in the picture. */
data class ArmPose(val leftUpper: Float?, val leftLower: Float?, val rightUpper: Float?, val rightLower: Float?) {
    /** The same pose in a mirror. A selfie is often a mirror picture. */
    fun mirrored() = ArmPose(rightUpper?.flip(), rightLower?.flip(), leftUpper?.flip(), leftLower?.flip())

    /** The arm that is most different from [target], or null when both are near enough. */
    fun toCorrect(target: ArmPose): Cue? {
        return worst(nearest(target)).takeIf { it.second > LIMIT }?.first
    }

    /** [target] or its mirror. Use the mirror only when it is clearly nearer. A tie must not change the arm that the voice names. */
    fun nearest(target: ArmPose): ArmPose =
        target.mirrored().let { if (worst(it).second < worst(target).second - 0.1f) it else target }

    private fun worst(target: ArmPose): Pair<Cue, Float> {
        val left = maxOf(difference(leftUpper, target.leftUpper), difference(leftLower, target.leftLower))
        val right = maxOf(difference(rightUpper, target.rightUpper), difference(rightLower, target.rightLower))
        return if (left >= right) Cue.LEFT_ARM to left else Cue.RIGHT_ARM to right
    }

    private companion object {
        const val LIMIT = 0.6f // About 35 degrees.
        const val TURN = (2 * PI).toFloat()
        fun Float.flip() = PI.toFloat() - this
        fun difference(a: Float?, b: Float?): Float {
            if (a == null || b == null) return 0f
            val turn = abs(a - b) % TURN
            return minOf(turn, TURN - turn)
        }
    }
}

private fun angle(from: Spot?, to: Spot?): Float? = if (from == null || to == null) null else atan2(to.y - from.y, to.x - from.x)
