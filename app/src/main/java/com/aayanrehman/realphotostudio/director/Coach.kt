package com.aayanrehman.realphotostudio.director

import com.aayanrehman.realphotostudio.shoot.Txt

/** The fixed steps of a pose, in the order that the user does them. */
enum class GuideStep(val title: Txt) {
    PLACE(Txt("Place", "जगह")),
    BODY(Txt("Body", "शरीर")),
    HANDS(Txt("Hands", "हाथ")),
    FACE(Txt("Face", "चेहरा")),
}

/** The step that this cue belongs to, or null when nothing is wrong. */
val Cue.step: GuideStep?
    get() = when (this) {
        Cue.LEVEL_SHOULDERS -> GuideStep.BODY
        Cue.LEFT_ARM, Cue.RIGHT_ARM, Cue.HANDS_DOWN -> GuideStep.HANDS
        else -> when (stage) {
            Stage.LIGHT, Stage.POSITION -> GuideStep.PLACE
            Stage.POSE, Stage.EXPRESSION -> GuideStep.FACE
            null -> null
        }
    }

/** Something that looks at the live picture and tells the user what to do. */
interface Guidance {
    /** False when the user wants to press the shutter alone. */
    var auto: Boolean
    fun update(reading: FrameReading, nowMs: Long): DirectorState
    /** The user does not want this advice for this photo. */
    fun skip(cue: Cue)
}

/**
 * Takes the user through the fixed steps of one pose. Each step first shows its instruction. Then the app checks the
 * parts that it can see, and corrects one thing at a time. The app cannot see all parts of a pose, for example crossed ankles.
 * Then the instruction stays for a moment, and the next step starts.
 */
class Coach(private val shot: ShotSpec, skip: Set<Cue> = emptySet()) : Guidance {
    private val skipped = skip.toMutableSet()
    private var step = GuideStep.PLACE
    private var stepSince: Long? = null
    private var shown: Cue? = null
    private var candidate: Cue? = null
    private var candidateSince = 0L
    private var adviceSince = 0L
    private var holdSince: Long? = null
    private var spoken: Any? = null
    private var spokenAt = 0L
    /** The user already heard the instruction of this step. */
    private var heard: GuideStep? = null
    private var repeats = 0
    private var captured = false

    override var auto = true
        set(value) {
            if (value != field) holdSince = null
            field = value
        }

    /** The user selects a step. */
    fun go(to: GuideStep) {
        step = to
        stepSince = null
        holdSince = null
    }

    /** "Next": drop the present correction when the photo is good without it, or go to the next step. */
    fun next() {
        val cue = shown
        if (cue != null && cue.advice) skip(cue) else GuideStep.entries.getOrNull(step.ordinal + 1)?.let(::go)
    }

    override fun skip(cue: Cue) {
        if (cue.advice) skipped += cue
    }

    override fun update(reading: FrameReading, nowMs: Long): DirectorState {
        val since = stepSince ?: nowMs.also { stepSince = it }
        // Later steps do not matter yet. An earlier step matters again when the person moves away.
        val wrong = allCues(reading, shot, skipped).firstOrNull { it.step!! <= step }
        if (wrong != candidate) {
            candidate = wrong
            candidateSince = nowMs
        }
        if (nowMs - candidateSince >= Director.SETTLE_MS && shown != candidate) {
            shown = candidate
            adviceSince = nowMs
        }
        shown?.let { if (it.advice && nowMs - adviceSince >= PATIENCE_MS) skip(it) }

        var read = nowMs - since >= readTime(step)
        val calm = wrong == null && shown == null
        if (calm && read && step != GuideStep.FACE) {
            go(GuideStep.entries[step.ordinal + 1])
            stepSince = nowMs
            // The new step has its own time.
            read = false
        }
        if (calm && read && step == GuideStep.FACE && auto) {
            if (holdSince == null) holdSince = nowMs
        } else {
            holdSince = null
        }
        val progress = holdSince?.let { ((nowMs - it).toFloat() / Director.HOLD_MS).coerceIn(0f, 1f) } ?: 0f
        val capture = progress >= 1f && !captured
        if (capture) captured = true

        // The instruction comes first. A person who left the correct place hears that at once.
        val fix = shown?.takeIf { nowMs - stepSince!! >= readTime(step) || it.step!! < step }
        val ready = step == GuideStep.FACE && calm && read
        val cue = fix ?: if (ready) Cue.HOLD else null
        val speak = shouldSpeak(cue ?: step, nowMs)
        return DirectorState(cue ?: Cue.HOLD, progress, speak, capture, if (fix != null) repeats else 0, step, instruct = cue == null)
    }

    private fun shouldSpeak(words: Any, nowMs: Long): Boolean {
        if (captured) return false
        val quiet = nowMs - spokenAt
        val speak = when {
            words is GuideStep -> words != heard
            words != spoken -> quiet >= Director.MIN_GAP_MS
            words == Cue.HOLD -> false
            else -> quiet >= Director.REPEAT_MS * (repeats + 1)
        }
        if (speak) {
            repeats = if (words == spoken) repeats + 1 else 0
            spoken = words
            if (words is GuideStep) heard = words
            spokenAt = nowMs
        }
        return speak
    }

    companion object {
        /** An advice stops after this time. */
        const val PATIENCE_MS = 12_000L

        /** The time to hear the instruction and to do it. */
        fun readTime(step: GuideStep) = when (step) {
            GuideStep.PLACE, GuideStep.FACE -> 4_500L
            GuideStep.BODY, GuideStep.HANDS -> 6_000L
        }
    }
}
