package com.aayanrehman.realphotostudio.ui

import com.aayanrehman.realphotostudio.camera.CameraLimits
import com.aayanrehman.realphotostudio.camera.LumaGrid
import com.aayanrehman.realphotostudio.camera.colorStrength
import com.aayanrehman.realphotostudio.director.BodyReading
import com.aayanrehman.realphotostudio.director.FaceReading
import com.aayanrehman.realphotostudio.director.FrameReading
import com.aayanrehman.realphotostudio.director.LightReading
import com.aayanrehman.realphotostudio.director.Spot
import com.aayanrehman.realphotostudio.shoot.GUIDES
import com.aayanrehman.realphotostudio.shoot.Look
import com.aayanrehman.realphotostudio.shoot.Txt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TunedTest {
    private val limits = CameraLimits(0.5f..10f, -12..12)
    private val half = GUIDES.first { it.id == "pose-lapels" }.shot.spec
    private val full = GUIDES.first { it.shot.spec.fullBody && it.shot.spec.pose == null }.shot.spec
    private val why = Txt("", "")

    private fun face(height: Float, x: Float = 0.5f, y: Float = 0.3f) = FaceReading(x, y, height, 0f, 0f, 0f, 0.8f, 0.9f)
    private fun zoom(face: FaceReading, now: Float = 1f) = poseZoom(FrameReading(listOf(face), LightReading(120f, 110f)), half, now, limits)

    @Test fun zoomsOnlyWhenItHelps() {
        val low = half.faceHeight.start
        val near = zoom(face(low * 0.75f))
        assertEquals(1.6f, near!!, 0.05f)
        assertTrue("the new size is good", low * 0.75f * near in half.faceHeight)
        assertNull("the size is good", zoom(face(low * 1.3f)))
        assertNull("too far for a zoom", zoom(face(low * 0.3f)))
        assertNull("the person would leave the picture", zoom(face(low * 0.75f, x = 0.12f)))
        assertEquals("the person came close", 1f, zoom(face(half.faceHeight.endInclusive * 1.3f), 1.6f)!!, 0.3f)
        assertNull("nobody", poseZoom(FrameReading(emptyList(), LightReading(120f, null)), half, 1f, limits))
    }

    @Test fun keepsTheShoesInTheFrame() {
        val small = face(full.faceHeight.start * 0.8f, y = 0.3f)
        val feet = { y: Float -> BodyReading(aspect = 0.75f, leftAnkle = Spot(0.3f, y), rightAnkle = Spot(0.4f, y)) }
        assertNull(poseZoom(FrameReading(listOf(small), LightReading(120f, 110f), feet(0.93f)), full, 1f, limits))
        assertTrue(poseZoom(FrameReading(listOf(small), LightReading(120f, 110f), feet(0.7f)), full, 1f, limits)!! > 1f)
    }

    @Test fun joinsTheStepsOfTheLight() {
        val one = emptyList<Tuned>().with(TuneKind.LIGHT, 0f, 0.33f, why, 0)
        val two = one.with(TuneKind.LIGHT, 0.33f, 0.67f, why, 1, sameMove = true)
        assertEquals(listOf(Tuned(TuneKind.LIGHT, 0f, 0.67f, why, 0)), two)
        val back = two.with(TuneKind.ZOOM, 1f, 1.5f, why, 2).with(TuneKind.LIGHT, 0.67f, 0f, why, 3)
        assertEquals(listOf(TuneKind.ZOOM, TuneKind.LIGHT), back.map { it.kind })
        assertFalse("usual light has nothing to undo", back.last().active)
    }

    @Test fun measuresRealColorsAndLight() {
        assertEquals(0f, colorStrength(120, 128, 128)!!, 0.01f)
        assertTrue(colorStrength(120, 90, 190)!! > 0.5f)
        assertNull("black has no color", colorStrength(10, 90, 190))
        val bars = LumaGrid(10, 10, IntArray(100) { if (it < 75) 10 else 250 }).bars()
        assertEquals(1f, bars.first(), 0f)
        assertEquals(1f / 3, bars.last(), 0.01f)
        assertEquals(0f, bars[4], 0f)
    }

    @Test fun asksAboutColorLast() {
        val good = FaceReading(0.5f, 0.4f, 0.35f, 0f, 0f, 0f, 0.8f, 0.9f)
        fun tip(light: LightReading, settings: CameraSettings = CameraSettings()) =
            findTip(CameraMode.PHOTO, FrameReading(listOf(good), light), settings, limits, null, still = false)
        val flat = LightReading(120f, 110f, 8f, color = 0.08f)
        assertEquals(TipKind.COLOR, tip(flat)?.kind)
        assertEquals(Look.RICH, tip(flat)?.apply?.invoke(CameraSettings())?.look)
        assertNull("good colors", tip(flat.copy(color = 0.2f)))
        assertNull("a gray place has no color to make richer", tip(flat.copy(color = 0.02f)))
        assertNull("the user already has a filter", tip(flat, CameraSettings(look = Look.FILM)))
        assertEquals("the light comes first", TipKind.DARKER, tip(flat.copy(blownFace = 0.3f))?.kind)
    }
}
