package com.aayanrehman.realphotostudio.camera

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.RuntimeShader
import androidx.exifinterface.media.ExifInterface
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.ui.LIGHT_SHADER
import java.io.File
import kotlin.math.abs
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
class LightTest {
    private val eye by lazy { TrainedEye.load(RuntimeEnvironment.getApplication()) }
    private val face = listOf(FaceSpot(0.5f, 0.4f, 0.24f, 0.23f))

    /** A made picture: a street with a face. [a] is the light, [b] the blue part, and [c] is fog. The web page docs/iphone gave the expected values below for the same pictures. */
    private fun scene(a: Double, b: Double = 1.0, c: Double = 0.0, side: Boolean = false): Pixels {
        val colors = IntArray(360 * 480)
        for (y in 0 until 480) for (x in 0 until 360) {
            val dx = (x - 180) / 50.0
            val dy = (y - 190) / 62.0
            val skin = dx * dx + dy * dy < 1
            val noise = (x * 7 + y * 13) % 64
            val dark = if (side && skin && x < 180) 3.0 else 1.0
            fun part(value: Double, k: Double) = (value / dark * a * k + c).toInt().coerceIn(0, 255)
            colors[y * 360 + x] = part(if (skin) 200.0 else 40 + x / 2.0 + noise, 1.0) shl 16 or (part(if (skin) 150.0 else 50 + y / 4.0 + noise, 1.0) shl 8) or part(if (skin) 120.0 else 90.0 + noise, b)
        }
        return Pixels(360, 480, colors)
    }

    private fun check(kind: LightKind, look: Grade, picture: Pixels, faces: List<FaceSpot> = face) {
        val plan = eye.plan(readLight(picture, faces))
        assertEquals(kind, plan.kind)
        for (part in Part.entries) assertEquals("$kind $part", look[part], plan.look[part], 0.051)
    }

    @Test fun givesTheSameSettingsAsTheWebApp() {
        check(LightKind.FLAT, Grade(0.0, 0.0, 0.0, 0.0, 0.0, 0.3, 0.0), scene(1.0))
        check(LightKind.DARK, Grade(1.3, 0.55, 0.25, 0.0, 0.1, 0.8, 0.0), scene(0.35))
        check(LightKind.FLAT, Grade(0.0, 0.0, 0.0, 0.0, 0.0, 0.8, 0.35), scene(0.5, c = 60.0))
        check(LightKind.FLAT, Grade(0.0, 0.0, 0.0, 0.0, 0.0, 0.75, 0.25), scene(0.8, 1.5))
        check(LightKind.DARK, Grade(1.3, 0.8, 0.35, 0.0, 0.0, 0.7, 0.0), scene(0.3, 0.6))
        check(LightKind.SIDE, Grade.PLAIN, scene(1.0, side = true))
        check(LightKind.DARK, Grade(1.3, 0.2, 0.35, 0.0, 0.0, 0.75, 0.0), scene(0.3), emptyList())
    }

    @Test fun theModelGivesTheAnswersOfTheTraining() {
        val checks = JSONArray(javaClass.getResource("/light/checks.json")!!.readText())
        for (i in 0 until checks.length()) {
            val one = checks.getJSONObject(i)
            fun list(name: String) = one.getJSONArray(name).let { all -> FloatArray(all.length()) { all.getDouble(it).toFloat() } }
            val look = eye.suggest(SmallPicture(list("image").also { for (k in it.indices) it[k] /= 255f }, list("close")))
            list("settings").forEachIndexed { k, value -> assertEquals("$i ${Part.entries[k]}", value.toDouble(), look[Part.entries[k]], 0.002) }
        }
        assertEquals("one model for both apps", File("../docs/iphone/js/${TrainedEye.FILE}").readText(), RuntimeEnvironment.getApplication().assets.open(TrainedEye.FILE).use { it.readBytes().decodeToString() })
    }

    private fun checkIdeas(title: String, picture: Pixels, faces: List<FaceSpot>, vararg expected: Pair<String, Grade>) {
        val reading = readLight(picture, faces)
        val ideas = ideasFor(reading, eye.plan(reading).look)
        assertEquals(title, ideas.title.of(Language.ENGLISH))
        assertEquals(expected.map { it.first }, ideas.list.map { it.key })
        expected.forEachIndexed { i, (key, look) -> for (part in Part.entries) assertEquals("$title $key $part", look[part], ideas.list[i].look[part], 0.051) }
    }

    /** The numbers are from docs/iphone/js/ideas.js, for the same pictures. */
    @Test fun givesTheSameIdeasAsTheWebApp() {
        checkIdeas("A colorful place", scene(1.0), face, "vivid" to Grade(-0.1, 0.0, 0.0, 0.0, 0.0, 0.8, 0.0), "bright" to Grade(0.2, 0.0, 0.5, 0.0, 0.0, 0.05, 0.0), "moody" to Grade(-0.45, 0.0, 0.0, 0.0, 0.0, 0.8, -0.3))
        checkIdeas("Warm light", scene(0.35), face, "golden" to Grade(1.3, 0.7, 0.25, 0.0, 0.15, 1.0, 0.05), "bright" to Grade(1.3, 0.7, 0.75, 0.0, 0.1, 0.7, 0.0), "moody" to Grade(0.95, 0.55, 0.25, 0.0, 0.1, 1.0, -0.25))
        checkIdeas("A bright place", scene(0.5, c = 60.0), face, "bright" to Grade(0.3, 0.0, 0.5, 0.0, 0.0, 0.55, 0.35), "clean" to Grade(0.2, 0.0, 0.0, 0.0, -0.2, 1.0, 0.25), "golden" to Grade(0.1, 0.0, 0.0, 0.0, 0.25, 1.0, 0.4))
        checkIdeas("A colorful place", scene(0.8, 1.5), face, "vivid" to Grade(-0.05, 0.0, 0.0, 0.0, 0.0, 1.0, 0.35), "bright" to Grade(0.25, 0.0, 0.5, 0.0, 0.0, 0.65, 0.25), "moody" to Grade(-0.35, 0.0, 0.0, 0.0, 0.0, 1.0, -0.05))
        checkIdeas("Warm light", scene(0.3, 0.6), face, "golden" to Grade(1.3, 1.0, 0.35, 0.0, 0.0, 0.95, 0.1), "bright" to Grade(1.3, 0.85, 0.85, 0.0, 0.0, 0.55, 0.0), "moody" to Grade(1.25, 0.8, 0.35, 0.0, 0.0, 1.0, -0.3))
        checkIdeas("Strong light and shadow", scene(1.0, side = true), face, "moody" to Grade(0.0, 0.0, 0.0, 0.0, 0.0, 0.5, -0.3), "bright" to Grade(0.05, 0.0, 0.5, 0.0, 0.0, -0.25, 0.0), "vivid" to Grade(0.2, 0.0, 0.0, 0.0, 0.0, 0.5, 0.35))
        checkIdeas("Warm light", scene(0.3), emptyList(), "golden" to Grade(1.3, 0.2, 0.35, 0.0, 0.05, 1.0, 0.05), "bright" to Grade(1.3, 0.2, 0.85, 0.0, 0.0, 0.55, 0.0), "moody" to Grade(1.05, 0.2, 0.35, 0.0, 0.0, 1.0, -0.3))
    }

    private val strong = Grade(1.1, 0.7, 0.4, -0.5, 0.3, 0.6, 0.35)

    private fun Pixels.bitmap(): Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { it.setPixels(IntArray(colors.size) { i -> colors[i] or (255 shl 24) }, 0, width, 0, 0, width, height) }

    /** The largest difference from the exact calculation, 0 to 255. */
    private fun difference(before: Pixels, look: Grade, faces: List<FaceSpot>, after: (Int, Int) -> Int): Double {
        val tone = Tone(look)
        var worst = 0.0
        for (y in 3 until before.height step 17) for (x in 3 until before.width step 11) {
            val c = before.colors[y * before.width + x]
            val close = faces.maxOfOrNull { nearX((x + 0.5) / before.width, it, before.width.toDouble() / before.height) * nearY((y + 0.5) / before.height, it) } ?: 0.0
            tone.at((c shr 16 and 255) / 255.0, (c shr 8 and 255) / 255.0, (c and 255) / 255.0, close)
            val now = after(x, y)
            worst = maxOf(worst, abs(tone.r * 255 - (now shr 16 and 255)), abs(tone.g * 255 - (now shr 8 and 255)), abs(tone.b * 255 - (now and 255)))
        }
        return worst
    }

    @Test fun theFastWorkOnThePhotoIsExact() {
        for (look in listOf(strong, Grade(-0.8, 0.0, 0.0, 0.0, -0.6, -0.4, -0.7), Grade(1.3, 0.8, 0.6, 0.0, 0.0, 1.0, 1.0))) {
            val before = scene(0.7)
            val photo = before.bitmap()
            photo.develop(look, face)
            assertTrue("$look", difference(before, look, face) { x, y -> photo.getPixel(x, y) } < 1.2)
        }
    }

    @Test fun theFaceGetsItsLightInATurnedFile() {
        val upright = scene(0.4).bitmap().also { it.develop(strong, face) }
        for (turn in listOf(90, 180, 270)) {
            val file = Bitmap.createBitmap(scene(0.4).bitmap(), 0, 0, 360, 480, Matrix().apply { postRotate(-turn.toFloat()) }, true).copy(Bitmap.Config.ARGB_8888, true)
            file.develop(strong, face, turn)
            val back = Bitmap.createBitmap(file, 0, 0, file.width, file.height, Matrix().apply { postRotate(turn.toFloat()) }, true)
            for (y in 5 until 480 step 31) for (x in 5 until 360 step 23) assertTrue("$turn at $x $y", abs((upright.getPixel(x, y) shr 8 and 255) - (back.getPixel(x, y) shr 8 and 255)) <= 2)
        }
    }

    @Test fun thePhotoFileKeepsItsFacts() {
        val file = File.createTempFile("light", ".jpg")
        file.outputStream().use { scene(0.4).bitmap().compress(Bitmap.CompressFormat.JPEG, 100, it) }
        ExifInterface(file).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
            setAttribute(ExifInterface.TAG_MODEL, "Test phone")
            saveAttributes()
        }
        val before = file.readBytes()
        assertFalse("no change, no new file", file.develop(Grade.PLAIN, face, 95))
        assertTrue(before.contentEquals(file.readBytes()))
        assertTrue(file.develop(Grade(1.3, 0.0, 0.0, 0.0, 0.0, 0.8, 0.0), face, 95))
        val facts = ExifInterface(file)
        assertEquals("Test phone", facts.getAttribute(ExifInterface.TAG_MODEL))
        assertEquals(90, facts.rotationDegrees)
        assertEquals("Light set by the app: Exposure +1.3, Contrast +80", facts.getAttribute(ExifInterface.TAG_USER_COMMENT))
        assertTrue((BitmapFactory.decodeFile(file.path).getPixel(180, 190) shr 8 and 255) > 80)
        assertFalse(File(file.path + ".light").exists())
        file.delete()
    }

    @Test fun theShaderIsCorrect() { assertNotNull(RuntimeShader(LIGHT_SHADER)) }

    @Test fun followsTheLightOfThePlace() {
        val planner = LightPlanner(eye)
        val good = readLight(scene(1.0, side = true), face)
        val dark = readLight(scene(0.35), face)
        assertNull("wait for a calm picture", planner.update(good, 0))
        val first = planner.update(good, 800)!!
        assertTrue("good light needs no change", first.look.plain)
        assertNull(planner.update(good, 1_100))
        // The lamp goes off.
        assertNull(planner.update(dark, 1_400))
        val second = planner.update(dark, 1_800)!!
        assertEquals(1.3, second.look[Part.EV], 0.01)
        assertNull("it does not go up and down", planner.update(dark, 2_100))
        assertNull(planner.update(good, 6_000))
        assertTrue("the lamp is on again", planner.update(good, 6_400)!!.look.plain)
    }

    @Test fun findsThePartThatThePhotoKeeps() {
        assertEquals(Region(0.125f, 0f, 0.875f, 1f), centered(3f / 4f, 9f / 16f))
        assertEquals(Region(0f, 0.125f, 1f, 0.875f), centered(3f / 4f, 1f))
        assertEquals(0xFF8080, rgb(255, 128, 128) and 0xFF0000 or 0x8080)
        val red = rgb(76, 85, 255)
        assertTrue(red shr 16 > 240 && red and 255 < 12)
    }
}
