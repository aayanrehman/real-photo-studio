package com.aayanrehman.realphotostudio.ui

import com.aayanrehman.realphotostudio.camera.CameraLimits
import com.aayanrehman.realphotostudio.camera.Metered
import com.aayanrehman.realphotostudio.camera.Scene
import com.aayanrehman.realphotostudio.camera.sceneFor
import com.aayanrehman.realphotostudio.director.FrameReading
import com.aayanrehman.realphotostudio.shoot.Txt
import kotlin.math.abs

enum class TipKind { DARKER, BRIGHTER, FLASH, ZOOM, TALL, SCENE }

/** One change to the camera, with the reason for it. */
data class Tip(val kind: TipKind, val title: Txt, val reason: Txt, val apply: (CameraSettings) -> CameraSettings)

/** The most useful change for this frame, or null when the settings are good. The user always decides, or can undo it. */
fun findTip(mode: CameraMode, reading: FrameReading, settings: CameraSettings, limits: CameraLimits, metered: Metered?, still: Boolean?): Tip? {
    if (mode == CameraMode.PRO) {
        if (!limits.manual || metered == null || settings.pro.iso != null || settings.pro.shutter != null) return null
        val scene: Scene = sceneFor(metered, reading.faces.size, still) ?: return null
        return Tip(TipKind.SCENE, scene.title, scene.reason) { it.copy(pro = scene.settings(metered, limits).copy(whiteBalance = it.pro.whiteBalance)) }
    }
    if (mode != CameraMode.PHOTO) return null
    val face = reading.faces.singleOrNull() ?: return null
    val light = reading.light
    // One tip moves the brightness by about one sixth of the range of the camera.
    val step = ((limits.exposure.last - limits.exposure.first) / 6).coerceAtLeast(1)
    return when {
        light.blownFace > 0.15f && settings.exposure > limits.exposure.first -> Tip(
            TipKind.DARKER, Txt("Make it darker", "रोशनी कम करें"),
            Txt("A part of the face is pure white.", "चेहरे का एक हिस्सा बिल्कुल सफ़ेद है।"),
        ) { it.copy(exposure = (it.exposure - step).coerceIn(limits.exposure)) }

        light.blownBackground > 0.18f && light.frame - (light.face ?: light.frame) > 45f && settings.exposure < limits.exposure.last -> Tip(
            TipKind.BRIGHTER, Txt("Make the face brighter", "चेहरा उजला करें"),
            Txt("The light is behind the face.", "रोशनी चेहरे के पीछे है।"),
        ) { it.copy(exposure = (it.exposure + step).coerceIn(limits.exposure)) }

        (light.ev ?: 9f) < 2.5f && limits.hasFlash && settings.flash == Flash.OFF -> Tip(
            TipKind.FLASH, Txt("Turn the flash on", "फ़्लैश चालू करें"),
            Txt("This place is very dark.", "यहाँ बहुत अँधेरा है।"),
        ) { it.copy(flash = Flash.ON) }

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

/** Shows a tip only when it stays correct for a moment, so that tips do not flicker. */
class TipPicker(stopped: Set<String>) {
    private val done = TipKind.entries.filter { it.name in stopped }.toMutableSet()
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
