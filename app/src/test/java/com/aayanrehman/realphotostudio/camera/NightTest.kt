package com.aayanrehman.realphotostudio.camera

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import java.io.File
import java.util.Random
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class NightTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun nightModeDoesNotGoOnAndOffAgain() {
        val sensor = NightSensor()
        repeat(2) { assertFalse(sensor.update(3f)) }
        assertFalse("a hand in front of the camera", sensor.update(8f))
        repeat(2) { sensor.update(3f) }
        assertTrue(sensor.update(3f))
        repeat(9) { assertTrue("near the limit it stays on", sensor.update(5f)) }
        repeat(2) { sensor.update(8f) }
        assertFalse(sensor.update(8f))
        assertFalse(sensor.update(null))
    }

    /** A dark copy of a photo with grain. Each copy has a different position, as from a hand. A white ball moves. */
    private fun burst(): Pair<Bitmap, List<File>> {
        val photo = Bitmap.createScaledBitmap(BitmapFactory.decodeFile("src/main/res/drawable-nodpi/a_full.jpg"), 600, 800, true)
        val moves = listOf(0 to 0, 9 to -6, -14 to 4, 5 to 11, -7 to -9, 12 to 3)
        fun make(index: Int, noise: Double, ball: Boolean): Bitmap {
            val out = Bitmap.createBitmap(600, 800, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            canvas.drawBitmap(photo, moves[index].first.toFloat(), moves[index].second.toFloat(), null)
            if (ball) canvas.drawCircle(80f + index * 60, 90f, 22f, Paint().apply { color = Color.WHITE })
            val pixels = IntArray(600 * 800)
            out.getPixels(pixels, 0, 600, 0, 0, 600, 800)
            val random = Random(index.toLong())
            for (i in pixels.indices) {
                fun dark(shift: Int) = ((pixels[i] shr shift and 0xFF) * 0.25 + random.nextGaussian() * noise).toInt().coerceIn(0, 255)
                pixels[i] = Color.rgb(dark(16), dark(8), dark(0))
            }
            out.setPixels(pixels, 0, 600, 0, 0, 600, 800)
            return out
        }
        val files = moves.indices.map { index ->
            File(folder.root, "$index.jpg").also { file -> file.outputStream().use { make(index, 9.0, true).compress(Bitmap.CompressFormat.JPEG, 97, it) } }
        }
        return make(0, 0.0, true) to files
    }

    @Test fun joinsADarkBurst() {
        val (clean, files) = burst()
        val curve = liftCurve(LumaGrid.from(clean, 480).mean())
        val joined = joinNight(files, 0)
        val single = BitmapFactory.decodeFile(files[0].path)
        /** The mean error against the photo without grain, in the middle, where all copies overlap. */
        fun error(photo: Bitmap, lift: Boolean): Double {
            var sum = 0L
            var count = 0
            for (y in 200 until 760 step 3) for (x in 40 until 560 step 3) {
                val now = Color.green(photo.getPixel(x, y)).let { if (lift) curve[it] else it }
                sum += abs(now - curve[Color.green(clean.getPixel(x, y))])
                count++
            }
            return sum.toDouble() / count
        }
        val before = error(single, lift = true)
        val after = error(joined, lift = false)
        println("NIGHT error of one photo $before, joined $after, light ${LumaGrid.from(single, 480).mean()} to ${LumaGrid.from(joined, 480).mean()}")
        assertTrue("one $before, joined $after", after < before * 0.6)
        assertTrue("the photo is brighter", LumaGrid.from(joined, 480).mean() > LumaGrid.from(single, 480).mean() * 1.2f)
        // The ball of the other photos must not leave a ghost next to the ball of the first photo.
        val ghost = Color.green(joined.getPixel(200, 90)) - curve[Color.green(clean.getPixel(200, 90))]
        assertTrue("ghost $ghost", ghost < 14)
        File("build/screens").mkdirs()
        val both = Bitmap.createBitmap(1200, 800, Bitmap.Config.ARGB_8888)
        Canvas(both).apply { drawBitmap(single, 0f, 0f, null); drawBitmap(joined, 600f, 0f, null) }
        File("build/screens/night-join.png").outputStream().use { both.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun findsALampButNotAWhiteShirt() {
        val values = IntArray(96 * 128) { 60 }
        fun fill(xs: IntRange, ys: IntRange) { for (y in ys) for (x in xs) values[y * 96 + x] = 255 }
        fill(78..85, 10..19)
        fill(40..56, 80..110)
        val grid = LumaGrid(96, 128, values)
        val spot = grid.brightSpot(Region(0.3f, 0.2f, 0.7f, 1f))!!
        assertEquals(0.855f, spot.x, 0.02f)
        assertEquals(0.117f, spot.y, 0.02f)
        assertEquals(80f / (96 * 128), spot.size, 0.001f)
        assertNull(LumaGrid(96, 128, IntArray(96 * 128) { 200 }).brightSpot(null))
        for (name in listOf("a_formal", "b_formal", "a_portrait", "a_full", "a_casual", "a_candid", "b_full", "b_portrait")) {
            println("SPOT $name ${LumaGrid.from(BitmapFactory.decodeFile("src/main/res/drawable-nodpi/$name.jpg"), 128).brightSpot(Region(0.2f, 0.1f, 0.8f, 1f))}")
        }
    }
}
