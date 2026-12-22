package com.aayanrehman.realphotostudio.director

import kotlin.math.abs

/** Finds the most important thing to correct. The order is light, position, pose, expression. */
fun nextCue(reading: FrameReading, shot: ShotSpec): Cue {
    val face = reading.faces.singleOrNull()
        ?: return if (reading.faces.isEmpty()) Cue.FIND_FACE else Cue.ONE_PERSON

    val faceLight = reading.light.face ?: reading.light.frame
    return when {
        faceLight < 60f && reading.light.frame - faceLight > 45f -> Cue.FACE_THE_LIGHT
        faceLight < 60f -> Cue.MORE_LIGHT
        faceLight > 225f -> Cue.LESS_LIGHT

        face.height < shot.faceHeight.start -> Cue.COME_CLOSER
        face.height > shot.faceHeight.endInclusive -> Cue.STEP_BACK
        abs(face.centerX - 0.5f) > 0.14f -> Cue.CENTER
        // Y increases toward the bottom. A face near the top means that the camera points too low.
        face.centerY < shot.faceCenterY.start -> Cue.RAISE_CAMERA
        face.centerY > shot.faceCenterY.endInclusive -> Cue.LOWER_CAMERA

        abs(face.roll) > 10f -> Cue.LEVEL_HEAD
        face.pitch > 12f -> Cue.CHIN_DOWN
        face.pitch < -12f -> Cue.CHIN_UP
        abs(face.yaw) < shot.turn.start -> Cue.TURN_SLIGHTLY
        abs(face.yaw) > shot.turn.endInclusive -> Cue.LOOK_AT_CAMERA

        (face.eyesOpen ?: 1f) < 0.5f -> Cue.OPEN_EYES
        shot.wantsSmile && (face.smile ?: 1f) < 0.35f -> Cue.SMILE
        else -> Cue.HOLD
    }
}

data class DirectorState(
    val cue: Cue,
    /** 0 to 1. The app takes the photo at 1. */
    val holdProgress: Float,
    val speak: Boolean,
    val capture: Boolean,
)

/** Adds time to the cues, so that the guidance is calm and the photo is steady. */
class Director(private val shot: ShotSpec) {
    private var shown = Cue.FIND_FACE
    private var candidate = Cue.FIND_FACE
    private var candidateSince: Long? = null
    private var holdSince: Long? = null
    private var lastSpokenCue: Cue? = null
    private var lastSpokenAt = 0L
    private var captured = false

    fun update(reading: FrameReading, nowMs: Long): DirectorState {
        val raw = nextCue(reading, shot)
        if (raw != candidate || candidateSince == null) {
            candidate = raw
            candidateSince = nowMs
        }
        if (nowMs - candidateSince!! >= SETTLE_MS) shown = candidate

        // The hold uses the raw cue. One bad frame starts the hold again.
        if (raw == Cue.HOLD) {
            if (holdSince == null) holdSince = nowMs
        } else {
            holdSince = null
        }
        val progress = holdSince?.let { ((nowMs - it).toFloat() / HOLD_MS).coerceIn(0f, 1f) } ?: 0f

        val capture = progress >= 1f && !captured
        if (capture) captured = true

        return DirectorState(shown, progress, shouldSpeak(nowMs), capture)
    }

    private fun shouldSpeak(nowMs: Long): Boolean {
        if (captured) return false
        val quietFor = nowMs - lastSpokenAt
        val speak = when {
            lastSpokenCue == null -> nowMs - candidateSince!! >= SETTLE_MS
            shown != lastSpokenCue -> quietFor >= MIN_GAP_MS
            shown == Cue.HOLD -> false
            else -> quietFor >= REPEAT_MS
        }
        if (speak) {
            lastSpokenCue = shown
            lastSpokenAt = nowMs
        }
        return speak
    }

    companion object {
        const val SETTLE_MS = 350L
        const val HOLD_MS = 1_200L
        const val MIN_GAP_MS = 1_800L
        const val REPEAT_MS = 6_000L
    }
}
