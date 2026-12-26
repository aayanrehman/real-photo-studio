package com.aayanrehman.realphotostudio.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.aayanrehman.realphotostudio.camera.CameraLimits
import com.aayanrehman.realphotostudio.camera.OUTLINE_HEIGHT
import com.aayanrehman.realphotostudio.camera.OUTLINE_WIDTH
import com.aayanrehman.realphotostudio.camera.brightness
import com.aayanrehman.realphotostudio.camera.drawOutline
import com.aayanrehman.realphotostudio.camera.inside
import com.aayanrehman.realphotostudio.camera.poseFrame
import com.aayanrehman.realphotostudio.camera.rows
import com.aayanrehman.realphotostudio.director.BodyReading
import com.aayanrehman.realphotostudio.director.Cue
import com.aayanrehman.realphotostudio.director.DirectorState
import com.aayanrehman.realphotostudio.director.FaceReading
import com.aayanrehman.realphotostudio.director.FrameReading
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.director.LightReading
import com.aayanrehman.realphotostudio.director.Spot
import com.aayanrehman.realphotostudio.director.Subject
import com.aayanrehman.realphotostudio.director.nextCue
import com.aayanrehman.realphotostudio.shoot.GUIDES
import com.aayanrehman.realphotostudio.shoot.Mask
import com.aayanrehman.realphotostudio.shoot.MyPose
import com.aayanrehman.realphotostudio.shoot.PoseBook
import com.aayanrehman.realphotostudio.shoot.Shots
import com.aayanrehman.realphotostudio.shoot.opensFront
import com.aayanrehman.realphotostudio.shoot.poseSpec
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The user adds a pose from a picture, and uses it again later. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h891dp-420dpi")
class MyPosesTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val folder = TemporaryFolder()

    private val en = Language.ENGLISH
    private val light = LightReading(118f, 110f)
    private val face = FaceReading(0.5f, 0.2f, 0.1f, 18f, 4f, 0f, 0.9f, 1f, 0.11f)
    private val body = BodyReading(
        leftShoulder = Spot(0.45f, 0.3f), rightShoulder = Spot(0.3f, 0.3f), leftElbow = Spot(0.55f, 0.36f), rightElbow = Spot(0.27f, 0.42f),
        leftWrist = Spot(0.47f, 0.42f), rightWrist = Spot(0.27f, 0.54f), leftAnkle = Spot(0.4f, 0.95f), rightAnkle = Spot(0.35f, 0.95f),
    )

    private fun mask(name: String): Mask {
        val picture = BitmapFactory.decodeFile("src/main/res/drawable-nodpi/o_$name.webp")
        val pixels = IntArray(picture.width * picture.height).also { picture.getPixels(it, 0, picture.width, 0, 0, picture.width, picture.height) }
        return Mask(picture.width, picture.height, FloatArray(pixels.size) { if (Color.alpha(pixels[it]) > 6) 1f else 0f })
    }

    /** A depth picture of the real model. Red has the high part of each number, green has the low part. */
    private fun depth(name: String): Mask? = BitmapFactory.decodeFile("src/test/resources/depth/$name.png")?.let { picture ->
        val pixels = IntArray(picture.width * picture.height).also { picture.getPixels(it, 0, picture.width, 0, 0, picture.width, picture.height) }
        Mask(picture.width, picture.height, FloatArray(pixels.size) { (Color.red(pixels[it]) * 256 + Color.green(pixels[it])) / 65_535f })
    }

    private fun outline(name: String, middle: Float): Pair<Bitmap, Bitmap> {
        val photo = BitmapFactory.decodeFile("src/main/res/drawable-nodpi/s_$name.jpg")
        val mask = mask(name)
        val rows = mask.rows()!!
        val frame = poseFrame(photo.width, photo.height, middle * photo.width, rows.start * photo.height, rows.endInclusive * photo.height)
        val framed = photo.inside(frame)
        val pixels = drawOutline(mask.inside(frame, photo.width, photo.height, OUTLINE_WIDTH, OUTLINE_HEIGHT), framed.brightness(OUTLINE_WIDTH, OUTLINE_HEIGHT), OUTLINE_WIDTH, OUTLINE_HEIGHT, depth = depth(name)?.inside(frame, photo.width, photo.height, OUTLINE_WIDTH, OUTLINE_HEIGHT))
        return framed to Bitmap.createBitmap(pixels, OUTLINE_WIDTH, OUTLINE_HEIGHT, Bitmap.Config.ARGB_8888)
    }

    private fun book() = PoseBook(File(folder.root, "poses"))
    private fun PoseBook.put(name: String, art: String, faces: List<FaceReading> = listOf(face), body: BodyReading? = this@MyPosesTest.body, solid: Boolean = true) =
        outline(art, 0.5f).let { (picture, shape) -> find(add(name, faces, body, picture, shape, solid))!! }

    private fun show(name: String, dialog: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent { GalleryTheme(content) }
        shoot(name, dialog)
    }

    private fun shoot(name: String, dialog: Boolean = false) {
        // The pictures load on a different thread.
        repeat(20) { Thread.sleep(50); compose.waitForIdle() }
        (if (dialog) compose.onNode(isDialog()) else compose.onRoot()).captureRoboImage("build/screens/$name.png")
    }

    @Test fun theFrameKeepsThePerson() {
        // A tall screenshot with a small person: the app cuts the top and the bottom.
        poseFrame(900, 1_600, 450f, 500f, 1_300f).let {
            assertEquals(1_200f, it.height, 0.5f)
            assertTrue(it.top <= 500f && it.top + it.height >= 1_300f)
        }
        // The person fills the tall picture. The frame is wider than the picture.
        poseFrame(900, 1_600, 450f, 20f, 1_580f).let {
            assertEquals(0f, it.top, 0f)
            assertEquals(1_200f, it.width, 0.5f)
        }
        // A wide picture with the person at the side: the person comes to the middle.
        poseFrame(1_600, 900, 1_300f, 100f, 900f).let { assertEquals(1_300f, it.left + it.width / 2, 0.5f) }
        listOf(poseFrame(900, 1_600, 200f, 500f, 1_300f), poseFrame(1_600, 900, 1_300f, 0f, 900f), poseFrame(900, 1_200, 450f, 0f, 1_200f)).forEach { assertEquals(0.75f, it.width / it.height, 0.001f) }
    }

    @Test fun theSamePoseIsCorrect() {
        assertEquals(Cue.HOLD, nextCue(FrameReading(listOf(face), light, body), poseSpec("mine-1", listOf(face), body)))
        val low = face.copy(pitch = -24f, smile = 0.1f)
        assertEquals("A person who looks down", Cue.HOLD, nextCue(FrameReading(listOf(low), light, body), poseSpec("mine-1", listOf(low), body)))
        val pair = listOf(face.copy(centerX = 0.35f, height = 0.16f, width = 0.18f), face.copy(centerX = 0.68f, centerY = 0.24f, height = 0.15f, width = 0.17f))
        assertEquals(Cue.HOLD, nextCue(FrameReading(pair, light), poseSpec("mine-1", pair, null)))
        val three = listOf(0.2f, 0.5f, 0.8f).map { face.copy(centerX = it, height = 0.12f, width = 0.13f) }
        val spec = poseSpec("mine-1", three, null)
        assertEquals(Subject.GROUP, spec.subject)
        assertEquals(Cue.HOLD, nextCue(FrameReading(three, light), spec))
        assertEquals("Arms down is a different pose", true, nextCue(FrameReading(listOf(face), light, body.copy(leftElbow = Spot(0.46f, 0.43f), leftWrist = Spot(0.46f, 0.55f))), poseSpec("mine-1", listOf(face), body)) in listOf(Cue.LEFT_ARM, Cue.RIGHT_ARM))
    }

    @Test fun theBookKeepsThePoses() {
        val first = book().put("Lean on the wall", "brick")
        val again = book()
        assertEquals("The same after a restart", listOf(first), again.poses)
        again.rename(first, "On the wall")
        val pair = listOf(face.copy(centerX = 0.35f), face.copy(centerX = 0.65f))
        val second = again.put("Us", "walk", pair, null)
        assertEquals(listOf("Us", "On the wall"), book().poses.map { it.name })
        assertEquals(2, book().find(second.id)!!.people)
        // One bad file does not hide the others.
        File(folder.root, "poses/${second.id}.json").writeText("{")
        assertEquals(listOf("On the wall"), book().poses.map { it.name })
        book().run { delete(poses.first()) }
        assertTrue(book().poses.isEmpty())
        assertNull(File(folder.root, "poses").listFiles()!!.find { it.name.startsWith(first.id) })
    }

    @Test fun theOtherFaceDoesNotShow() {
        val wide = 90
        val high = 120
        val mask = FloatArray(wide * high) { 1f }
        val light = FloatArray(wide * high) { 0.5f }
        // A nose and eyes in the depth picture.
        val depth = FloatArray(wide * high) { 10f + it / wide * 0.02f + if (it / wide in 48..62 && it % wide in 38..52) 2f else 0f }
        val face = listOf(FaceReading(0.5f, 0.46f, 0.4f, 0f, 0f, 0f, null, null, 0.45f))
        fun strength(faces: List<FaceReading>) = drawOutline(mask, light, wide, high, faces, depth).let { pixels -> (40..70).sumOf { y -> (30..60).sumOf { x -> Color.alpha(pixels[y * wide + x]) } } }
        assertTrue(strength(face) < strength(emptyList()) * 0.75)
    }

    /** The mask of the model is soft and moved. The edge must go to the real edge. */
    @Test fun theEdgeIsExact() {
        val wide = 120
        val high = 160
        val real = FloatArray(wide * high) { if (it % wide in 40..79 && it / wide in 30..159) 1f else 0f }
        val rough = FloatArray(wide * high) { i -> ((i % wide - 34) / 14f).coerceIn(0f, 1f) * ((90 - i % wide) / 14f).coerceIn(0f, 1f) * (if (i / wide >= 30) 1f else 0f) }
        val depth = FloatArray(real.size) { 1f + real[it] * 4f }
        val pixels = drawOutline(rough, FloatArray(real.size) { 0.5f }, wide, high, depth = depth)
        val row = 100
        val edge = (0 until 60).maxBy { Color.alpha(pixels[row * wide + it]) * Color.red(pixels[row * wide + it]) }
        assertTrue("The edge is at $edge, not at 40", edge in 38..42)
    }

    @Test fun anOldPoseGetsItsShape() {
        val pose = book().put("Wall", "brick", solid = false)
        assertEquals(false, book().poses.first().solid)
        val before = pose.outline.length()
        book().run { redraw(pose.id, Bitmap.createBitmap(54, 72, Bitmap.Config.ARGB_8888)) }
        assertTrue(book().poses.first().run { solid && name == "Wall" && spec == pose.spec && outline.length() != before })
        book().run { redraw("mine-0", Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)) }
        assertEquals(1, book().poses.size)
    }

    @Test fun onlySelfiesOpenTheFrontCamera() {
        val front = GUIDES.filter { opensFront(it.id) }
        assertTrue(front.isNotEmpty() && front.all { it.framing.inHand })
        assertEquals("The mirror needs the back camera", false, opensFront("pose-mirror"))
        listOf(Shots.portrait.id, Shots.casual.id, Shots.couple.id, Shots.group.id, "mine-1").forEach { assertEquals(it, false, opensFront(it)) }
    }

    @Test fun newPose() {
        var saved: Pair<String, Boolean>? = null
        val shape = outline("brick", 0.5f).second
        show("mine-new") { NewPoseScreen(shape, 1, "My pose 1", en, {}) { name, start -> saved = name to start } }
        compose.onNodeWithText("Save").performClick()
        assertEquals("My pose 1" to false, saved)
        compose.onNodeWithText("Name").performTextInput("Lean on the wall")
        compose.onNodeWithText("Save and try").performClick()
        assertEquals("Lean on the wall" to true, saved)
    }

    @Test fun home() {
        val poses = book().run { put("Coffee walk", "walk"); put("Lean on the wall", "brick"); poses }
        val opened = mutableListOf<String>()
        show("mine-home") {
            TabFrame(Tab.HOME, en, {}, {}) { HomeScreen(emptyList(), 17, en, true, {}, {}, {}, {}, {}, {}, {}, { opened += "add" }, {}, {}, {}, {}, poses = poses, onMyPose = { opened += it.name }) }
        }
        compose.onNodeWithText("Lean on the wall").assertExists().performClick()
        assertEquals(listOf("Lean on the wall"), opened)
    }

    @Test fun onePose() {
        val pose = book().put("Lean on the wall", "brick")
        var deleted = 0
        show("mine-pose") { MyPoseScreen(pose, en, {}, {}, {}) { deleted++ } }
        compose.onNodeWithContentDescription("Delete").performClick()
        assertEquals("It asks first", 0, deleted)
        compose.onNodeWithText("Delete").performClick()
        assertEquals(1, deleted)
    }

    @Test fun addDialog() {
        var library = 0
        show("mine-add", dialog = true) { AddPoseDialog(en, {}, { library++ }) {} }
        compose.onNodeWithText("From your library").performClick()
        assertEquals(1, library)
    }

    @Test fun guide() {
        val pose: MyPose = book().put("Lean on the wall", "brick")
        val picture = BitmapFactory.decodeFile("src/main/res/drawable-nodpi/s_brick.jpg").asImageBitmap()
        compose.setContent {
            CameraTheme {
                CameraContent(
                    CameraMode.GUIDED, pose.shot, listOf(pose.shot), DirectorState(Cue.HOLD, 0.6f, speak = false, capture = false), CameraSettings(),
                    CameraLimits(0.5f..10f, -12..12, true, 50..6400, 100_000L..1_000_000_000L, 10f), en, reading = FrameReading(listOf(face), light, body),
                    reference = pose.picture, outline = pose.outline,
                ) { Image(picture, null, it, contentScale = ContentScale.Crop) }
            }
        }
        shoot("mine-guide")
    }
}
