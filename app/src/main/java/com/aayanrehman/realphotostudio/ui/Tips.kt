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
import com.aayanrehman.realphotostudio.shoot.Look
import com.aayanrehman.realphotostudio.shoot.Shots
import com.aayanrehman.realphotostudio.shoot.Txt
import com.aayanrehman.realphotostudio.director.ShotSpec
import kotlin.math.abs
import kotlin.math.roundToInt

enum class TipKind { TOGETHER, EYES, ANGLE, CLOSER, STRAIGHT, LIGHT_BEHIND, LESS_LIGHT, MESS, DARKER, BRIGHTER, FLASH, ZOOM, TALL, SCENE, COLOR }

/** An extra action on a tip card when there is more than one useful choice. */
data class TipOption(val label: Txt, val apply: ((CameraSettings) -> CameraSettings)?, val kind: TipKind? = null)

/** One change to the camera, with the reason for it. Without [apply], only the user can do it, for example turn off a lamp. */
data class Tip(
    val kind: TipKind,
    val title: Txt,
    val reason: Txt,
    /** Optional secondary choices shown as quick chips on the card. */
    val options: List<TipOption> = emptyList(),
    val apply: ((CameraSettings) -> CameraSettings)?,
)

/** The same words as in the Guided mode: the best solution, and a different one. */
private fun advice(kind: TipKind, cue: Cue, reading: FrameReading, options: List<TipOption> = emptyList()): Tip =
    cue.lines(reading).let { Tip(kind, it[0], it.getOrElse(1) { _ -> it[0] }, options = options, apply = null) }

/** Removes our own exposure compensation from measured EV so scene checks compare the real room light. */
fun sceneEv(ev: Float?, exposure: Int, limits: CameraLimits): Float? =
    ev?.let { it + exposure * limits.exposureStep }

/** The most useful change for this frame, or null when the settings are good. The user always decides, or can undo it. */
fun findTip(
    mode: CameraMode, reading: FrameReading, settings: CameraSettings, limits: CameraLimits, metered: Metered?, still: Boolean?,
    /** The kinds that the user already answered. */
    done: Set<TipKind> = emptySet(),
    /** True when the phone is held sideways. Portrait-only tips then stay quiet. */
    sideways: Boolean = false,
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
        // Remove the cause first. Offer a camera boost as a quick secondary option when safe.
        TipKind.LIGHT_BEHIND !in done && reading.lightToRemove() != null -> {
            val canBoost = TipKind.BRIGHTER !in done && light.blownFace <= 0.08f && settings.exposure < limits.exposure.last
            val extras = if (canBoost) listOf(
                TipOption(Txt("Boost face", "चेहरा उजला"), { it.copy(exposure = (it.exposure + step).coerceIn(limits.exposure)) }, TipKind.BRIGHTER),
            ) else emptyList()
            advice(TipKind.LIGHT_BEHIND, Cue.REMOVE_LIGHT, reading, extras)
        }
        TipKind.LESS_LIGHT !in done && light.blownFace > 0.15f && reading.isOutside() == true -> advice(TipKind.LESS_LIGHT, Cue.LESS_LIGHT, reading)

        TipKind.DARKER !in done && light.blownFace > 0.15f && settings.exposure > limits.exposure.first -> Tip(
            TipKind.DARKER, Txt("Make it darker", "रोशनी कम करें"),
            Txt("A part of the face is pure white.", "चेहरे का एक हिस्सा बिल्कुल सफ़ेद है।"),
        ) { it.copy(exposure = (it.exposure - step).coerceIn(limits.exposure)) }

        // Keep a dead zone below DARKER (0.15) so exposure never climbs and bounces back.
        TipKind.BRIGHTER !in done && light.blownBackground > 0.18f && light.blownFace <= 0.08f && light.frame - (light.face ?: light.frame) > 45f && settings.exposure < limits.exposure.last -> Tip(
            TipKind.BRIGHTER, Txt("Make the face brighter", "चेहरा उजला करें"),
            Txt("The light is behind the face.", "रोशनी चेहरे के पीछे है।"),
        ) { it.copy(exposure = (it.exposure + step).coerceIn(limits.exposure)) }

        !reading.around.nightMode && (light.ev ?: 9f) < 2.5f && limits.anyFlash && settings.flash == Flash.OFF -> Tip(
            TipKind.FLASH, Txt("Use auto flash", "ऑटो फ़्लैश चालू करें"),
            Txt("This place is very dark.", "यहाँ बहुत अँधेरा है।"),
        ) { it.copy(flash = Flash.AUTO) }

        TipKind.MESS !in done && (reading.scene.busy ?: 0f) > 0.35f && reading.around.things.any { it.type == ThingType.MESS } ->
            advice(TipKind.MESS, Cue.PLAIN_BACKGROUND, reading)

        reading.body?.showsFeet == true && settings.shape == PhotoShape.USUAL && !sideways -> Tip(
            TipKind.TALL, Txt("Use the tall shape", "लंबा आकार चुनें"),
            Txt("The full body is in the picture.", "पूरा शरीर दिख रहा है।"),
        ) { it.copy(shape = PhotoShape.TALL) }

        reading.body?.showsFeet != true && face.height in 0.1f..0.2f && abs(face.centerX - 0.5f) < 0.2f && settings.zoom < 1.5f && 2f in limits.zoom -> Tip(
            TipKind.ZOOM, Txt("Zoom to 2×", "2× ज़ूम करें"),
            Txt("The face is small. Zoom keeps its shape.", "चेहरा छोटा है। ज़ूम में वह असली जैसा रहता है।"),
        ) { it.copy(zoom = 2f) }

        // This one comes last, and always asks. It is an edit, so the photo loses its seal.
        TipKind.COLOR !in done && settings.look == Look.REAL && !reading.around.nightMode && light.frame > 60f && (light.color ?: 1f) in 0.045f..0.12f -> Tip(
            TipKind.COLOR, Txt("Richer color?", "रंग निखारें?"),
            Txt("The colors look flat. An edited photo has no real photo seal.", "रंग फीके हैं। बदली हुई फ़ोटो पर असली वाली मुहर नहीं लगती।"),
        ) { it.copy(look = Look.RICH) }

        else -> null
    }
}

/**
 * The zoom that gives the person the size of the pose, or null when no change is good.
 * A person who is much too far away must come closer: a large zoom makes the photo weak.
 */
fun poseZoom(reading: FrameReading, spec: ShotSpec, zoom: Float, limits: CameraLimits): Float? {
    val people = reading.people()
    val face = people.firstOrNull() ?: return null
    val low = spec.faceHeight.start
    val high = spec.faceHeight.endInclusive
    fun inside(new: Float): Boolean {
        val part = new / zoom
        val feet = listOfNotNull(reading.body?.leftAnkle, reading.body?.rightAnkle).maxOfOrNull { it.y }
        if (feet != null && spec.fullBody && 0.5f + (feet - 0.5f) * part > 0.96f) return false
        return people.all {
            val x = 0.5f + (it.centerX - 0.5f) * part
            val y = 0.5f + (it.centerY - 0.5f) * part
            x - it.width * part / 2 > 0.03f && x + it.width * part / 2 < 0.97f && y - it.height * part * 0.75f > 0.02f && y in spec.faceCenterY
        }
    }
    fun round(value: Float) = (value * 10).roundToInt() / 10f
    if (zoom > 1f && (face.height > high || !inside(zoom))) return round(zoom * minOf(0.8f, (low + high) / 2 / face.height)).coerceAtLeast(1f)
    if (face.height >= low) return null
    val wanted = round(zoom * low * 1.2f / face.height).coerceIn(1f, minOf(2f, limits.zoom.endInclusive))
    return wanted.takeIf { it / zoom >= 1.15f && face.height * it / zoom >= low && inside(it) }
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
    private val cooldown = mutableMapOf<TipKind, Long>()
    private var lastLightEv: Float? = null
    private var lastLightDir: Int = 0
    private var next: TipKind? = null
    private var since = 0L
    private var shown: Tip? = null
    private var lastSeen = 0L

    fun update(found: Tip?, nowMs: Long, ev: Float? = null): Tip? {
        val blockedByScene = found != null && isLightTip(found.kind) && lastLightDir != 0 &&
            (ev == null || lastLightEv == null || abs(ev - lastLightEv!!) < 1.0f)
        val cooling = found?.let { (cooldown[it.kind] ?: 0L) > nowMs } == true
        val tip = found?.takeIf { it.kind !in done && !cooling && !blockedByScene }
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

    /**
     * Finishes a tip. Accepted or auto-applied lighting tips cool down and wait until the scene light
     * changes by at least 1 EV before adjusting again. Refused or undone tips stay quiet for the session.
     */
    fun finish(kind: TipKind, accepted: Boolean = false, nowMs: Long = 0L, ev: Float? = null) {
        if (accepted && isLightTip(kind)) {
            cooldown[kind] = nowMs + 4_000L
            lastLightEv = ev
            lastLightDir = if (kind == TipKind.DARKER) -1 else 1
        } else {
            done += kind
        }
        shown = null
    }

    private fun isLightTip(kind: TipKind) = kind == TipKind.DARKER || kind == TipKind.BRIGHTER
}
