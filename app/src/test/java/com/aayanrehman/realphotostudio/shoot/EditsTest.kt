package com.aayanrehman.realphotostudio.shoot

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import com.aayanrehman.realphotostudio.camera.CameraLimits
import com.aayanrehman.realphotostudio.camera.ProControl
import com.aayanrehman.realphotostudio.camera.ProSettings
import com.aayanrehman.realphotostudio.camera.moonSettings
import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class EditsTest {
    private fun gray() = Bitmap.createBitmap(300, 400, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(100, 100, 100)) }

    @Test fun noEditKeepsTheColors() = assertEquals(Color.rgb(100, 100, 100), gray().applyEdits(Edits()).getPixel(10, 10))

    @Test fun lightAndWarmthChangeTheColors() {
        assertTrue(Color.green(gray().applyEdits(Edits(brightness = 0.5f)).getPixel(5, 5)) > 100)
        val warm = gray().applyEdits(Edits(warmth = 1f)).getPixel(5, 5)
        assertTrue(Color.red(warm) > Color.blue(warm))
    }

    @Test fun rotatesAndCrops() {
        val turned = gray().applyEdits(Edits(quarterTurns = 1))
        assertEquals(400 to 300, turned.width to turned.height)
        val square = gray().applyEdits(Edits(crop = Crop.SQUARE))
        assertEquals(300 to 300, square.width to square.height)
    }

    @Test fun cropStaysInTheCenter() {
        assertArrayEquals(intArrayOf(0, 50, 300, 300), cropArea(300, 400, 1f))
        assertArrayEquals(intArrayOf(50, 0, 300, 300), cropArea(400, 300, 1f))
    }

    @Test fun storeKeepsEditsAndDeletes() {
        val store = PhotoStore(RuntimeEnvironment.getApplication())
        store.draft.writeText("photo")
        val first = store.keepDraft("portrait")
        assertFalse(store.draft.exists())
        assertEquals("portrait", store.latest("portrait")!!.shotId)

        val edit = store.saveEdit(first, gray())
        store.reload()
        assertEquals(2, store.photos.size)
        assertEquals("photo", first.file.readText())

        store.delete(edit)
        assertEquals(listOf(first), store.photos)
    }

    @Test fun storeMovesPhotosFromTheFirstBuilds() {
        val app = RuntimeEnvironment.getApplication()
        File(app.filesDir, "shoot").apply { mkdirs() }.resolve("formal.jpg").writeText("old")
        assertEquals("old", PhotoStore(app).latest("formal")!!.file.readText())
    }

    @Test fun manualControlsStayInTheLimitsOfThePhone() {
        val limits = CameraLimits(iso = 100..800, shutter = 1_000_000L..100_000_000L, nearestFocus = 10f)
        val iso = ProControl.ISO.steps(limits)
        assertEquals(listOf(null, 100, 200, 400, 800), iso.map { it.apply(ProSettings()).iso })
        assertEquals(2, ProControl.ISO.selected(iso, ProSettings(iso = 200)))
        assertEquals(ProSettings(iso = 100, shutter = 4_000_000L, focus = 0f), moonSettings(limits))
    }

    @Test fun phonesWithoutManualControlStayAutomatic() {
        assertEquals(ProSettings(), moonSettings(CameraLimits()))
        assertEquals(1, ProControl.SHUTTER.steps(CameraLimits()).size)
    }
}
