package com.aayanrehman.realphotostudio.camera

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import com.aayanrehman.realphotostudio.shoot.Mask
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws own poses next to the built-in outlines. Set OUTLINE_RAW to the `raw` folder of `design/outlines`. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class OutlineSheetTest {
    @Test fun sheet() {
        val raw = System.getenv("OUTLINE_RAW")
        assumeTrue(raw != null)
        val names = listOf("s_brick", "s_lapels", "s_crossed", "s_chair", "s_friends", "s_hug")
        val sheet = Bitmap.createBitmap(names.size * 300, 1600, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet).apply { drawColor(Color.rgb(80, 80, 86)) }
        fun read(file: File, skip: Int): Triple<Int, Int, FloatArray> {
            val bytes = file.inputStream().use { it.readNBytes(12 + 4 * 1_500_000) }
            val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val wide = data.getInt(0)
            val high = data.getInt(4)
            return Triple(wide, high, FloatArray(wide * high) { data.getFloat(skip + 4 * it) })
        }
        names.forEachIndexed { index, name ->
            val photo = BitmapFactory.decodeFile("src/main/res/drawable-nodpi/$name.jpg")
            val frame = PoseFrame(0f, 0f, photo.width.toFloat(), photo.height.toFloat())
            fun fit(from: Triple<Int, Int, FloatArray>) = Mask(from.first, from.second, from.third).inside(frame, photo.width, photo.height, OUTLINE_WIDTH, OUTLINE_HEIGHT)
            val mask = fit(read(File(raw, "$name.seg"), 12)).let { back -> FloatArray(back.size) { 1f - back[it] } }
            val depth = fit(read(File(raw, "$name.depth"), 8))
            val light = photo.inside(frame).brightness(OUTLINE_WIDTH, OUTLINE_HEIGHT)
            fun put(picture: Bitmap, row: Int) = canvas.drawBitmap(Bitmap.createScaledBitmap(picture, 296, 396, true), index * 300f, row * 400f, null)
            fun mine(depth: FloatArray?) = Bitmap.createBitmap(drawOutline(mask, light, OUTLINE_WIDTH, OUTLINE_HEIGHT, depth = depth), OUTLINE_WIDTH, OUTLINE_HEIGHT, Bitmap.Config.ARGB_8888)
            put(photo, 0)
            put(BitmapFactory.decodeFile("src/main/res/drawable-nodpi/${name.replaceFirst("s_", "o_")}.webp"), 1)
            put(mine(depth), 2)
            put(mine(null), 3)
        }
        File("build/screens").mkdirs()
        File("build/screens/outline-sheet.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 90, it) }
    }
}
