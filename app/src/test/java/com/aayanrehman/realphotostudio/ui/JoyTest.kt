package com.aayanrehman.realphotostudio.ui

import android.app.Application
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.aayanrehman.realphotostudio.camera.CameraLimits
import com.aayanrehman.realphotostudio.director.Cue
import com.aayanrehman.realphotostudio.director.DirectorState
import com.aayanrehman.realphotostudio.director.GuideStep
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.shoot.GUIDES
import com.aayanrehman.realphotostudio.shoot.Occasion
import com.aayanrehman.realphotostudio.shoot.Pack
import com.aayanrehman.realphotostudio.shoot.PhotoItem
import com.aayanrehman.realphotostudio.shoot.guideOf
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The rewards: the new photo, the steps of a pose, and the progress. Also writes the frames of the movements. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h891dp-420dpi")
class JoyTest {
    @get:Rule val compose = createComposeRule()

    @get:Rule val folder = TemporaryFolder()

    private val en = Language.ENGLISH
    private fun art(name: String) = File("src/main/res/drawable-nodpi/$name.jpg")
    private fun kept(vararg ids: String) = ids.mapIndexed { index, id -> PhotoItem(art("s_cup").copyTo(File(folder.root, "${1_797_900_000_000 - index}-$id.jpg"))) }

    private fun frame(name: String) = compose.onRoot().captureRoboImage(
        "build/screens/joy/$name.png", RoborazziOptions(recordOptions = RoborazziOptions.RecordOptions(resizeScale = 0.45)),
    )

    private fun record(name: String, count: Int, before: (Int) -> Unit = {}) = repeat(count) { index ->
        before(index)
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(64)
        // All frames make a film for a person to look at. The usual test needs only some.
        if (index % 12 == 6 || System.getenv("JOY_FRAMES") != null) frame("$name-%02d".format(index))
    }

    private fun waitFor(description: String) {
        repeat(300) {
            if (compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty()) return
            Thread.sleep(20)
            compose.mainClock.advanceTimeByFrame()
        }
        error("No $description")
    }

    @Test fun theNewPhotoArrives() {
        val pack = Pack.DATING
        val shot = pack.shots.last()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CameraTheme { ReviewScreen(listOf(art("s_walk"), art("s_brick"), art("s_shades")), 0, shot, pack, en, {}, {}, done = pack.shots.dropLast(1).mapTo(HashSet()) { it.id }, real = 25) }
        }
        waitFor(shot.title.of(en))
        record("reveal", 32)
        compose.onNodeWithText("That is the full set!").assertIsDisplayed()
        compose.onNodeWithContentDescription("4 of 4 photos").assertExists()
        compose.onNodeWithText("Real photo #25").assertIsDisplayed()
    }

    @Test fun oneMorePhotoIsNotTheFullSet() {
        compose.setContent { CameraTheme { ReviewScreen(listOf(art("s_shades")), 0, Pack.DATING.shots.first(), Pack.DATING, en, {}, {}) } }
        compose.waitUntil(10_000) { compose.onAllNodesWithContentDescription(Pack.DATING.shots.first().title.of(en)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("That is the full set!").assertDoesNotExist()
        compose.onNodeWithContentDescription("1 of 4 photos").assertExists()
        compose.waitForIdle()
        frame("review-one")
    }

    @Test fun theStepsPop() {
        val guide = guideOf("pose-walk")!!
        var state by mutableStateOf(DirectorState(Cue.HOLD, 0f, speak = false, capture = false, step = GuideStep.PLACE, instruct = true))
        val picture = BitmapFactory.decodeFile(art("s_walk").path).asImageBitmap()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CameraTheme {
                CameraContent(
                    CameraMode.GUIDED, guide.shot, listOf(guide.shot), state, CameraSettings(shape = PhotoShape.TALL),
                    CameraLimits(0.5f..10f, -12..12, true, 50..6400, 100_000L..1_000_000_000L, 10f), en, guide = guide,
                ) { Image(picture, null, it, contentScale = ContentScale.Crop) }
            }
        }
        compose.mainClock.advanceTimeBy(500)
        val steps = GuideStep.entries
        record("steps", 40) { index ->
            state = if (index < 24) state.copy(step = steps[(index / 6).coerceAtMost(3)]) else state.copy(step = GuideStep.FACE, instruct = false, holdProgress = (index - 23) / 16f)
        }
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("Perfect. Hold still").assertExists()
    }

    @Test fun homeShowsTheProgress() {
        val have = GUIDES.filter { Occasion.STREET in it.occasions }.take(4).map { it.id }
        val next = GUIDES.first { it.id !in have }
        var opened: String? = null
        compose.setContent {
            GalleryTheme { TabFrame(Tab.HOME, en, {}, {}) { HomeScreen(kept(*have.toTypedArray()), 17, en, true, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, onPose = { opened = it.id }) } }
        }
        compose.waitForIdle()
        frame("home")
        compose.onNodeWithText("4 of ${GUIDES.size} poses").assertIsDisplayed().performClick()
        assertEquals(next.id, opened)
    }

    @Test fun thePosesShowACheck() {
        val have = GUIDES.filter { Occasion.STREET in it.occasions }.take(4).mapTo(HashSet()) { it.id }
        compose.setContent { GalleryTheme { PosesScreen(Occasion.STREET, 12, en, {}, {}, {}, {}, done = have) } }
        assertEquals(true, compose.onAllNodesWithContentDescription("You have this pose").fetchSemanticsNodes().isNotEmpty())
        frame("poses")
    }
}
