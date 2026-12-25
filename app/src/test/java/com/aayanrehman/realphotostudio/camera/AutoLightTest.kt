package com.aayanrehman.realphotostudio.camera

import com.aayanrehman.realphotostudio.director.LightReading
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoLightTest {
    private val limits = CameraLimits(exposure = -12..12)

    /** A simple camera: each EV makes the picture two times brighter. White is 255. */
    private fun see(face: Float, background: Float, ev: Float, exposure: Int): LightReading {
        val gain = 2f.pow(exposure / 3f)
        fun white(value: Float) = ((value * gain - 200f) / 110f).coerceIn(0f, 1f)
        val f = (face * gain).coerceAtMost(255f)
        val b = (background * gain).coerceAtMost(255f)
        return LightReading((f + 3 * b) / 4, f, ev, blownBackground = white(background), blownFace = white(face))
    }

    private fun run(auto: AutoLight, face: Float, background: Float, start: Int = 0, ev: Float = 8f, from: Long = 0L): List<Int> {
        var exposure = start
        return (0 until 200).map {
            exposure = auto.update(see(face, background, ev, exposure), ev, exposure, limits, from + it * 100L)
            exposure
        }
    }

    /** How many times the direction changes. */
    private fun turns(values: List<Int>) = values.zipWithNext { a, b -> b - a }.filter { it != 0 }.zipWithNext().count { (a, b) -> a * b < 0 }

    @Test fun goodLightStays() = assertTrue(run(AutoLight(), 110f, 130f).all { it == 0 })

    @Test fun aFaceInFrontOfAWindowGetsBrighterAndThenStays() {
        val values = run(AutoLight(), 55f, 250f)
        assertTrue("$values", values.last() in 1..3)
        assertEquals("one steady value", 1, values.takeLast(100).toSet().size)
        assertEquals("no jump", 1, values.zipWithNext { a, b -> kotlin.math.abs(a - b) }.max())
    }

    @Test fun aWhiteFaceGetsDarkerAndThenStays() {
        val values = run(AutoLight(), 260f, 200f)
        assertTrue("$values", values.last() < 0)
        assertEquals(1, values.takeLast(100).toSet().size)
    }

    @Test fun itNeverGoesUpAndDownAgainAndAgain() {
        for (face in 20..300 step 10) for (background in 20..400 step 20) {
            val values = run(AutoLight(), face.toFloat(), background.toFloat())
            assertTrue("face $face, background $background: $values", turns(values) <= 1)
            assertEquals("face $face, background $background", 1, values.takeLast(60).toSet().size)
        }
    }

    @Test fun aNewPlaceStartsFromTheUsualBrightness() {
        val auto = AutoLight()
        val window = run(auto, 55f, 250f).last()
        assertTrue(window > 0)
        assertEquals(0, run(auto, 110f, 130f, start = window, ev = 5f, from = 30_000L).last())
        assertTrue("it works again after that", run(auto, 55f, 250f, ev = 8f, from = 60_000L).last() > 0)
    }

    @Test fun skinToneAloneChangesNothing() {
        for (skin in 25..195 step 5) assertTrue("skin $skin", run(AutoLight(), skin.toFloat(), 130f).all { it == 0 })
    }
}
