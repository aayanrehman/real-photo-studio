package com.aayanrehman.realphotostudio.director

import com.aayanrehman.realphotostudio.shoot.Txt
import kotlin.math.abs

/** How good a place is for a photo: 0 to 100, with the one thing to improve. */
data class PlaceScore(val score: Int, val tip: Txt)

/**
 * Compares places by light and background. It is a guide to compare two places in one home, not an exact measure.
 * The user turns slowly, and the app keeps the best score.
 */
fun placeScore(reading: FrameReading): PlaceScore {
    val light = reading.light
    val bright = light.ev?.let { ((it - 3f) / 5f).coerceIn(0f, 1f) } ?: (light.frame / 110f).coerceIn(0f, 1f)
    val even = 1f - (abs(light.side) / 0.6f).coerceIn(0f, 1f)
    val clean = 1f - ((reading.scene.busy ?: 0.2f) / 0.5f).coerceIn(0f, 1f)
    val safe = 1f - (light.blownBackground / 0.3f).coerceIn(0f, 1f)
    val score = (bright * 40 + even * 15 + clean * 30 + safe * 15).toInt()
    val tip = when (minOf(bright, even, clean, safe)) {
        in 0.75f..1f -> Txt("Good light and a clean background", "अच्छी रोशनी और साफ़ बैकग्राउंड")
        bright -> Txt("Too dark. Go near a window", "अँधेरा है। खिड़की के पास जाइए")
        safe -> Txt("Bright light behind you. Turn around", "पीछे तेज़ रोशनी है। घूम जाइए")
        clean -> Txt("Many things behind you", "पीछे बहुत सामान है")
        else -> Txt("Light on one side only", "रोशनी सिर्फ़ एक तरफ़ है")
    }
    return PlaceScore(score, tip)
}
