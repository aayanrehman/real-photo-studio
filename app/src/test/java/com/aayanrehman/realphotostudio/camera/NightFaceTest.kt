package com.aayanrehman.realphotostudio.camera

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Path
import java.io.File
import java.util.Random
import kotlin.math.abs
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
class NightFaceTest {
    @get:Rule val folder = TemporaryFolder()

    /** People move a little while the app takes the photos. The face must keep its shape, with no second nose. */
    @Test fun aHeadThatMovesDoesNotSmear() {
        val photo = Bitmap.createScaledBitmap(BitmapFactory.decodeFile("src/test/resources/photos/a_portrait.jpg"), 600, 800, true)
        val moves = listOf(0 to 0, 5 to 2, 9 to 3, 13 to 6, 17 to 8, 22 to 9)
        fun make(index: Int, noise: Double): Bitmap {
            val out = photo.copy(Bitmap.Config.ARGB_8888, true)
            val (dx, dy) = moves[index]
            Canvas(out).apply {
                clipPath(Path().apply { addOval(130f + dx, 60f + dy, 470f + dx, 560f + dy, Path.Direction.CW) })
                drawBitmap(photo, dx.toFloat(), dy.toFloat(), null)
            }
            val pixels = IntArray(600 * 800)
            out.getPixels(pixels, 0, 600, 0, 0, 600, 800)
            val random = Random(index.toLong())
            for (i in pixels.indices) {
                fun dark(shift: Int) = ((pixels[i] shr shift and 0xFF) * 0.3 + random.nextGaussian() * noise).toInt().coerceIn(0, 255)
                pixels[i] = Color.rgb(dark(16), dark(8), dark(0))
            }
            out.setPixels(pixels, 0, 600, 0, 0, 600, 800)
            return out
        }
        val files = moves.indices.map { index ->
            File(folder.root, "head-$index.jpg").also { file -> file.outputStream().use { make(index, 5.0).compress(Bitmap.CompressFormat.JPEG, 97, it) } }
        }
        val clean = make(0, 0.0)
        val curve = liftCurve(LumaGrid.from(clean, 480).mean())
        val joined = joinNight(files, 0)
        val single = BitmapFactory.decodeFile(files[0].path)

        /** The error after a small blur. The blur removes the grain, so only a wrong shape is left. */
        fun shapeError(picture: Bitmap, lift: Boolean): Double {
            fun soft(from: Bitmap, x: Int, y: Int, up: Boolean): Double {
                var sum = 0
                for (dy in -2..2) for (dx in -2..2) sum += Color.green(from.getPixel(x + dx, y + dy)).let { if (up) curve[it] else it }
                return sum / 25.0
            }
            var sum = 0.0
            var count = 0
            for (y in 160 until 480 step 3) for (x in 190 until 410 step 3) {
                sum += abs(soft(picture, x, y, lift) - soft(clean, x, y, true))
                count++
            }
            return sum / count
        }

        val before = shapeError(single, lift = true)
        val after = shapeError(joined, lift = false)
        println("HEAD shape error of one photo $before, joined $after")
        File("build/screens").mkdirs()
        val both = Bitmap.createBitmap(1200, 800, Bitmap.Config.ARGB_8888)
        Canvas(both).apply { drawBitmap(single, 0f, 0f, null); drawBitmap(joined, 600f, 0f, null) }
        File("build/screens/night-head.png").outputStream().use { both.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue("one $before, joined $after", after < before * 1.3)
    }
}
