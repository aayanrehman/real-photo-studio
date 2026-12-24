package com.aayanrehman.realphotostudio.director

import kotlin.math.abs

/**
 * Finds the most important thing to correct. The order is light, position, pose, expression.
 * [skip] holds the advice that the user does not want.
 *
 * No light rule uses the brightness of the face alone. Dark skin is darker than light skin in the same good light,
 * so that rule would be wrong for many people. The rules use the light of the place, pure white areas, and the
 * difference between the two sides of one face.
 */
fun nextCue(reading: FrameReading, shot: ShotSpec, skip: Set<Cue> = emptySet()): Cue {
    when (shot.subject) {
        Subject.PERSON -> Unit
        Subject.COUPLE, Subject.GROUP -> return peopleCue(reading, shot, skip)
        Subject.CHILD -> return childCue(reading, shot, skip)
        else -> return thingCue(reading, shot, skip)
    }
    val people = reading.people()
    val face = people.singleOrNull() ?: return if (people.isEmpty()) Cue.FIND_FACE else Cue.ONE_PERSON
    val fault = faults(reading, face, shot).firstOrNull()
    if (fault != null && fault.stage != Stage.EXPRESSION) return fault
    return advice(reading, face, shot).firstOrNull { it !in skip } ?: fault ?: Cue.HOLD
}

/** All corrections, in the order of the steps of a pose. Two or more people get one correction at a time. */
fun allCues(reading: FrameReading, shot: ShotSpec, skip: Set<Cue> = emptySet()): List<Cue> {
    val face = reading.people().singleOrNull()
    if (shot.subject != Subject.PERSON || face == null) return listOf(nextCue(reading, shot, skip)).filter { it != Cue.HOLD }
    return (faults(reading, face, shot) + advice(reading, face, shot).filter { it !in skip }).sortedBy { it.step }
}

/** Night mode joins many photos, so it needs much less light. */
internal fun isDark(reading: FrameReading): Boolean {
    val light = reading.light
    return if (reading.around.nightMode) light.level?.let { it < 0f } ?: (light.frame < 15f) else light.ev?.let { it < DARK_ROOM } ?: (light.frame < 45f)
}

/** The faults of the light are the same for one person and for many. */
internal fun lightFault(reading: FrameReading): Cue? {
    val light = reading.light
    return when {
        // The camera cannot keep both the face and the background, because the light is behind the person.
        light.blownBackground > 0.18f && light.frame - (light.face ?: light.frame) > 45f -> Cue.FACE_THE_LIGHT
        isDark(reading) -> Cue.MORE_LIGHT
        light.blownFace > 0.15f -> Cue.LESS_LIGHT
        else -> null
    }
}

private fun faults(reading: FrameReading, face: FaceReading, shot: ShotSpec): List<Cue> = buildList {
    lightFault(reading)?.let(::add)
    if (face.height < shot.faceHeight.start) add(Cue.COME_CLOSER)
    if (face.height > shot.faceHeight.endInclusive) add(Cue.STEP_BACK)
    if (abs(face.centerX - 0.5f) > 0.14f) add(Cue.CENTER)
    // Y increases toward the bottom. A face near the top means that the camera points too low.
    if (face.centerY < shot.faceCenterY.start) add(Cue.RAISE_CAMERA)
    if (face.centerY > shot.faceCenterY.endInclusive) add(Cue.LOWER_CAMERA)

    if (abs(face.roll) > 10f) add(Cue.LEVEL_HEAD)
    if (face.pitch > shot.pitch.endInclusive) add(Cue.CHIN_DOWN)
    if (face.pitch < shot.pitch.start) add(Cue.CHIN_UP)
    if (abs(face.yaw) < shot.turn.start) add(Cue.TURN_SLIGHTLY)
    if (abs(face.yaw) > shot.turn.endInclusive) add(Cue.LOOK_AT_CAMERA)

    if (!shot.looksDown && (face.eyesOpen ?: 1f) < 0.5f) add(Cue.OPEN_EYES)
    if (shot.wantsSmile && (face.smile ?: 1f) < 0.35f) add(Cue.SMILE)
}

private fun advice(reading: FrameReading, face: FaceReading, shot: ShotSpec): List<Cue> = buildList {
    val light = reading.light
    val scene = reading.scene
    val body = reading.body
    val wanted = shot.lightSide
    if (reading.lightToRemove() != null) add(Cue.REMOVE_LIGHT)
    if (reading.around.nightMode && (light.level ?: 9f) < 2.5f) add(Cue.USE_LIGHT)
    if (wanted == null) {
        if (abs(light.side) > 0.35f) add(Cue.EVEN_LIGHT)
    } else if (abs(wanted) > 0.15f && abs(light.side) > 0.1f && wanted * light.side < 0f) {
        add(Cue.MATCH_LIGHT)
    }
    // A long saree can hide the feet from the model, so this must not stop the photo.
    if (shot.fullBody && body?.showsFeet == false) add(Cue.SHOW_FEET)
    if (shot.plainBackground && (scene.busy ?: 0f) > 0.3f) add(Cue.PLAIN_BACKGROUND)
    if (shot.plainClothes && (scene.pattern ?: 0f) > 0.35f) add(Cue.PLAIN_CLOTHES)
    if (shot.plainBackground && (scene.contrast ?: 100f) < 9f) add(Cue.OTHER_COLOR)
    if (body != null) {
        if (shot.pose != null) {
            body.arms().toCorrect(shot.pose)?.let(::add)
        } else {
            // A raised arm always lifts one shoulder.
            if (!reading.around.inHand && (body.shoulderTilt ?: 0f) > 12f) add(Cue.LEVEL_SHOULDERS)
            if (!shot.handsNearFace && body.handNear(face)) add(Cue.HANDS_DOWN)
        }
    }
}

/** Below this value a phone must use a high ISO, and the photo becomes grainy. */
const val DARK_ROOM = 4.5f

data class DirectorState(
    val cue: Cue,
    /** 0 to 1. The app takes the photo at 1. */
    val holdProgress: Float,
    val speak: Boolean,
    val capture: Boolean,
    /** How many times the app already gave this cue. It selects the next solution. */
    val turn: Int = 0,
    /** The step of a pose, or null when there are no fixed steps. */
    val step: GuideStep? = null,
    /** Show the instruction of the step, not the cue. */
    val instruct: Boolean = false,
)

/** Adds time to the cues, so that the guidance is calm and the photo is steady. */
class Director(
    private val shot: ShotSpec,
    skip: Set<Cue> = emptySet(),
    /** After this time the director drops an advice, so that a person who stands far away does not wait. */
    private val patienceMs: Long = 20_000L,
) : Guidance {
    private val skipped = skip.toMutableSet()
    private var adviceSince: Long? = null
    private var shown = Cue.FIND_FACE
    private var candidate = Cue.FIND_FACE
    private var candidateSince: Long? = null
    private var holdSince: Long? = null
    private var lastSpokenCue: Cue? = null
    private var lastSpokenAt = 0L
    private var captured = false
    private var turn = 0
    private val holdMs get() = if (shot.subject.quick) QUICK_HOLD_MS else HOLD_MS

    override var auto = true
        set(value) {
            // Give the person the full time again after the change.
            if (value != field) holdSince = null
            field = value
        }

    private var lastAdvice: Cue? = null

    override fun update(reading: FrameReading, nowMs: Long): DirectorState {
        val raw = nextCue(reading, shot, skipped)
        if (raw != candidate || candidateSince == null) {
            candidate = raw
            candidateSince = nowMs
        }
        if (nowMs - candidateSince!! >= SETTLE_MS) shown = candidate

        if (!shown.advice || adviceSince == null || shown != lastAdvice) {
            adviceSince = if (shown.advice) nowMs else null
            lastAdvice = shown
        } else if (nowMs - adviceSince!! >= patienceMs) {
            skip(shown)
        }

        // The hold uses the raw cue. One bad frame starts the hold again.
        if (raw == Cue.HOLD && auto) {
            if (holdSince == null) holdSince = nowMs
        } else {
            holdSince = null
        }
        val progress = holdSince?.let { ((nowMs - it).toFloat() / holdMs).coerceIn(0f, 1f) } ?: 0f

        val capture = progress >= 1f && !captured
        if (capture) captured = true

        val speak = shouldSpeak(nowMs)
        return DirectorState(shown, progress, speak, capture, if (shown == lastSpokenCue) turn else 0)
    }

    override fun skip(cue: Cue) {
        if (cue.advice) skipped += cue
    }

    private fun shouldSpeak(nowMs: Long): Boolean {
        if (captured) return false
        val quietFor = nowMs - lastSpokenAt
        val speak = when {
            lastSpokenCue == null -> nowMs - candidateSince!! >= SETTLE_MS
            shown != lastSpokenCue -> quietFor >= MIN_GAP_MS
            shown == Cue.HOLD -> false
            // The app gives a different solution each time, and it waits longer each time.
            else -> quietFor >= REPEAT_MS * (turn + 1)
        }
        if (speak) {
            turn = if (shown == lastSpokenCue) turn + 1 else 0
            lastSpokenCue = shown
            lastSpokenAt = nowMs
        }
        return speak
    }

    companion object {
        const val SETTLE_MS = 350L
        const val HOLD_MS = 1_200L
        const val QUICK_HOLD_MS = 400L
        const val MIN_GAP_MS = 1_800L
        const val REPEAT_MS = 6_000L
    }
}
