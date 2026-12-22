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
import com.aayanrehman.realphotostudio.camera.MoonStep
import com.aayanrehman.realphotostudio.camera.ProSettings
import com.aayanrehman.realphotostudio.camera.moonSettings
import com.aayanrehman.realphotostudio.director.Around
import com.aayanrehman.realphotostudio.director.BrightSpot
import com.aayanrehman.realphotostudio.director.Cue
import com.aayanrehman.realphotostudio.director.DirectorState
import com.aayanrehman.realphotostudio.director.FaceReading
import com.aayanrehman.realphotostudio.director.FrameReading
import com.aayanrehman.realphotostudio.director.LightReading
import com.aayanrehman.realphotostudio.director.RoomLook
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
    private fun art(name: String) = File("src/main/res/drawable-nodpi/$name.jpg")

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
        "a_portrait" to "portrait", "a_full" to "traditional", "a_formal" to "formal", "moon" to "moon",
        "a_casual" to "casual", "b_formal" to "formal", "a_candid" to "candid", "b_portrait" to "headshot", "b_full" to "traditional",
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

    private fun camera(
        name: String, mode: CameraMode, picture: String, shot: Shot = Shots.portrait, cue: Cue = Cue.FIND_FACE, hold: Float = 0f,
        language: Language = en, idea: Idea? = null, reference: String? = null,
        settings: CameraSettings = CameraSettings(), able: CameraLimits = limits,
        suggestions: Boolean = true, recording: RecordingState? = null, code: String? = null, tip: Tip? = null, tipDone: Boolean = false,
        friend: Boolean = false, place: PlaceScore? = null, moon: MoonStep = MoonStep.READY,
        cueText: String? = null, autoPhoto: Boolean = true, dark: Boolean = false, mark: Offset? = null, scan: ScanView? = null,
        app: AppSettings = AppSettings(), tilt: Tilt? = null, more: Boolean = false, onApp: (AppSettings) -> Unit = {}, onSnapshot: () -> Unit = {},
        onAutoPhoto: (Boolean) -> Unit = {}, onScan: (ScanAction) -> Unit = {}, onSettings: (CameraSettings) -> Unit = {}, onTip: (Boolean) -> Unit = {}, onSkip: () -> Unit = {},
    ) {
        compose.setContent {
            CameraTheme {
                CameraContent(
                    mode, shot, (listOf(shot) + Shots.all).distinctBy { it.id }.sortedBy { Shots.all.indexOf(it) }, DirectorState(cue, hold, speak = false, capture = false), settings, able, language,
                    idea = idea, reference = reference?.let(::art), lastPhoto = art("a_casual"),
                    suggestions = suggestions, recording = recording, code = code, tip = tip, tipDone = tipDone,
                    friend = friend, place = place, bestPlace = 91, moon = moon, cueText = cueText, autoPhoto = autoPhoto, dark = dark, mark = mark, scan = scan,
                    app = app, tilt = tilt, startWithMore = more, onApp = onApp, onSnapshot = onSnapshot,
                    onAutoPhoto = onAutoPhoto, onScan = onScan, onSettings = onSettings, onTip = onTip, onSkip = onSkip,
                ) { modifier -> Image(BitmapFactory.decodeFile(art(picture).path).asImageBitmap(), null, modifier, contentScale = ContentScale.Crop, colorFilter = if (dark) ColorFilter.tint(Color(0xFF5A5650), BlendMode.Modulate) else null) }
            }
        }
        if (recording == null) waitForPhoto(language.pick("Open the last photo", "पिछली फ़ोटो खोलें"))
        if (reference != null) waitForPhoto("The photo to copy")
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

    @Test fun guided() = camera("guided", CameraMode.GUIDED, "a_portrait", cue = Cue.SMILE)
    @Test fun guidedHindi() = camera("guided-hindi", CameraMode.GUIDED, "a_portrait", cue = Cue.CHIN_DOWN, language = Language.HINDI)
    @Test fun guidedReady() = camera("guided-ready", CameraMode.GUIDED, "b_portrait", Shots.headshot, Cue.HOLD, hold = 0.65f)
    @Test fun guidedIdea() =
        camera("guided-idea", CameraMode.GUIDED, "a_candid", Shots.candid, Cue.TURN_SLIGHTLY, idea = IDEAS.first { it.id == "laugh-away" })
    @Test fun copyPhoto() = camera("copy", CameraMode.GUIDED, "b_portrait", copied, Cue.STEP_BACK, reference = "a_candid")
    @Test fun photo() = camera("photo", CameraMode.PHOTO, "a_casual", settings = CameraSettings(Flash.AUTO, timer = 3, grid = true))
    @Test fun photoWithoutSuggestions() {
        camera("photo-plain", CameraMode.PHOTO, "a_full", suggestions = false, settings = CameraSettings(tall = true))
        compose.onNodeWithText("Guided").assertDoesNotExist()
        compose.onNode(hasContentDescription("Turn suggestions on")).assertExists()
    }
    @Test fun qrCode() {
        camera("qr", CameraMode.PHOTO, "a_casual", code = "upi://pay?pa=shop@bank&pn=Corner%20Cafe")
        compose.onNodeWithText("shop@bank · Corner Cafe").assertExists()
    }
    @Test fun video() = camera("video", CameraMode.VIDEO, "a_candid")
    @Test fun videoRecording() {
        camera("video-recording", CameraMode.VIDEO, "a_candid", recording = RecordingState(14))
        compose.onNode(hasContentDescription("Change the camera")).assertExists()
        compose.onNodeWithText("0:14").assertExists()
    }
    @Test fun couple() = camera("couple", CameraMode.GUIDED, "c_couple", Shots.couple, Cue.SMILE)
    @Test fun group() = camera("group", CameraMode.GUIDED, "c_group", Shots.group, Cue.HOLD, 0.6f, cueText = "Perfect. All hold still")
    @Test fun pet() = camera("pet", CameraMode.GUIDED, "c_pet", Shots.pet, Cue.EYE_LEVEL, cueText = "You look down at it. Go down to its eyes")
    @Test fun food() = camera("food", CameraMode.GUIDED, "c_food", Shots.food, Cue.HOLD, cueText = "Perfect. Hold the phone still")
    @Test fun moreSettings() {
        var settings = CameraSettings()
        var app = AppSettings()
        camera("more", CameraMode.PHOTO, "a_casual", more = true, app = AppSettings(level = true), tilt = Tilt(4f, 0f), settings = CameraSettings(grid = true), onSettings = { settings = it }, onApp = { app = it })
        compose.onNodeWithText("1:1").performClick()
        assertEquals(true, settings.square)
        compose.onNodeWithText("Warm").performScrollTo().performClick()
        assertEquals(Look.WARM, settings.look)
        compose.onNodeWithText("Many photos").performClick()
        assertEquals(true, app.holdBurst)
    }
    @Test fun moreVideoSettings() {
        var app = AppSettings()
        camera("more-video", CameraMode.VIDEO, "a_candid", more = true, able = limits.copy(videoSizes = VideoSize.entries.toSet(), smooth60 = true, steadyVideo = true), onApp = { app = it })
        compose.onNodeWithText("4K").performClick()
        assertEquals(VideoSize.UHD, app.videoSize)
    }
    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallMore() = camera("small-more", CameraMode.PHOTO, "a_portrait", more = true, language = Language.HINDI)
    @Test fun squareAndLevel() = camera("square", CameraMode.PHOTO, "a_portrait", settings = CameraSettings(square = true, locked = true), app = AppSettings(level = true), tilt = Tilt(3f, 5f))
    @Test fun photoDuringVideo() {
        var count = 0
        camera("video-photo", CameraMode.VIDEO, "a_candid", recording = RecordingState(8), onSnapshot = { count++ })
        compose.onNode(hasContentDescription("Take a photo too")).performClick()
        assertEquals(1, count)
    }
    @Test fun videoFlipped() = camera("video-flipped", CameraMode.VIDEO, "b_portrait", recording = RecordingState(19))
    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallVideo() = camera("small-video", CameraMode.VIDEO, "b_portrait", able = CameraLimits(1f..4f, -6..6, true))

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

    @Test fun tipAsk() {
        val answers = mutableListOf<Boolean>()
        camera("tip-ask", CameraMode.PHOTO, "a_full", tip = zoomTip, onTip = { answers += it })
        compose.onNodeWithText("Use").performClick()
        compose.onNode(hasContentDescription("Not now")).performClick()
        assertEquals(listOf(true, false), answers)
    }
    @Test fun tipAuto() {
        val answers = mutableListOf<Boolean>()
        camera("tip-auto", CameraMode.PHOTO, "a_full", tip = zoomTip, tipDone = true, settings = CameraSettings(zoom = 2f), onTip = { answers += it })
        compose.onNodeWithText("Undo").performClick()
        assertEquals(listOf(false), answers)
    }
    private fun words(cue: Cue, spot: BrightSpot? = null, around: Around) =
        cue.lines(FrameReading(emptyList(), LightReading(118f, 110f, 6f, spot = spot), around = around)).first().of(en)

    /** The window of the cafe is on the left. The wall is on the other side. */
    private fun cafe() = RoomScan().apply {
        for (index in 0..11) repeat(2) {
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
        camera("scan", CameraMode.GUIDED, "a_casual", scan = ScanView.Looking(List(12) { it < 7 }, 7, Txt("I see: plants", "")), onScan = { actions += it })
        compose.onNodeWithText("Show the plan now").performClick()
        compose.onNodeWithText("Skip").performClick()
        assertEquals(listOf(ScanAction.FINISH, ScanAction.CLOSE), actions)
    }
    @Test fun scanPlan() {
        val actions = mutableListOf<ScanAction>()
        camera("scan-plan", CameraMode.GUIDED, "a_casual", scan = ScanView.Ready(cafe()), onScan = { actions += it })
        compose.onNodeWithText("Show me").performClick()
        assertEquals(listOf(ScanAction.TURN), actions)
    }
    @Test fun scanTurn() = camera("scan-turn", CameraMode.GUIDED, "a_casual", scan = ScanView.Turning(64, false))
    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallScanPlan() = camera("small-scan-plan", CameraMode.GUIDED, "a_portrait", scan = ScanView.Ready(cafe()), language = Language.HINDI)
    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallScan() = camera("small-scan", CameraMode.PHOTO, "a_portrait", scan = ScanView.Looking(List(12) { it < 3 }, 3, null))

    @Test fun removeTheLight() = camera(
        "light-behind", CameraMode.GUIDED, "a_casual", cue = Cue.REMOVE_LIGHT, mark = Offset(0.12f, 0.2f),
        cueText = words(Cue.REMOVE_LIGHT, BrightSpot(0.12f, 0.2f, 0.05f), Around()),
    )
    @Test fun nightMode() {
        var settings = CameraSettings()
        camera("night", CameraMode.GUIDED, "a_full", Shots.full, Cue.USE_LIGHT, dark = true, onSettings = { settings = it },
            cueText = words(Cue.USE_LIGHT, around = Around(late = true, things = setOf(Thing.ROOM), nightMode = true)))
        compose.onNodeWithText("Night mode is on").performClick()
        assertEquals(false, settings.night)
    }
    @Test fun manualPhoto() {
        val changes = mutableListOf<Boolean>()
        camera("manual", CameraMode.GUIDED, "a_portrait", cue = Cue.HOLD, autoPhoto = false, cueText = "Perfect. Take the photo now", onAutoPhoto = { changes += it })
        compose.onNode(hasContentDescription("Automatic photo")).performClick()
        assertEquals(listOf(true), changes)
    }
    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallNight() = camera("small-night", CameraMode.PHOTO, "a_portrait", dark = true,
        tip = Tip(TipKind.LIGHT_BEHIND, Txt("Bright light behind you, on the left. Turn it off", ""), Txt("Or move the phone until that light is not in the picture", ""), null))

    @Test fun findPlace() = camera("place", CameraMode.GUIDED, "a_casual", place = PlaceScore(88, Txt("Good light and a clean background", "")))
    @Test fun friendMode() = camera("friend", CameraMode.GUIDED, "a_full", Shots.full, Cue.SHOW_FEET, friend = true)
    @Test fun outfitAdvice() {
        var skipped = 0
        camera("advice", CameraMode.GUIDED, "b_formal", Shots.formal, Cue.PLAIN_CLOTHES, onSkip = { skipped++ })
        compose.onNodeWithText("Skip this").performClick()
        assertEquals(1, skipped)
    }
    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallPlace() = camera("small-place", CameraMode.GUIDED, "a_portrait", place = PlaceScore(52, Txt("Too dark. Go near a window", "")))
    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallTip() = camera("small-tip", CameraMode.PHOTO, "a_portrait", tip = zoomTip)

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
        val all = library()
        all[1].file.appendBytes("c2pa".toByteArray())
        compose.setContent { CameraTheme { ViewerScreen(all, all[1], true, SocialApp.entries.map { ShareTarget(it, null) }, en, {}, { _, _ -> }, {}, {}, {}) } }
        waitForPhoto("Traditional")
        compose.waitUntil(10_000) { compose.onAllNodes(hasText("Captured Real")).fetchSemanticsNodes().isNotEmpty() }
        shoot("viewer")
        compose.onNodeWithText("Captured Real").performClick()
        compose.onNodeWithText("Send as a file").assertExists()
    }

    @Test fun editor() {
        compose.setContent {
            CameraTheme {
                EditScreen(BitmapFactory.decodeFile(art("a_candid").path), false, en, {}, {}, Edits().with(Look.WARM))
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
            CameraTheme { EditScreen(BitmapFactory.decodeFile(art("a_casual").path), false, en, {}, {}, Edits(layers = layers), EditTool.STICKER, real = true) }
        }
        shoot("edit-story")
    }

    @Test fun review() {
        compose.setContent { CameraTheme { ReviewScreen(listOf(art("b_portrait"), art("a_portrait"), art("a_candid")), 1, Shots.portrait, Pack.MATRIMONY, en, {}, {}) } }
        waitForPhoto("Portrait")
        shoot("review")
    }

    // A small, low-cost phone. It has no manual control.
    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallHome() = home("small-home", en)

    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallGuided() = camera("small-guided", CameraMode.GUIDED, "a_portrait", cue = Cue.FACE_THE_LIGHT)

    @Config(qualifiers = "w360dp-h640dp-320dpi")
    @Test fun smallPro() = camera("small-pro", CameraMode.PRO, "b_portrait", able = CameraLimits(1f..4f, -6..6, true))
}
