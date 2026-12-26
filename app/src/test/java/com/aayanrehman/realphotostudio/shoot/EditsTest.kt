package com.aayanrehman.realphotostudio.shoot

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import com.aayanrehman.realphotostudio.camera.CameraLimits
import com.aayanrehman.realphotostudio.camera.CodeKind
import com.aayanrehman.realphotostudio.camera.ProControl
import com.aayanrehman.realphotostudio.camera.ProSettings
import com.aayanrehman.realphotostudio.camera.codeKind
import com.aayanrehman.realphotostudio.camera.codeLabel
import com.aayanrehman.realphotostudio.camera.moonSettings
import com.aayanrehman.realphotostudio.director.Language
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
        val draft = File(store.drafts, "draft.jpg").apply { writeText("photo") }
        val raw = File(store.drafts, "draft.dng").apply { writeText("raw") }
        val first = store.keep(draft, "portrait", raw)
        assertFalse(draft.exists())
        assertEquals("raw", first.raw.readText())
        assertEquals("portrait", store.latest("portrait")!!.shotId)

        val edit = store.saveEdit(first, gray())
        store.reload()
        assertEquals(2, store.photos.size)
        assertEquals("photo", first.file.readText())

        store.delete(edit)
        assertEquals(listOf(first), store.photos)
        store.delete(first)
        assertFalse(first.raw.exists())
    }

    @Test fun storeMovesPhotosFromTheFirstBuilds() {
        val app = RuntimeEnvironment.getApplication()
        File(app.filesDir, "shoot").apply { mkdirs() }.resolve("formal.jpg").writeText("old")
        assertEquals("old", PhotoStore(app).latest("formal")!!.file.readText())
    }

    @Test fun textAndDrawingAreInTheSavedPhoto() {
        val red = Color.rgb(255, 0, 0)
        val photo = gray().applyEdits(Edits(layers = listOf(StrokeLayer(listOf(0f to 0.5f, 1f to 0.5f), red, 0.05f))))
        assertEquals(red, photo.getPixel(150, 200))
        assertEquals(Color.rgb(100, 100, 100), photo.getPixel(150, 50))
    }

    @Test fun monoRemovesAllColor() {
        val blue = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(20, 60, 200)) }
        val pixel = blue.applyEdits(Edits().with(Look.MONO)).getPixel(1, 1)
        assertEquals(Color.red(pixel), Color.blue(pixel))
    }

    @Test fun aTapSelectsTheNearestText() {
        val layers = listOf(TextLayer("a", 0, 0.2f, 0.2f), StrokeLayer(emptyList(), 0), TextLayer("b", 0, 0.5f, 0.5f))
        assertEquals(2, layers.textAt(0.55f, 0.5f))
        assertEquals(null, layers.textAt(0.9f, 0.9f))
    }

    @Test fun storeKeepsVideos() {
        val app = RuntimeEnvironment.getApplication()
        val video = File(app.cacheDir, "1.mp4").apply { writeText("video") }
        val kept = PhotoStore(app).keep(video, "video")
        assertTrue(kept.isVideo)
        assertEquals("video/mp4", kept.mimeType)
        assertFalse(video.exists())
    }

    @Test fun onlyLinksAndPaymentsOpenApps() {
        assertEquals(CodeKind.LINK, codeKind("https://example.com/a"))
        assertEquals("example.com", codeLabel("https://example.com/a"))
        assertEquals(CodeKind.PAYMENT, codeKind("upi://pay?pa=a@b"))
        listOf("intent://x#Intent;end", "tel:123", "file:///data", "hello").forEach { assertEquals(CodeKind.TEXT, codeKind(it)) }
    }

    @Test fun settingsStayAfterARestart() {
        val prefs = RuntimeEnvironment.getApplication().getSharedPreferences("test", 0)
        assertEquals(AppSettings(), prefs.readSettings())
        val changed = AppSettings(Language.HINDI, TipMode.ASK, voice = false, autoSave = false, openCamera = true, friend = true, proof = false, moonAlert = true, goldenAlert = true)
        prefs.writeSettings(changed)
        assertEquals(changed, prefs.readSettings())
        // A choice from an older build stays.
        prefs.edit().clear().putString("tips", "OFF").commit()
        assertEquals(TipMode.OFF, prefs.readSettings().tips)
        prefs.edit().clear().putString("tips", "ASK").commit()
        assertEquals("the old usual choice becomes the new one", TipMode.AUTO, prefs.readSettings().tips)
        prefs.edit().clear().putBoolean("suggestions", false).commit()
        assertEquals(TipMode.OFF, prefs.readSettings().tips)
    }

    @Test fun theManifestListsEachShareApp() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        SocialApp.entries.forEach { assertTrue(it.packageName, "\"${it.packageName}\"" in manifest) }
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

    @Test fun theSealIsOnlyOnTheCopy() {
        val context = RuntimeEnvironment.getApplication()
        val file = File(context.filesDir, "1766700000000-portrait.jpg")
        Bitmap.createBitmap(900, 1200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(40, 90, 160)) }.let { plain -> file.outputStream().use { plain.compress(Bitmap.CompressFormat.JPEG, 95, it) } }
        val before = file.readBytes()
        val copy = sealedCopy(context, PhotoItem(file), android.graphics.Typeface.DEFAULT_BOLD)
        assertArrayEquals(before, file.readBytes())
        assertEquals("portrait", copy.shotId)
        val sealed = android.graphics.BitmapFactory.decodeFile(copy.file.path)
        assertEquals(900 to 1200, sealed.width to sealed.height)
        // The top is the photo. The corner has the gold of the seal.
        assertTrue(Color.blue(sealed.getPixel(450, 100)) > 140)
        val r = 900 * SEAL_SIZE / 2
        val gold = sealed.getPixel((900 - 900 * SEAL_EDGE - r * 1.98f).toInt() + 3, (1200 - 900 * SEAL_EDGE - r).toInt())
        assertTrue("$gold", Color.red(gold) > 200 && Color.blue(gold) < 190)
    }

    @Test fun roundNumbersGetALargerParty() = assertEquals(listOf(1, 10, 25, 50), (0..60).filter(::isRound))
}
