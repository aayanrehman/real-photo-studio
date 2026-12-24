package com.aayanrehman.realphotostudio.camera

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class SelfieTest {
    /** The real place, not mirrored: red at the top left, blue at the top right, green below. */
    private val place = Bitmap.createBitmap(120, 160, Bitmap.Config.ARGB_8888).apply {
        for (y in 0 until 160) for (x in 0 until 120) setPixel(x, y, if (y >= 80) Color.GREEN else if (x < 60) Color.RED else Color.BLUE)
    }

    /** The screen shows a front camera like a mirror. The file must show the same, also in an app that ignores the marks. */
    @Test fun theFileIsTheSameAsTheScreen() {
        val marks = mapOf(0 to ExifInterface.ORIENTATION_NORMAL, 90 to ExifInterface.ORIENTATION_ROTATE_90, 180 to ExifInterface.ORIENTATION_ROTATE_180, 270 to ExifInterface.ORIENTATION_ROTATE_270)
        for ((degrees, mark) in marks) {
            val file = File.createTempFile("selfie", ".jpg")
            // The sensor is turned in the phone, so the file has turned pixels and a mark.
            val sensor = Bitmap.createBitmap(place, 0, 0, 120, 160, Matrix().apply { postRotate(-degrees.toFloat()) }, true)
            file.outputStream().use { sensor.compress(Bitmap.CompressFormat.JPEG, 100, it) }
            ExifInterface(file).apply {
                setAttribute(ExifInterface.TAG_ORIENTATION, mark.toString())
                setAttribute(ExifInterface.TAG_MODEL, "Test phone")
                setLatLong(40.5, -73.5)
                saveAttributes()
            }

            file.keepAsSeen()

            val pixels = BitmapFactory.decodeFile(file.path)
            assertEquals("$degrees", 120 to 160, pixels.width to pixels.height)
            val left = pixels.getPixel(25, 30)
            val right = pixels.getPixel(95, 30)
            assertTrue("$degrees: blue is at the left", Color.blue(left) > 200 && Color.red(left) < 50)
            assertTrue("$degrees: red is at the right", Color.red(right) > 200 && Color.blue(right) < 50)
            assertTrue("$degrees: green is below", Color.green(pixels.getPixel(60, 130)) > 200)
            val facts = ExifInterface(file)
            assertEquals(0, facts.rotationDegrees)
            assertFalse(facts.isFlipped)
            assertEquals("Test phone", facts.getAttribute(ExifInterface.TAG_MODEL))
            assertEquals(40.5, facts.latLong!![0], 0.001)
            assertFalse(File(file.path + ".new").exists())
            file.delete()
        }
    }
}
