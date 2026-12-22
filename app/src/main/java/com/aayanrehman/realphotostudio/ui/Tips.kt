package com.aayanrehman.realphotostudio.ui

import com.aayanrehman.realphotostudio.camera.CameraLimits
import com.aayanrehman.realphotostudio.camera.Metered
import com.aayanrehman.realphotostudio.camera.Scene
import com.aayanrehman.realphotostudio.camera.sceneFor
import com.aayanrehman.realphotostudio.director.Cue
import com.aayanrehman.realphotostudio.director.FrameReading
import com.aayanrehman.realphotostudio.director.Subject
import com.aayanrehman.realphotostudio.director.ThingType
import com.aayanrehman.realphotostudio.director.guessSubject
import com.aayanrehman.realphotostudio.director.isOutside
import com.aayanrehman.realphotostudio.director.lightToRemove
import com.aayanrehman.realphotostudio.director.lines
import com.aayanrehman.realphotostudio.director.nextCue
import com.aayanrehman.realphotostudio.director.people
import com.aayanrehman.realphotostudio.shoot.Shots
import com.aayanrehman.realphotostudio.shoot.Txt
import kotlin.math.abs

enum class TipKind { TOGETHER, EYES, ANGLE, CLOSER, STRAIGHT, LIGHT_BEHIND, LESS_LIGHT, MESS, DARKER, BRIGHTER, FLASH, ZOOM, TALL, SCENE }

/** One change to the camera, with the reason for it. Without [apply], only the user can do it, for example turn off a lamp. */
data class Tip(val kind: TipKind, val title: Txt, val reason: Txt, val apply: ((CameraSettings) -> CameraSettings)?)

/** The same words as in the Guided mode: the best solution, and a different one. */
private fun advice(kind: TipKind, cue: Cue, reading: FrameReading): Tip = cue.lines(reading).let { Tip(kind, it[0], it.getOrElse(1) { _ -> it[0] }, null) }

/** The most useful change for this frame, or null when the settings are good. The user always decides, or can undo it. */
fun findTip(
    mode: CameraMode, reading: FrameReading, settings: CameraSettings, limits: CameraLimits, metered: Metered?, still: Boolean?,
    /** The kinds that the user already answered. */
    done: Set<TipKind> = emptySet(),
): Tip? {
    if (mode == CameraMode.PRO) {
        if (!limits.manual || metered == null || settings.pro.iso != null || settings.pro.shutter != null) return null
        val scene: Scene = sceneFor(metered, reading.faces.size, still) ?: return null
        return Tip(TipKind.SCENE, scene.title, scene.reason) { it.copy(pro = scene.settings(metered, limits).copy(whiteBalance = it.pro.whiteBalance)) }
    }
    if (mode != CameraMode.PHOTO) return null
    val subject = reading.guessSubject()
    if (subject != null && subject != Subject.PERSON) return subjectTip(subject, reading, limits, settings, done)
    val face = reading.people().singleOrNull() ?: return null
    val light = reading.light
    // One tip moves the brightness by about one sixth of the range of the camera.
    val step = ((limits.exposure.last - limits.exposure.first) / 6).coerceAtLeast(1)
    return when {
        // Remove the cause first. A camera setting only hides it.
        TipKind.LIGHT_BEHIND !in done && reading.lightToRemove() != null -> advice(TipKind.LIGHT_BEHIND, Cue.REMOVE_LIGHT, reading)
        TipKind.LESS_LIGHT !in done && light.blownFace > 0.15f && reading.isOutside() == true -> advice(TipKind.LESS_LIGHT, Cue.LESS_LIGHT, reading)

        light.blownFace > 0.15f && settings.exposure > limits.exposure.first -> Tip(
            TipKind.DARKER, Txt("Make it darker", "रोशनी कम करें"),
            Txt("A part of the face is pure white.", "चेहरे का एक हिस्सा बिल्कुल सफ़ेद है।"),
        ) { it.copy(exposure = (it.exposure - step).coerceIn(limits.exposure)) }

        light.blownBackground > 0.18f && light.frame - (light.face ?: light.frame) > 45f && settings.exposure < limits.exposure.last -> Tip(
            TipKind.BRIGHTER, Txt("Make the face brighter", "चेहरा उजला करें"),
            Txt("The light is behind the face.", "रोशनी चेहरे के पीछे है।"),
        ) { it.copy(exposure = (it.exposure + step).coerceIn(limits.exposure)) }

        !reading.around.nightMode && (light.ev ?: 9f) < 2.5f && limits.anyFlash && settings.flash == Flash.OFF -> Tip(
            TipKind.FLASH, Txt("Turn the flash on", "फ़्लैश चालू करें"),
            Txt("This place is very dark.", "यहाँ बहुत अँधेरा है।"),
        ) { it.copy(flash = Flash.ON) }

        TipKind.MESS !in done && (reading.scene.busy ?: 0f) > 0.35f && reading.around.things.any { it.type == ThingType.MESS } ->
            advice(TipKind.MESS, Cue.PLAIN_BACKGROUND, reading)

        reading.body?.showsFeet == true && !settings.tall -> Tip(
            TipKind.TALL, Txt("Use the tall shape", "लंबा आकार चुनें"),
            Txt("The full body is in the picture.", "पूरा शरीर दिख रहा है।"),
        ) { it.copy(tall = true) }

        reading.body?.showsFeet != true && face.height in 0.1f..0.2f && abs(face.centerX - 0.5f) < 0.2f && settings.zoom < 1.5f && 2f in limits.zoom -> Tip(
            TipKind.ZOOM, Txt("Zoom to 2×", "2× ज़ूम करें"),
            Txt("The face is small. Zoom keeps its shape.", "चेहरा छोटा है। ज़ूम में वह असली जैसा रहता है।"),
        ) { it.copy(zoom = 2f) }

        else -> null
    }
}

/** Tips for groups, children, animals, food, products and views. They use the same rules as the Guided mode. */
private fun subjectTip(subject: Subject, reading: FrameReading, limits: CameraLimits, settings: CameraSettings, done: Set<TipKind>): Tip? {
    val seen = reading.copy(around = reading.around.copy(subject = subject))
    var cue = nextCue(seen, Shots.of(subject).spec)
    // A tip that the user already answered must not hide the next one.
    if (cue.advice && cue.tipKind in done) cue = nextCue(seen, Shots.of(subject).spec, Cue.entries.filter { it.tipKind in done }.toSet())
    val kind = cue.tipKind ?: return null
    if (kind in done) return null
    if (kind == TipKind.CLOSER) {
        val words = cue.lines(seen)
        // A zoom does the same as a step, when the camera has one.
        return if (settings.zoom < 1.5f && 2f in limits.zoom) Tip(kind, Txt("Zoom to 2×", "2× ज़ूम करें"), words[0]) { it.copy(zoom = 2f) } else advice(kind, cue, seen)
    }
    return advice(kind, cue, seen)
}

private val Cue.tipKind: TipKind?
    get() = when (this) {
        Cue.EVERYONE_IN, Cue.CLOSE_GAP, Cue.SAME_DISTANCE, Cue.TWO_ROWS -> TipKind.TOGETHER
        Cue.OPEN_EYES, Cue.EVERYONE_LOOKS -> TipKind.EYES
        Cue.EYE_LEVEL, Cue.FOOD_ANGLE -> TipKind.ANGLE
        Cue.COME_CLOSER -> TipKind.CLOSER
        Cue.LEVEL_PHONE -> TipKind.STRAIGHT
        Cue.REMOVE_LIGHT, Cue.FACE_THE_LIGHT -> TipKind.LIGHT_BEHIND
        Cue.LESS_LIGHT, Cue.BRIGHT_SKY -> TipKind.LESS_LIGHT
        Cue.PLAIN_BACKGROUND -> TipKind.MESS
        Cue.MORE_LIGHT -> TipKind.FLASH
        else -> null
    }

/** Shows a tip only when it stays correct for a moment, so that tips do not flicker. */
class TipPicker(stopped: Set<String>) {
    val done = TipKind.entries.filter { it.name in stopped }.toMutableSet()
    private var next: TipKind? = null
    private var since = 0L
    private var shown: Tip? = null
    private var lastSeen = 0L

    fun update(found: Tip?, nowMs: Long): Tip? {
        val tip = found?.takeIf { it.kind !in done }
        if (tip?.kind != next) {
            next = tip?.kind
            since = nowMs
        }
        if (tip != null && tip.kind == shown?.kind) lastSeen = nowMs
        if (tip != null && nowMs - since >= 1_200) {
            shown = tip
            lastSeen = nowMs
        } else if (nowMs - lastSeen > 2_500) {
            shown = null
        }
        return shown
    }

    /** Gives each kind of tip one time, until the camera opens again. */
    fun finish(kind: TipKind) {
        done += kind
        shown = null
    }
}
