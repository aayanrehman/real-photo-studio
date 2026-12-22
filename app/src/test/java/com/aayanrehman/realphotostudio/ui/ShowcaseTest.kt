package com.aayanrehman.realphotostudio.ui

import android.app.Application
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onRoot
import com.aayanrehman.realphotostudio.director.Cue
import com.aayanrehman.realphotostudio.director.DirectorState
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.shoot.SHOTS
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the real screens on a computer, without a phone. The camera picture is a still image.
 * Run `gradlew recordRoborazziDebug` to write the images to app/build/screens.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h891dp-420dpi")
class ShowcaseTest {
    @get:Rule val compose = createComposeRule()

    private val scene = File("../design/art/camera_scene.jpg")

    private fun save(name: String, content: @Composable () -> Unit) {
        compose.setContent(content)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/$name.png")
    }

    private fun home(name: String, done: Int, language: Language = Language.ENGLISH) {
        compose.setContent {
            GalleryTheme {
                HomeContent(SHOTS.take(done).associate { it.id to scene }, language, Export.IDLE, true, {}, {}, {})
            }
        }
        if (done > 0) waitForPhoto(SHOTS[0].title(language))
        compose.onRoot().captureRoboImage("build/screens/$name.png")
    }

    private fun camera(name: String, cue: Cue, hold: Float = 0f, language: Language = Language.ENGLISH) = save(name) {
        CameraTheme {
            CameraContent(
                SHOTS[0], DirectorState(cue, hold, speak = false, capture = false), null, language,
                voiceOn = true, canSwitch = true, onClose = {}, onVoice = {}, onSwitch = {}, onShutter = {},
            ) { modifier ->
                Image(BitmapFactory.decodeFile(scene.path).asImageBitmap(), null, modifier, contentScale = ContentScale.Crop)
            }
        }
    }

    /** Photos load on a different thread, which the test does not wait for by default. */
    private fun waitForPhoto(description: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun homeStart() = home("1-home", done = 0)
    @Test fun homeHindi() = home("1-home-hindi", done = 0, language = Language.HINDI)
    @Test fun cameraFind() = camera("2-camera-find", Cue.FIND_FACE)
    @Test fun cameraPose() = camera("3-camera-pose", Cue.CHIN_DOWN)
    @Test fun cameraPoseHindi() = camera("3-camera-pose-hindi", Cue.CHIN_DOWN, language = Language.HINDI)
    @Test fun cameraReady() = camera("4-camera-ready", Cue.HOLD, hold = 0.65f)
    // These images are for checks only. The preview page does not use them.
    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun cameraSmallPhone() = camera("small-camera", Cue.FACE_THE_LIGHT)

    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun homeSmallPhone() = home("small-home", done = 2)

    @Test fun homeDone() = home("6-home-done", done = SHOTS.size)

    @Test fun review() {
        compose.setContent { CameraTheme { ReviewScreen(scene, SHOTS[0], Language.ENGLISH, {}, {}) } }
        waitForPhoto(SHOTS[0].title(Language.ENGLISH))
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/5-review.png")
    }
}
