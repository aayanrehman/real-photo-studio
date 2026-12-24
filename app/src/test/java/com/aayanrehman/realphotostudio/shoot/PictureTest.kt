package com.aayanrehman.realphotostudio.shoot

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.aayanrehman.realphotostudio.proof.honest
import java.io.File
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The mask of a real model (MediaPipe selfie segmenter), made on a computer from an example photo. */
fun exampleMask(name: String): Mask {
    val picture = BitmapFactory.decodeFile("src/test/resources/masks/$name.png")
    val pixels = IntArray(picture.width * picture.height)
    picture.getPixels(pixels, 0, picture.width, 0, 0, picture.width, picture.height)
    return Mask(picture.width, picture.height, FloatArray(pixels.size) { (pixels[it] and 0xFF) / 255f })
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class PictureTest {
    private fun art(name: String): Bitmap = BitmapFactory.decodeFile(if (name.startsWith("bg_")) "src/main/res/drawable-nodpi/$name.jpg" else "src/test/resources/photos/$name.jpg")
    private fun plain(color: Int, w: Int = 200, h: Int = 200) = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }

    /** A red person in the middle of a green place. */
    private val photo = plain(Color.GREEN).apply { for (y in 50 until 150) for (x in 50 until 150) setPixel(x, y, Color.RED) }
    private val mask = Mask(100, 100, FloatArray(10_000) { if (it % 100 in 25 until 75 && it / 100 in 25 until 75) 1f else 0f })

    @Test fun changesOnlyTheBackground() {
        val done = changeBackground(photo, mask, Backdrop.Plain(Color.BLUE)) { photo }
        assertEquals(Color.RED, done.getPixel(100, 100))
        assertEquals(Color.BLUE, done.getPixel(10, 10))
        assertEquals(photo.width to photo.height, done.width to done.height)
    }

    @Test fun theBlurHasNoGlowOfThePerson() {
        val done = changeBackground(photo, mask, Backdrop.Blur(1f)) { photo }
        val near = done.getPixel(42, 100)
        assertTrue("red ${Color.red(near)} next to the person", Color.red(near) < 25)
        assertTrue(Color.green(near) > 225)
    }

    @Test fun aNewSceneKeepsTheBrightnessOfTheSkin() {
        val skin = plain(Color.rgb(120, 85, 65))
        val done = changeBackground(skin, Mask(1, 1, floatArrayOf(1f)), Backdrop.Own(plain(Color.rgb(20, 30, 90)))) { skin }.getPixel(100, 100)
        assertTrue(abs(Color.red(done) + Color.green(done) + Color.blue(done) - 270) < 20)
    }

    @Test fun straightensWithoutEmptyCorners() {
        for (degrees in listOf(-15f, -4f, 7f, 15f)) {
            val done = plain(Color.WHITE, 300, 400).applyEdits(Edits(straighten = degrees))
            for ((x, y) in listOf(0 to 0, 299 to 0, 0 to 399, 299 to 399)) assertEquals("$degrees at $x, $y", 255, Color.red(done.getPixel(x, y)))
        }
    }

    @Test fun mirrorChangesLeftAndRight() {
        val half = plain(Color.WHITE).apply { for (y in 0 until 200) for (x in 0 until 100) setPixel(x, y, Color.BLACK) }
        assertEquals(Color.WHITE, half.applyEdits(Edits(mirror = true)).getPixel(20, 100))
    }

    @Test fun autoFixHelpsADarkPhotoAndLeavesAGoodOne() {
        val good = art("a_portrait")
        val dark = good.applyEdits(Edits(brightness = -0.8f, contrast = -0.4f))
        assertTrue(autoEdits(dark).brightness > 0.15f)
        assertTrue(abs(autoEdits(good).brightness) < 0.2f)
        // The one-tap correction keeps the signature.
        assertTrue(autoEdits(dark).honest && autoEdits(good).honest)
    }

    @Test fun onlyHonestEditsKeepTheSignature() {
        assertTrue(Edits(straighten = 3f).honest)
        for (edit in listOf(Edits(backdrop = Backdrop.Blur(0.3f)), Edits(style = Style.SKETCH), Edits(mirror = true), Edits(vignette = 0.2f), Edits(sharpness = 0.2f))) assertFalse(edit.honest)
    }

    /** Writes the results, so that a person can look at them: app/build/screens/look-*.png */
    @Test fun writesExamples() {
        val folder = File("build/screens").apply { mkdirs() }
        fun save(name: String, picture: Bitmap) = File(folder, "look-$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        for (name in listOf("a_casual", "a_full")) {
            val from = art(name)
            val cut = exampleMask(name)
            save("$name-blur", changeBackground(from, cut, Backdrop.Blur(0.6f)) { from })
            save("$name-garden", changeBackground(from, cut, Backdrop.Own(art("bg_garden"))) { from })
            save("$name-white", changeBackground(from, cut, Backdrop.Plain(Color.WHITE)) { from })
        }
        for (style in Style.entries) save("style-$style".lowercase(), art("a_portrait").withStyle(style))
    }
}
