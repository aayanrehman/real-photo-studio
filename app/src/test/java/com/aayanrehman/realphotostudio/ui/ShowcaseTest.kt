package com.aayanrehman.realphotostudio.ui

import android.app.Application
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.aayanrehman.realphotostudio.camera.CameraLimits
import com.aayanrehman.realphotostudio.camera.Grade
import com.aayanrehman.realphotostudio.camera.LightIdea
import com.aayanrehman.realphotostudio.camera.LightIdeas
import com.aayanrehman.realphotostudio.camera.LightKind
import com.aayanrehman.realphotostudio.camera.MoonStep
import com.aayanrehman.realphotostudio.camera.ProSettings
import com.aayanrehman.realphotostudio.camera.moonSettings
import com.aayanrehman.realphotostudio.director.Around
import com.aayanrehman.realphotostudio.director.BodyReading
import com.aayanrehman.realphotostudio.director.BrightSpot
import com.aayanrehman.realphotostudio.director.MainThing
import com.aayanrehman.realphotostudio.director.Spot
import com.aayanrehman.realphotostudio.director.GuideStep
import com.aayanrehman.realphotostudio.director.Suggestion
import com.aayanrehman.realphotostudio.shoot.GUIDES
import com.aayanrehman.realphotostudio.shoot.Occasion
import com.aayanrehman.realphotostudio.shoot.guideOf
import com.aayanrehman.realphotostudio.director.Cue
import com.aayanrehman.realphotostudio.director.DirectorState
import com.aayanrehman.realphotostudio.director.FaceReading
import com.aayanrehman.realphotostudio.director.FrameReading
import com.aayanrehman.realphotostudio.director.LightReading
import com.aayanrehman.realphotostudio.director.RoomLook
import com.aayanrehman.realphotostudio.director.RoomFound
import com.aayanrehman.realphotostudio.director.RoomScan
import com.aayanrehman.realphotostudio.director.Thing
import com.aayanrehman.realphotostudio.director.Tilt
import com.aayanrehman.realphotostudio.R
import com.aayanrehman.realphotostudio.shoot.Backdrop
import com.aayanrehman.realphotostudio.shoot.Style
import com.aayanrehman.realphotostudio.shoot.VideoSize
import com.aayanrehman.realphotostudio.shoot.exampleMask
import com.aayanrehman.realphotostudio.director.lines
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.director.PlaceScore
import com.aayanrehman.realphotostudio.shoot.AppSettings
import com.aayanrehman.realphotostudio.shoot.Edits
import com.aayanrehman.realphotostudio.shoot.IDEAS
import com.aayanrehman.realphotostudio.shoot.Idea
import com.aayanrehman.realphotostudio.shoot.Look
import com.aayanrehman.realphotostudio.shoot.Pack
import com.aayanrehman.realphotostudio.shoot.PhotoItem
import com.aayanrehman.realphotostudio.shoot.ShareTarget
import com.aayanrehman.realphotostudio.shoot.Shot
import com.aayanrehman.realphotostudio.shoot.Shots
import com.aayanrehman.realphotostudio.shoot.SocialApp
import com.aayanrehman.realphotostudio.shoot.StrokeLayer
import com.aayanrehman.realphotostudio.shoot.TextLayer
import com.aayanrehman.realphotostudio.shoot.TipMode
import com.aayanrehman.realphotostudio.shoot.Txt
import com.aayanrehman.realphotostudio.shoot.copyShot
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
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

    @get:Rule val folder = TemporaryFolder()

    private val en = Language.ENGLISH
    private val limits = CameraLimits(0.5f..10f, -12..12, true, 50..6400, 100_000L..1_000_000_000L, 10f)
    /** The masks in the tests belong to the older photos. */
    private fun art(name: String) = File("src/main/res/drawable-nodpi/$name.jpg").takeIf { it.exists() } ?: File("src/test/resources/photos/$name.jpg")

    private val copied = copyShot(FaceReading(0.5f, 0.33f, 0.28f, 22f, 0f, 0f, 0.9f, 1f))

    private fun shoot(name: String) {
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/$name.png")
    }

    /** Photos load on a different thread, which the test does not wait for by default. */
    private fun waitForPhoto(description: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty()
    }

    private fun library() = listOf(
        "s_portrait" to "portrait", "s_cross" to "traditional", "s_formal" to "formal", "moon" to "moon",
        "s_cup" to "casual", "s_crossed" to "formal", "s_shades" to "candid", "s_head" to "headshot", "b_full" to "traditional",
    ).mapIndexed { index, (picture, shot) ->
        PhotoItem(art(picture).copyTo(File(folder.root, "${1_797_900_000_000 - index * 86_400_000L}-$shot.jpg")))
    }

    private fun home(name: String, language: Language, photos: List<PhotoItem> = emptyList(), suggestions: Boolean = true) {
        compose.setContent {
            GalleryTheme {
                TabFrame(Tab.HOME, language, {}, {}) { HomeScreen(photos, 17, language, suggestions, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}) }
            }
        }
        shoot(name)
    }

    private fun face(x: Float, y: Float, height: Float, yaw: Float = 0f, smile: Float = 0.9f) = FaceReading(x, y, height, yaw, 0f, 0f, smile, 0.9f, height)

    /** What the camera sees in the example photos. A person measured these positions by eye. */
    private fun seen(picture: String, mode: CameraMode, shot: Shot): FrameReading? {
        if (mode != CameraMode.GUIDED) return null
        val faces = when (picture) {
            "s_portrait" -> listOf(face(0.5f, 0.42f, 0.38f))
            "s_head" -> listOf(face(0.49f, 0.44f, 0.37f))
            "s_cup" -> listOf(face(0.515f, 0.3f, 0.25f))
            "s_shades" -> listOf(face(0.49f, 0.33f, 0.27f, yaw = 14f))
            "s_cross" -> listOf(face(0.457f, 0.155f, 0.09f))
            "b_full" -> listOf(face(0.5f, 0.26f, 0.085f))
            "s_crossed" -> listOf(face(0.505f, 0.21f, 0.2f))
            "c_couple" -> listOf(face(0.36f, 0.33f, 0.15f, smile = 0.2f), face(0.625f, 0.285f, 0.155f))
            "s_line" -> listOf(face(0.2f, 0.41f, 0.13f), face(0.41f, 0.365f, 0.13f), face(0.6f, 0.43f, 0.125f), face(0.755f, 0.38f, 0.14f))
            else -> emptyList()
        }
        val main = when (picture) {
            "c_food" -> MainThing(0.5f, 0.58f, 0.88f, 0.45f)
            "c_pet" -> MainThing(0.59f, 0.545f, 0.6f, 0.72f)
            else -> null
        }
        val tilt = when (picture) { "c_food" -> Tilt(40f, 0f); "c_pet" -> Tilt(36f, 0f); else -> null }
        return FrameReading(faces, LightReading(118f, 110f, 6f), around = Around(tilt = tilt, subject = shot.spec.subject), main = main)
    }

    private fun camera(
        name: String, mode: CameraMode, picture: String, shot: Shot = Shots.portrait, cue: Cue = Cue.FIND_FACE, hold: Float = 0f,
        language: Language = en, idea: Idea? = null,
        settings: CameraSettings = CameraSettings(), able: CameraLimits = limits,
        suggestions: Boolean = true, recording: RecordingState? = null, code: String? = null, busy: String? = null, tip: Tip? = null, tipDone: Boolean = false,
        friend: Boolean = false, place: PlaceScore? = null, moon: MoonStep = MoonStep.READY,
        cueText: String? = null, autoPhoto: Boolean = true, dark: Boolean = false, mark: Offset? = null, scan: ScanView? = null,
        app: AppSettings = AppSettings(), tilt: Tilt? = null, more: Boolean = false, onApp: (AppSettings) -> Unit = {}, onSnapshot: () -> Unit = {},
        onAutoPhoto: (Boolean) -> Unit = {}, onScan: (ScanAction) -> Unit = {}, onSettings: (CameraSettings) -> Unit = {}, onTip: (Boolean) -> Unit = {}, onSkip: () -> Unit = {},
        reading: FrameReading? = null, guide: String? = null, step: GuideStep? = null, instruct: Boolean = false, onStep: (GuideStep) -> Unit = {}, onNext: () -> Unit = {},
        occasion: Occasion? = null, canPose: Boolean = false, onPose: (Suggestion) -> Unit = {},
        tuned: List<Tuned> = emptyList(), openTuned: Boolean = false, onUndo: (TuneKind) -> Unit = {}, countdown: Int = 0,
        allGood: Boolean = false, lightIdeas: LightIdeas? = null, lightIdea: LightIdea? = null, onLightIdea: (LightIdea) -> Unit = {},
    ) {
        compose.setContent {
            CameraTheme {
                CameraContent(
                    mode, guideOf(guide)?.shot ?: shot, (listOf(shot) + Shots.all).distinctBy { it.id }.sortedBy { Shots.all.indexOf(it) }, DirectorState(cue, hold, speak = false, capture = false, step = step, instruct = instruct), settings, able, language,
                    reading = reading ?: seen(picture, mode, shot), guide = guideOf(guide), onStep = onStep, onNext = onNext, occasion = occasion, canPose = canPose, onPose = onPose, idea = idea, lastPhoto = art("s_cup"),
                    suggestions = suggestions, recording = recording, code = code, busy = busy, tip = tip, tipDone = tipDone,
                    friend = friend, place = place, bestPlace = 91, moon = moon, cueText = cueText, autoPhoto = autoPhoto, dark = dark, mark = mark, scan = scan,
                    app = app, tilt = tilt, startWithMore = more, onApp = onApp, onSnapshot = onSnapshot,
                    onAutoPhoto = onAutoPhoto, onScan = onScan, onSettings = onSettings, onTip = onTip, onSkip = onSkip,
                    tuned = tuned, startWithTuned = openTuned, onUndo = onUndo, countdown = countdown,
                    allGood = allGood, lightIdeas = lightIdeas, lightIdea = lightIdea, onLightIdea = onLightIdea,
                ) { modifier -> Image(BitmapFactory.decodeFile(art(picture).path).asImageBitmap(), null, modifier, contentScale = ContentScale.Crop, colorFilter = if (dark) ColorFilter.tint(Color(0xFF5A5650), BlendMode.Modulate) else null) }
            }
        }
        if (recording == null) waitForPhoto(language.pick("Open the last photo", "पिछली फ़ोटो खोलें"))
        shoot(name)
    }

    private fun tabs(name: String, tab: Tab, wait: String? = null, content: @Composable () -> Unit) {
        compose.setContent { GalleryTheme { TabFrame(tab, en, {}, {}, content) } }
        wait?.let(::waitForPhoto)
        shoot(name)
    }

    @Test fun homeEnglish() = home("home", en)
    @Test fun homeHindi() = home("home-hindi", Language.HINDI)

    @Test fun homeLower() {
        home("home-lower-start", en, library())
        compose.onNodeWithText("Your photos").performScrollTo()
        compose.onRoot().performTouchInput { swipeUp() }
        waitForPhoto("Portrait")
        shoot("home-lower")
    }

    @Test fun ideas() = tabs("ideas", Tab.IDEAS) { IdeasScreen(en) {} }

    @Test fun ideasFilter() {
        tabs("ideas-all", Tab.IDEAS) { IdeasScreen(en) {} }
        compose.onNode(hasText("Outfits") and isSelectable()).performClick()
        shoot("ideas-outfits")
        compose.onNodeWithText("Wear one plain color").assertExists()
        compose.onNodeWithText("Laugh and look away").assertDoesNotExist()
    }

    @Test fun ideaDetail() {
        var tried = 0
        compose.setContent { GalleryTheme { IdeaScreen(IDEAS.first { it.id == "saree" }, en, {}) { tried++ } } }
        shoot("idea")
        compose.onNodeWithText("Try it now").performClick()
        assertEquals(1, tried)
    }

    @Test fun guided() = camera("guided", CameraMode.GUIDED, "s_portrait", cue = Cue.SMILE)
    @Test fun guidedHindi() = camera("guided-hindi", CameraMode.GUIDED, "s_portrait", cue = Cue.CHIN_DOWN, language = Language.HINDI)
    @Test fun guidedReady() = camera("guided-ready", CameraMode.GUIDED, "s_head", Shots.headshot, Cue.HOLD, hold = 0.65f)
    @Test fun guidedIdea() =
        camera("guided-idea", CameraMode.GUIDED, "s_shades", Shots.candid, Cue.TURN_SLIGHTLY, idea = IDEAS.first { it.id == "laugh-away" })
    @Test fun copyPhoto() = camera("copy", CameraMode.GUIDED, "s_head", copied, Cue.STEP_BACK)
    @Test fun stencilStart() = camera("stencil-start", CameraMode.GUIDED, "s_cross", Shots.traditional, Cue.FIND_FACE, reading = FrameReading(emptyList(), LightReading(118f, null)))
    @Test fun stencilMove() = camera("stencil-move", CameraMode.GUIDED, "s_cup", Shots.casual, Cue.CENTER, reading = FrameReading(listOf(face(0.24f, 0.3f, 0.2f)), LightReading(118f, 110f)))
    /** The four steps of one pose, as the user sees them. */
    private fun step(name: String, step: GuideStep, cue: Cue = Cue.HOLD, instruct: Boolean = true, reading: FrameReading? = null, hold: Float = 0f, onNext: () -> Unit = {}, onStep: (GuideStep) -> Unit = {}) =
        camera(name, CameraMode.GUIDED, "s_crossed", cue = cue, guide = "pose-crossed", step = step, instruct = instruct, hold = hold, onNext = onNext, onStep = onStep,
            reading = reading ?: FrameReading(listOf(face(0.505f, 0.21f, 0.2f)), LightReading(118f, 110f)))
    @Test fun stepPlace() = step("step-place", GuideStep.PLACE, reading = FrameReading(emptyList(), LightReading(118f, null)))
    @Test fun stepHands() {
        var next = 0
        var to: GuideStep? = null
        step("step-hands", GuideStep.HANDS, onNext = { next++ }, onStep = { to = it })
        compose.onNodeWithText("Next").performClick()
        compose.onNode(hasText("Body") and isSelectable()).performClick()
        assertEquals(1, next)
        assertEquals(GuideStep.BODY, to)
        // The user sees the reference photo before the camera, not on it.
        compose.onNode(hasContentDescription("The photo to copy")).assertDoesNotExist()
    }
    @Test fun stepFix() = step("step-fix", GuideStep.HANDS, Cue.LEFT_ARM, instruct = false, reading = FrameReading(
        listOf(face(0.505f, 0.21f, 0.2f)), LightReading(118f, 110f),
        BodyReading(leftShoulder = Spot(0.61f, 0.42f), rightShoulder = Spot(0.18f, 0.42f), leftElbow = Spot(0.64f, 0.7f), rightElbow = Spot(0.15f, 0.7f), leftWrist = Spot(0.47f, 0.67f), rightWrist = Spot(0.3f, 0.58f)),
    ))
    /** Another person, before the pose. The outline must stay easy to see. */
    @Test fun trace() = camera("step-trace", CameraMode.GUIDED, "s_portrait", guide = "pose-crossed", step = GuideStep.HANDS, instruct = true, reading = FrameReading(listOf(face(0.5f, 0.3f, 0.2f)), LightReading(118f, 110f)))
    @Test fun traceSelfie() = camera("step-trace-selfie", CameraMode.GUIDED, "s_formal", guide = "pose-shades", step = GuideStep.PLACE, instruct = true, reading = FrameReading(listOf(face(0.5f, 0.3f, 0.2f)), LightReading(118f, 110f), around = Around(mirror = true)))
    @Test fun selfie() = camera("step-selfie", CameraMode.GUIDED, "s_head", guide = "pose-high", step = GuideStep.HANDS, instruct = true, reading = FrameReading(listOf(face(0.5f, 0.4f, 0.3f)), LightReading(118f, 110f), around = Around(mirror = true, inHand = true)))
    @Test fun posesFilter() {
        compose.setContent { GalleryTheme { PosesScreen(Occasion.FRIENDS, 16, en, {}, {}, {}, {}) } }
        shoot("poses-friends")
        compose.onNode(hasContentDescription("3 or more people")).performClick()
        compose.onNodeWithText("Sitting").performClick()
        compose.onNodeWithText("Around the table").assertExists()
        compose.onNodeWithText("Own the street").assertDoesNotExist()
        shoot("poses-filter")
        // A choice that this occasion does not have still shows poses.
        compose.onNode(hasContentDescription("2 people")).performClick()
        compose.onNodeWithText("From other occasions").assertExists()
        shoot("poses-other")
    }
    @Test fun traceCouple() = camera("step-couple", CameraMode.GUIDED, "c_couple", guide = "pose-hug", step = GuideStep.BODY, instruct = true, reading = FrameReading(listOf(face(0.4f, 0.3f, 0.18f), face(0.62f, 0.3f, 0.18f)), LightReading(118f, 110f)))
    @Test fun traceGroup() = camera("step-group", CameraMode.GUIDED, "s_line", guide = "pose-table", step = GuideStep.PLACE, instruct = true, reading = FrameReading(listOf(face(0.4f, 0.3f, 0.18f), face(0.62f, 0.3f, 0.18f)), LightReading(118f, 110f)))
    @Test fun stepReady() = step("step-ready", GuideStep.FACE, instruct = false, hold = 0.6f)
    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallStep() = camera("small-step", CameraMode.GUIDED, "s_stoop", guide = "pose-stairs", step = GuideStep.PLACE, cue = Cue.COME_CLOSER, language = Language.HINDI, reading = FrameReading(listOf(face(0.535f, 0.245f, 0.07f)), LightReading(118f, 110f)))

    @Test fun poses() {
        val actions = mutableListOf<String>()
        compose.setContent { GalleryTheme { PosesScreen(Occasion.PROFILE, 16, en, { actions += it.name }, { actions += it.id }, { actions += "scan" }, {}) } }
        shoot("poses")
        compose.onNodeWithText("Scan this place").performClick()
        compose.onNodeWithText("Beside the window").performClick()
        compose.onNodeWithText("Friends").performClick()
        assertEquals(listOf("scan", "pose-window", "FRIENDS"), actions)
    }
    @Test fun posesFestival() {
        compose.setContent { GalleryTheme { PosesScreen(Occasion.WEDDING, 20, Language.HINDI, {}, {}, {}, {}) } }
        shoot("poses-festival-hindi")
    }
    @Test fun poseDetail() {
        var tried = 0
        compose.setContent { GalleryTheme { PoseScreen(GUIDES.first { it.id == "pose-stairs" }, en, {}) { tried++ } } }
        shoot("pose")
        compose.onNodeWithText("Guide me").performClick()
        assertEquals(1, tried)
    }
    @Test fun stencilHead() = camera("stencil-head", CameraMode.GUIDED, "s_portrait", cue = Cue.LEVEL_HEAD, reading = FrameReading(
        listOf(face(0.5f, 0.42f, 0.38f)), LightReading(118f, 110f), BodyReading(leftEye = Spot(0.435f, 0.37f), rightEye = Spot(0.31f, 0.41f)),
    ))
    @Test fun stencilLight() = camera("stencil-light", CameraMode.GUIDED, "s_portrait", cue = Cue.EVEN_LIGHT, reading = FrameReading(listOf(face(0.5f, 0.42f, 0.38f)), LightReading(118f, 110f, side = -0.6f)))
    @Test fun stencilGroup() = camera("stencil-group", CameraMode.GUIDED, "s_line", Shots.group, Cue.EVERYONE_LOOKS, reading = FrameReading(
        listOf(face(0.2f, 0.41f, 0.13f), face(0.41f, 0.365f, 0.13f, yaw = 50f), face(0.6f, 0.43f, 0.125f), face(0.755f, 0.38f, 0.14f)), LightReading(118f, 110f),
    ))
    @Test fun stencilRows() = camera("stencil-rows", CameraMode.GUIDED, "s_cross", Shots.group, Cue.TWO_ROWS, reading = FrameReading(List(7) { face(0.1f + it * 0.13f, 0.3f, 0.09f) }, LightReading(118f, 110f)))
    @Test fun stencilPet() = camera("stencil-pet", CameraMode.GUIDED, "s_cup", Shots.pet, Cue.FIND_THING, reading = FrameReading(emptyList(), LightReading(118f, null)))
    @Test fun stencilPlate() = camera("stencil-plate", CameraMode.GUIDED, "c_food", Shots.food, Cue.FOOD_ANGLE, reading = FrameReading(emptyList(), LightReading(118f, null), around = Around(tilt = Tilt(68f, 0f))))
    @Test fun stencilView() = camera("stencil-view", CameraMode.GUIDED, "b_full", Shots.view, Cue.LEVEL_PHONE, reading = FrameReading(emptyList(), LightReading(118f, null), around = Around(tilt = Tilt(4f, 7f))))
    @Test fun stencilChild() = camera("stencil-child", CameraMode.GUIDED, "s_cross", Shots.child, Cue.FIND_FACE, reading = FrameReading(emptyList(), LightReading(118f, null)))
    @Test fun photo() = camera("photo", CameraMode.PHOTO, "s_cup", settings = CameraSettings(Flash.AUTO, timer = 3, grid = true))
    @Test fun photoWithoutSuggestions() {
        camera("photo-plain", CameraMode.PHOTO, "s_cross", suggestions = false, settings = CameraSettings(shape = PhotoShape.TALL))
        compose.onNodeWithText("Guided").assertDoesNotExist()
        compose.onNode(hasContentDescription("Turn suggestions on")).assertExists()
    }
    @Test fun qrCode() {
        camera("qr", CameraMode.PHOTO, "s_cup", code = "upi://pay?pa=shop@bank&pn=Corner%20Cafe")
        compose.onNodeWithText("shop@bank · Corner Cafe").assertExists()
    }
    @Test fun video() = camera("video", CameraMode.VIDEO, "s_shades")
    @Test fun videoRecording() {
        camera("video-recording", CameraMode.VIDEO, "s_shades", recording = RecordingState(14))
        compose.onNode(hasContentDescription("Change the camera")).assertExists()
        compose.onNodeWithText("0:14").assertExists()
    }
    @Test fun couple() = camera("couple", CameraMode.GUIDED, "c_couple", Shots.couple, Cue.SMILE)
    @Test fun group() = camera("group", CameraMode.GUIDED, "s_line", Shots.group, Cue.HOLD, 0.6f, cueText = "Perfect. All hold still")
    @Test fun pet() = camera("pet", CameraMode.GUIDED, "c_pet", Shots.pet, Cue.EYE_LEVEL, cueText = "You look down at it. Go down to its eyes")
    @Test fun food() = camera("food", CameraMode.GUIDED, "c_food", Shots.food, Cue.HOLD, cueText = "Perfect. Hold the phone still")
    @Test fun moreSettings() {
        var settings = CameraSettings()
        var app = AppSettings()
        camera("more", CameraMode.PHOTO, "s_cup", more = true, app = AppSettings(level = true), tilt = Tilt(4f, 0f), settings = CameraSettings(grid = true), onSettings = { settings = it }, onApp = { app = it })
        compose.onNodeWithText("Warm").performScrollTo().performClick()
        assertEquals(Look.WARM, settings.look)
        compose.onNodeWithText("Many photos").performClick()
        assertEquals(true, app.holdBurst)
    }
    @Test fun moreVideoSettings() {
        var app = AppSettings()
        camera("more-video", CameraMode.VIDEO, "s_shades", more = true, able = limits.copy(videoSizes = VideoSize.entries.toSet(), smooth60 = true, steadyVideo = true), onApp = { app = it })
        compose.onNodeWithText("4K").performClick()
        assertEquals(VideoSize.UHD, app.videoSize)
    }
    @Test fun oneTapChangesTheShape() {
        var settings = CameraSettings()
        camera("shape", CameraMode.PHOTO, "s_cup", onSettings = { settings = it })
        compose.onNode(hasContentDescription("Photo shape: 4:3")).performClick()
        assertEquals(PhotoShape.TALL, settings.shape)
    }
    @Test fun tallGuide() = camera("guide-tall", CameraMode.GUIDED, "s_cross", settings = CameraSettings(shape = PhotoShape.TALL), guide = "pose-cross", step = GuideStep.BODY, instruct = true)
    @Test fun squareGuide() = camera("guide-square", CameraMode.GUIDED, "s_portrait", settings = CameraSettings(shape = PhotoShape.SQUARE), cue = Cue.LEVEL_HEAD)
    @Test fun moreGuidedSettings() = camera("more-guided", CameraMode.GUIDED, "s_portrait", more = true)
    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallMore() = camera("small-more", CameraMode.PHOTO, "s_portrait", more = true, language = Language.HINDI)
    @Test fun squareAndLevel() = camera("square", CameraMode.PHOTO, "s_portrait", settings = CameraSettings(shape = PhotoShape.SQUARE, locked = true), app = AppSettings(level = true), tilt = Tilt(3f, 5f))
    @Test fun photoDuringVideo() {
        var count = 0
        camera("video-photo", CameraMode.VIDEO, "s_shades", recording = RecordingState(8), onSnapshot = { count++ })
        compose.onNode(hasContentDescription("Take a photo too")).performClick()
        assertEquals(1, count)
    }
    @Test fun videoFlipped() = camera("video-flipped", CameraMode.VIDEO, "s_head", recording = RecordingState(19))
    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallVideo() = camera("small-video", CameraMode.VIDEO, "s_head", able = CameraLimits(1f..4f, -6..6, true))

    @Test fun shutterTapAndHold() {
        val events = mutableListOf<String>()
        compose.setContent {
            CameraTheme {
                CameraContent(
                    CameraMode.PHOTO, Shots.portrait, Shots.all, DirectorState(Cue.FIND_FACE, 0f, false, false), CameraSettings(), limits, en,
                    onShutter = { events += "tap" }, onHold = { events += "hold $it" },
                ) {}
            }
        }
        val shutter = compose.onNode(hasContentDescription("Take the photo now"))
        shutter.performTouchInput { click() }
        assertEquals(1, events.count { it == "tap" })
        events.clear()
        shutter.performTouchInput { longClick() }
        assertEquals(listOf("hold true", "hold false"), events)
    }

    @Test fun settingsScreen() {
        var settings = AppSettings()
        compose.setContent { GalleryTheme { SettingsScreen(settings, true, { settings = it }) {} } }
        shoot("settings")
        compose.onNodeWithText("Off").performClick()
        assertEquals(TipMode.OFF, settings.tips)
        compose.onNodeWithText("Auto").performClick()
        assertEquals(TipMode.AUTO, settings.tips)
    }

    private val zoomTip = Tip(TipKind.ZOOM, Txt("Zoom to 2×", ""), Txt("The face is small. Zoom keeps its shape.", "")) { it.copy(zoom = 2f) }

    @Test fun timerCounts() {
        camera("timer-guided", CameraMode.GUIDED, "s_lapels", guide = "pose-lapels", step = GuideStep.BODY, settings = CameraSettings(timer = 5), countdown = 3)
        compose.onNode(hasContentDescription("Stop the timer")).assertExists()
    }
    @Test fun timerInGuided() {
        val times = mutableListOf<Int>()
        camera("timer-off", CameraMode.GUIDED, "s_lapels", guide = "pose-lapels", step = GuideStep.BODY, onSettings = { times += it.timer })
        compose.onNode(hasContentDescription("Timer is off")).performClick()
        assertEquals(listOf(3), times)
    }

    private val lightUp = Tuned(TuneKind.LIGHT, 0f, 0.7f, Txt("The light is behind you", "रोशनी आपके पीछे है"), 0)
    private val nearer = Tuned(TuneKind.ZOOM, 1f, 1.6f, Txt("You look small in the frame", "आप फ़्रेम में छोटे दिख रहे हैं"), 1)
    private val taller = Tuned(TuneKind.SHAPE, 0f, 1f, Txt("Room for the whole body", "पूरे शरीर के लिए जगह"), 2)

    private val lit = Tuned(TuneKind.LOOK, 0f, 1f, LightKind.DARK.title, 3, Grade(1.3, 0.55, 0.25, 0.0, 0.1, 0.8, 0.0))
    @Test fun tuneLook() = camera("tune-look", CameraMode.PHOTO, "s_cross", tuned = listOf(lit))
    @Test fun tuneLookList() = camera("tune-look-list", CameraMode.GUIDED, "s_lapels", guide = "pose-lapels", step = GuideStep.BODY, tuned = listOf(nearer, lit), openTuned = true)
    private val ideas = LightIdeas(Txt("Soft, gray light", "हल्की, धूसर रोशनी"), listOf(
        LightIdea("golden", Txt("Warm glow", "गर्म चमक"), Grade(0.15, 0.0, 0.0, 0.0, 0.35, 0.15, 0.1)),
        LightIdea("clean", Txt("Cool and clean", "ठंडा और साफ़"), Grade(0.25, 0.0, 0.0, 0.0, -0.25, 0.2, -0.2)),
        LightIdea("moody", Txt("Deep and moody", "गहरा मूड"), Grade(-0.35, 0.0, 0.0, 0.0, 0.0, 0.5, -0.3)),
    ))
    @Test fun tuneIdeas() {
        val used = mutableListOf<String>()
        camera("tune-ideas", CameraMode.GUIDED, "s_lapels", guide = "pose-lapels", step = GuideStep.BODY, allGood = true, lightIdeas = ideas, onLightIdea = { used += it.key })
        compose.onNodeWithText("Deep and moody").performClick()
        assertEquals(listOf("moody"), used)
    }
    @Test fun tuneIdeasHindi() = camera("tune-ideas-hindi", CameraMode.PHOTO, "s_cross", language = Language.HINDI, allGood = true, lightIdeas = ideas)
    @Test fun tuneIdeasSmall() = camera("tune-ideas-small", CameraMode.PHOTO, "s_cross", lightIdeas = ideas)
    @Test fun tuneIdeaChosen() = camera("tune-idea-chosen", CameraMode.PHOTO, "s_cross", tuned = listOf(Tuned(TuneKind.LOOK, 0f, 1f, ideas.list[0].name, 3, ideas.list[0].look)), openTuned = true, lightIdeas = ideas, lightIdea = ideas.list[0])
    @Test fun tuneLight() = camera("tune-light", CameraMode.PHOTO, "s_cross", tuned = listOf(lightUp))
    @Test fun tuneZoom() = camera("tune-zoom", CameraMode.GUIDED, "s_lapels", guide = "pose-lapels", step = GuideStep.BODY, tuned = listOf(nearer))
    @Test fun tuneShapeHindi() = camera("tune-shape-hindi", CameraMode.PHOTO, "s_cross", language = Language.HINDI, tuned = listOf(taller), settings = CameraSettings(shape = PhotoShape.TALL))
    @Test fun tuneList() {
        val undone = mutableListOf<TuneKind>()
        camera("tune-list", CameraMode.PHOTO, "s_cross", tuned = listOf(lightUp, nearer, taller), openTuned = true, settings = CameraSettings(shape = PhotoShape.TALL), onUndo = { undone += it })
        compose.onNode(hasContentDescription("Undo Zoom")).performClick()
        assertEquals(listOf(TuneKind.ZOOM), undone)
        compose.onNode(hasContentDescription("Close the list")).performClick()
        compose.onNode(hasContentDescription("What the camera changed: Camera brightness +0.7, Zoom 1.6×, Shape 9:16")).assertExists()
        shoot("tune-folded")
    }

    @Test fun tipAsk() {
        val answers = mutableListOf<Boolean>()
        camera("tip-ask", CameraMode.PHOTO, "s_cross", tip = zoomTip, onTip = { answers += it })
        compose.onNodeWithText("Use").performClick()
        compose.onNode(hasContentDescription("Not now")).performClick()
        assertEquals(listOf(true, false), answers)
    }
    @Test fun tipAuto() {
        val answers = mutableListOf<Boolean>()
        camera("tip-auto", CameraMode.PHOTO, "s_cross", tip = zoomTip, tipDone = true, settings = CameraSettings(zoom = 2f), onTip = { answers += it })
        compose.onNodeWithText("Undo").performClick()
        assertEquals(listOf(false), answers)
    }
    private fun words(cue: Cue, spot: BrightSpot? = null, around: Around) =
        cue.lines(FrameReading(emptyList(), LightReading(118f, 110f, 6f, spot = spot), around = around)).first().of(en)

    /** The window of the cafe is on the left. The wall is on the other side. */
    private fun cafe() = RoomScan().apply {
        for (index in 0..11) repeat(3) {
            add(index * 30f, when (index) {
                3 -> RoomLook(9.5f, 0.3f, 0.2f)
                2, 4 -> RoomLook(8f, 0.05f, 0.2f)
                9 -> RoomLook(6f, 0f, 0.3f, 120f, 108f, 114f, setOf(Thing.PLANTS, Thing.CHAIR))
                6, 7 -> RoomLook(5.5f, 0f, 0.6f, things = setOf(Thing.SHELF))
                else -> RoomLook(6f, 0f, 0.35f)
            })
        }
    }.plan(null, late = false)!!

    @Test fun scanLook() {
        val actions = mutableListOf<ScanAction>()
        camera("scan", CameraMode.GUIDED, "s_cup", scan = ScanView.Looking(List(12) { it < 7 }, 7, Txt("I see: plants", ""), RoomFound(light = true, things = 2, poses = 5)), onScan = { actions += it })
        compose.onNodeWithText("Show the plan now").performClick()
        compose.onNodeWithText("Skip").performClick()
        assertEquals(listOf(ScanAction.FINISH, ScanAction.CLOSE), actions)
    }
    @Test fun scanPlan() {
        val actions = mutableListOf<ScanAction>()
        camera("scan-plan", CameraMode.GUIDED, "s_cup", scan = ScanView.Ready(cafe()), onScan = { actions += it })
        compose.onNodeWithText("Show me").performClick()
        assertEquals(listOf(ScanAction.TURN), actions)
    }
    @Test fun scanPoses() {
        val chosen = mutableListOf<Suggestion>()
        camera("scan-poses", CameraMode.GUIDED, "s_cup", scan = ScanView.Ready(cafe()), canPose = true, occasion = Occasion.CAFE, onPose = { chosen += it })
        compose.onNodeWithText("Edge of the chair").performClick()
        assertEquals("the chair of the cafe", 9, chosen.single().direction)
    }
    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallScanPoses() = camera("small-scan-poses", CameraMode.GUIDED, "s_portrait", scan = ScanView.Ready(cafe()), canPose = true, language = Language.HINDI)
    @Test fun scanTurn() = camera("scan-turn", CameraMode.GUIDED, "s_cup", scan = ScanView.Turning(64, false))
    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallScanPlan() = camera("small-scan-plan", CameraMode.GUIDED, "s_portrait", scan = ScanView.Ready(cafe()), language = Language.HINDI)
    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallScan() = camera("small-scan", CameraMode.PHOTO, "s_portrait", scan = ScanView.Looking(List(12) { it < 3 }, 3, null))

    @Test fun removeTheLight() = camera(
        "light-behind", CameraMode.GUIDED, "s_cup", cue = Cue.REMOVE_LIGHT, mark = Offset(0.12f, 0.2f),
        cueText = words(Cue.REMOVE_LIGHT, BrightSpot(0.12f, 0.2f, 0.05f), Around()),
    )
    @Test fun nightMode() {
        var settings = CameraSettings()
        camera("night", CameraMode.GUIDED, "s_cross", Shots.full, Cue.USE_LIGHT, dark = true, onSettings = { settings = it },
            cueText = words(Cue.USE_LIGHT, around = Around(late = true, things = setOf(Thing.ROOM), nightMode = true)))
        compose.onNodeWithText("Night mode is on").performClick()
        assertEquals(false, settings.night)
    }
    @Test fun manualPhoto() {
        val changes = mutableListOf<Boolean>()
        camera("manual", CameraMode.GUIDED, "s_portrait", cue = Cue.HOLD, autoPhoto = false, cueText = "Perfect. Take the photo now", onAutoPhoto = { changes += it })
        compose.onNode(hasContentDescription("Automatic photo")).performClick()
        assertEquals(listOf(true), changes)
    }
    @Test fun busyPanel() = camera("busy", CameraMode.PHOTO, "s_portrait", busy = "Making the photo clear")

    @Test fun tipOptions() = camera(
        "tip-options", CameraMode.PHOTO, "s_portrait",
        tip = Tip(
            TipKind.LIGHT_BEHIND,
            Txt("Bright light behind you. Turn it off", ""),
            Txt("Or move the phone away from the light", ""),
            options = listOf(TipOption(Txt("Boost face", ""), { it.copy(exposure = 2) }, TipKind.BRIGHTER)),
            apply = null,
        ),
    )

    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallTipOptions() = camera(
        "small-tip-options", CameraMode.PHOTO, "s_portrait",
        tip = Tip(
            TipKind.LIGHT_BEHIND,
            Txt("Bright light behind you. Turn it off", ""),
            Txt("Or move the phone away from the light", ""),
            options = listOf(TipOption(Txt("Boost face", ""), { it.copy(exposure = 2) }, TipKind.BRIGHTER)),
            apply = null,
        ),
    )

    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallNight() = camera("small-night", CameraMode.PHOTO, "s_portrait", dark = true,
        tip = Tip(TipKind.LIGHT_BEHIND, Txt("Bright light behind you, on the left. Turn it off", ""), Txt("Or move the phone until that light is not in the picture", ""), apply = null))

    @Test fun findPlace() = camera("place", CameraMode.GUIDED, "s_cup", place = PlaceScore(88, Txt("Good light and a clean background", "")))
    @Test fun friendMode() = camera("friend", CameraMode.GUIDED, "s_cross", Shots.full, Cue.SHOW_FEET, friend = true)
    @Test fun outfitAdvice() {
        var skipped = 0
        camera("advice", CameraMode.GUIDED, "s_crossed", Shots.formal, Cue.PLAIN_CLOTHES, onSkip = { skipped++ })
        compose.onNodeWithText("Skip this").performClick()
        assertEquals(1, skipped)
    }
    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallPlace() = camera("small-place", CameraMode.GUIDED, "s_portrait", place = PlaceScore(52, Txt("Too dark. Go near a window", "")))
    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallTip() = camera("small-tip", CameraMode.PHOTO, "s_portrait", tip = zoomTip)

    @Test fun homeWithoutSuggestions() {
        home("home-plain", en, suggestions = false)
        compose.onNodeWithText("Good for right now").assertDoesNotExist()
    }

    @Test fun pro() = camera("pro", CameraMode.PRO, "b_full", settings = CameraSettings(pro = ProSettings(iso = 200, shutter = 8_000_000), raw = true), able = limits.copy(raw = true))
    @Test fun moon() = camera("moon", CameraMode.MOON, "moon", settings = CameraSettings(zoom = 10f, pro = moonSettings(limits)))

    @Test fun photos() {
        val all = library()
        tabs("photos", Tab.PHOTOS, "Moon") { PhotosScreen(all, en, {}, {}) }
        compose.waitUntil(10_000) { compose.onAllNodes(hasContentDescription("Candid")).fetchSemanticsNodes().isNotEmpty() }
        shoot("photos")
    }

    @Test fun photosEmpty() = tabs("photos-empty", Tab.PHOTOS) { PhotosScreen(emptyList(), en, {}, {}) }

    @Test fun viewer() {
        var sealed = true
        val all = library()
        compose.setContent { CameraTheme { ViewerScreen(all, all[1], true, SocialApp.entries.map { ShareTarget(it, null) }, en, {}, { _, _ -> }, {}, {}, {}, isReal = { it == all[1].file }, seal = true, onSeal = { sealed = it }) } }
        waitForPhoto("Traditional")
        compose.waitUntil(10_000) { compose.onAllNodes(hasText("Captured Real")).fetchSemanticsNodes().isNotEmpty() }
        shoot("viewer")
        compose.onNodeWithText("Seal on").performClick()
        assertTrue(!sealed)
        compose.onNodeWithText("Captured Real").performClick()
        compose.onNodeWithText("Send as a file").assertExists()
    }

    @Test fun editor() {
        compose.setContent {
            CameraTheme {
                EditScreen(BitmapFactory.decodeFile(art("s_shades").path), false, en, {}, {}, Edits().with(Look.WARM))
            }
        }
        shoot("edit")
        compose.onNodeWithText("Crop").performScrollTo().performClick()
        compose.onNodeWithText("Square").performScrollTo().performClick()
        shoot("edit-crop")
    }

    private fun background(name: String, picture: String, edits: Edits, tool: EditTool) {
        val mask = exampleMask(picture)
        compose.setContent { CameraTheme { EditScreen(BitmapFactory.decodeFile(art(picture).path), false, en, {}, {}, edits, tool, onMask = { mask }) } }
        // The new background comes from a different thread.
        compose.waitForIdle()
        Thread.sleep(2_500)
        shoot(name)
    }
    @Test fun editorBackground() = background("edit-background", "a_casual", Edits(backdrop = Backdrop.Scene(R.drawable.bg_festive)), EditTool.BACKGROUND)
    @Test fun editorStyle() = background("edit-style", "a_casual", Edits(style = Style.COMIC), EditTool.STYLE)

    @Test fun editorStory() {
        val ink = android.graphics.Color.WHITE
        val layers = listOf(
            StrokeLayer(listOf(0.2f to 0.87f, 0.4f to 0.885f, 0.6f to 0.875f, 0.8f to 0.885f), 0xFFFFC93C.toInt()),
            TextLayer("☕", ink, 0.82f, 0.2f, 0.2f, 12f),
            TextLayer("Sunday, slowly", ink, 0.5f, 0.8f, 0.11f),
        )
        compose.setContent {
            CameraTheme { EditScreen(BitmapFactory.decodeFile(art("s_cup").path), false, en, {}, {}, Edits(layers = layers), EditTool.STICKER, real = true) }
        }
        shoot("edit-story")
    }

    @Test fun review() {
        compose.setContent { CameraTheme { ReviewScreen(listOf(art("s_head"), art("s_portrait"), art("s_shades")), 1, Shots.portrait, Pack.MATRIMONY, en, {}, {}) } }
        waitForPhoto("Portrait")
        shoot("review")
    }

    // A small, low-cost phone. It has no manual control.
    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallHome() = home("small-home", en)

    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallGuided() = camera("small-guided", CameraMode.GUIDED, "s_portrait", cue = Cue.FACE_THE_LIGHT)

    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallPro() = camera("small-pro", CameraMode.PRO, "s_head", able = CameraLimits(1f..4f, -6..6, true))
}
