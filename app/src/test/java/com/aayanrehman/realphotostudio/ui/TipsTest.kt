package com.aayanrehman.realphotostudio.ui

import android.app.Application
import android.content.Context
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import com.aayanrehman.realphotostudio.camera.CameraLimits
import com.aayanrehman.realphotostudio.camera.LumaGrid
import com.aayanrehman.realphotostudio.camera.Metered
import com.aayanrehman.realphotostudio.camera.ProSettings
import com.aayanrehman.realphotostudio.camera.Region
import com.aayanrehman.realphotostudio.camera.ShotCheck
import com.aayanrehman.realphotostudio.camera.bestShot
import com.aayanrehman.realphotostudio.director.Around
import com.aayanrehman.realphotostudio.director.BrightSpot
import com.aayanrehman.realphotostudio.director.FaceReading
import com.aayanrehman.realphotostudio.director.FrameReading
import com.aayanrehman.realphotostudio.director.LightReading
import com.aayanrehman.realphotostudio.pay.Offer
import com.aayanrehman.realphotostudio.pay.isLocked
import com.aayanrehman.realphotostudio.shoot.IDEAS
import com.aayanrehman.realphotostudio.shoot.Pack
import com.aayanrehman.realphotostudio.shoot.Shots
import com.aayanrehman.realphotostudio.shoot.TipMemory
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class TipsTest {
    private val limits = CameraLimits(0.5f..10f, -12..12, true, 50..6400, 100_000L..1_000_000_000L, 10f)
    private val face = FaceReading(0.5f, 0.4f, 0.35f, 0f, 0f, 0f, 0.8f, 0.9f)
    private val light = LightReading(120f, 110f, 8f)
    private val day = Metered(1e10, 1.8f)

    private fun tip(face: FaceReading = this.face, light: LightReading = this.light, settings: CameraSettings = CameraSettings(), mode: CameraMode = CameraMode.PHOTO) =
        findTip(mode, FrameReading(listOf(face), light), settings, limits, day, still = false)

    @Test fun givesATipOnlyWhenSomethingIsWrong() {
        assertNull(tip())
        assertEquals(TipKind.ZOOM, tip(face.copy(height = 0.15f))?.kind)
        assertEquals(TipKind.DARKER, tip(light = light.copy(blownFace = 0.3f))?.kind)
        assertEquals(TipKind.BRIGHTER, tip(light = LightReading(170f, 60f, 8f, blownBackground = 0.4f))?.kind)
        assertEquals(TipKind.FLASH, tip(light = light.copy(ev = 1f))?.kind)
        assertNull(tip(face.copy(height = 0.15f), settings = CameraSettings(zoom = 2f)))
        assertEquals(TipKind.SCENE, tip(mode = CameraMode.PRO)?.kind)
        assertNull("the user already set it", tip(settings = CameraSettings(pro = ProSettings(iso = 100)), mode = CameraMode.PRO))
    }

    @Test fun removesTheCauseBeforeItChangesTheCamera() {
        val lamp = light.copy(blownFace = 0.3f, spot = BrightSpot(0.2f, 0.2f, 0.03f))
        val found = tip(light = lamp)!!
        assertEquals(TipKind.LIGHT_BEHIND, found.kind)
        assertNull("the app cannot turn off a lamp", found.apply)
        fun after(done: Set<TipKind>, around: Around = Around()) =
            findTip(CameraMode.PHOTO, FrameReading(listOf(face), lamp, around = around), CameraSettings(), limits, day, false, done)?.kind
        assertEquals(TipKind.DARKER, after(setOf(TipKind.LIGHT_BEHIND)))
        val dark = FrameReading(listOf(face), light.copy(ev = 1f), around = Around(nightMode = true))
        assertNull("night mode is better than the flash", findTip(CameraMode.PHOTO, dark, CameraSettings(), limits, day, false))
    }

    /** The app selects 9:16 for one full body. The outline must fit in that part of the picture. */
    @Test fun tallPosesFitInTheTallShape() {
        for (guide in com.aayanrehman.realphotostudio.shoot.GUIDES.filter { shapeFor(it.shot.spec) == PhotoShape.TALL }) {
            val picture = android.graphics.BitmapFactory.decodeResource(org.robolectric.RuntimeEnvironment.getApplication().resources, guide.outline)
            val side = picture.width / 8
            var outside = 0
            var all = 0
            for (y in 0 until picture.height step 4) for (x in 0 until picture.width step 4) if (picture.getPixel(x, y) ushr 24 > 60) { all++; if (x < side || x >= picture.width - side) outside++ }
            println("TALL ${guide.id} ${picture.width}x${picture.height} outside $outside of $all")
            assertTrue("${guide.id}: $outside of $all", outside < all / 50)
        }
    }

    /** The brightness of the skin alone must never start a tip. */
    @Test fun sameTipsForAllSkinTones() {
        for (skin in 25..235 step 5) assertNull("skin $skin", tip(light = light.copy(face = skin.toFloat())))
    }

    @Test fun tipsDoNotFlickerAndDoNotRepeat() {
        val zoom = tip(face.copy(height = 0.15f))!!
        val picker = TipPicker(emptySet())
        assertNull(picker.update(zoom, 0))
        assertNull(picker.update(zoom, 600))
        assertNotNull(picker.update(zoom, 1_300))
        assertNotNull("a short loss does not hide it", picker.update(null, 2_000))
        picker.finish(TipKind.ZOOM)
        assertNull(picker.update(zoom, 9_000))
        assertNull(picker.update(zoom, 12_000))
        assertNull(TipPicker(setOf("ZOOM")).let { it.update(zoom, 0); it.update(zoom, 5_000) })
    }

    @Test fun lightingTipsRearmAfterEvChangeAndFlashUsesAuto() {
        val flash = tip(light = light.copy(ev = 1f))!!
        assertEquals(Flash.AUTO, flash.apply?.invoke(CameraSettings())?.flash)

        val darker = tip(light = light.copy(blownFace = 0.3f))!!
        val picker = TipPicker(emptySet())
        assertNull(picker.update(darker, 0, ev = 10f))
        assertNotNull(picker.update(darker, 1_500, ev = 10f))
        picker.finish(TipKind.DARKER, accepted = true, nowMs = 1_500, ev = 10f)
        assertNull("stays quiet during cooldown", picker.update(darker, 4_000, ev = 10f))
        assertNull("stays quiet in same EV even after cooldown", picker.update(darker, 7_000, ev = 10.4f))
        assertNull("starts debounce after EV shifts by >= 1", picker.update(darker, 8_000, ev = 8.5f))
        assertNotNull("re-arms after EV shift and cooldown", picker.update(darker, 9_500, ev = 8.5f))
        // Undo stays undone for the rest of the session, even when EV shifts again.
        picker.finish(TipKind.DARKER, accepted = false, nowMs = 9_500, ev = 8.5f)
        assertNull(picker.update(darker, 18_000, ev = 12f))
        assertNull("undone tip stays quiet", picker.update(darker, 20_000, ev = 12f))
    }

    @Test fun backlitSceneSettlesAndDoesNotAlternate() {
        val picker = TipPicker(emptySet())
        var settings = CameraSettings()
        var adjustments = 0
        val trueSceneEv = 8f
        val backlit = LightReading(170f, 60f, 8f, blownBackground = 0.4f, blownFace = 0.02f)
        // Simulate 60 seconds of frames where measured EV drops as exposure compensation rises.
        for (sec in 0..60) {
            val now = sec * 1_000L
            val measuredEv = trueSceneEv - settings.exposure * limits.exposureStep
            val beforeExposure = settings.exposure
            val compensatedEv = sceneEv(measuredEv, beforeExposure, limits)
            val found = findTip(CameraMode.PHOTO, FrameReading(listOf(face), backlit.copy(ev = measuredEv)), settings, limits, day, still = false, done = picker.done)
            val shown = picker.update(found, now, ev = compensatedEv)
            if (shown?.apply != null) {
                settings = shown.apply!!.invoke(settings)
                picker.finish(shown.kind, accepted = true, nowMs = now, ev = compensatedEv)
                adjustments++
            }
        }
        assertEquals("settles after one exposure adjustment even when measured EV drops", 1, adjustments)
        assertTrue("exposure increased once", settings.exposure > 0)

        // Dead zone: BRIGHTER must not fire when face is already near clipping.
        val nearClip = backlit.copy(blownFace = 0.10f)
        assertNull(tip(light = nearClip, settings = settings))

        // Secondary option is offered on backlit LIGHT_BEHIND tip when safe.
        val lamp = backlit.copy(spot = BrightSpot(0.2f, 0.2f, 0.03f))
        val behind = tip(light = lamp)!!
        assertEquals(TipKind.LIGHT_BEHIND, behind.kind)
        assertEquals(1, behind.options.size)
        assertEquals(TipKind.BRIGHTER, behind.options.first().kind)
    }

    @Test fun learnsFromTheAnswers() {
        val memory = TipMemory(ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("test", 0))
        repeat(2) { memory.answer("ZOOM", false) }
        assertTrue(memory.stopped().isEmpty())
        memory.answer("ZOOM", true)
        repeat(2) { memory.answer("ZOOM", false) }
        assertTrue(memory.stopped().isEmpty())
        memory.answer("ZOOM", false)
        assertEquals(setOf("ZOOM"), memory.stopped())
        memory.clear()
        assertTrue(memory.stopped().isEmpty())
    }

    @Test fun picksTheBestPhoto() {
        val good = ShotCheck(face, 80.0)
        assertEquals(1, bestShot(listOf(ShotCheck(face.copy(eyesOpen = 0.1f), 100.0), good), false))
        assertEquals(1, bestShot(listOf(ShotCheck(null, 100.0), good), false))
        assertEquals(0, bestShot(listOf(good, ShotCheck(face, 10.0)), false))
        assertEquals(1, bestShot(listOf(ShotCheck(face.copy(smile = 0f), 80.0), good), true))
    }

    @Test fun nothingIsLockedWithoutOffers() {
        val offers = listOf(Offer("matrimony_pack", "Pack", "₹399", false))
        for (shot in Shots.all) {
            assertFalse(shot.id, isLocked(shot, emptyList(), emptySet()))
            assertFalse(shot.id, isLocked(shot, offers, setOf("matrimony_pack")))
            assertFalse(shot.id, isLocked(shot, offers, setOf("yearly")))
        }
        for (pack in Pack.entries) assertFalse("the first photo of ${pack.name} is free", isLocked(pack.shots.first(), offers, emptySet()))
    }

    /** The same photo is in many places. The lock must be the same in all of them. */
    @Test fun thePaidPhotosAreLockedInAllPlaces() {
        val offers = listOf(Offer("matrimony_pack", "Pack", "₹399", false))
        fun lockedIn(pack: Pack) = pack.shots.filter { isLocked(it, offers, emptySet()) }.map { it.id }
        assertEquals(listOf("traditional", "formal", "full"), lockedIn(Pack.MATRIMONY))
        assertEquals(listOf("formal"), lockedIn(Pack.WORK))
        assertEquals(listOf("full"), lockedIn(Pack.DATING))
        assertEquals(emptyList<String>(), lockedIn(Pack.EVERYDAY))
        assertTrue(isLocked(IDEAS.first { it.id == "saree" }.shot, offers, emptySet()))
    }

    /** The limit for "busy" must agree with pictures, not only with drawings. */
    @Test fun aPlainWallIsNotBusy() {
        fun busy(name: String) = LumaGrid.from(BitmapFactory.decodeFile(File("src/test/resources/photos/$name.jpg").path), 128)
            .edges(Region(0f, 0f, 1f, 0.35f), Region(0.25f, 0f, 0.75f, 0.5f))
        val values = listOf("a_formal", "b_formal", "b_portrait", "a_portrait", "a_candid", "a_casual", "a_full", "b_full").associateWith(::busy)
        println("BUSY $values")
        assertTrue("$values", values.getValue("b_formal") < 0.3f)
    }
}
