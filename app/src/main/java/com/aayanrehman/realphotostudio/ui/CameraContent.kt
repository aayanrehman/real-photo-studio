package com.aayanrehman.realphotostudio.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aayanrehman.realphotostudio.camera.CameraLimits
import com.aayanrehman.realphotostudio.camera.CodeKind
import com.aayanrehman.realphotostudio.camera.MoonStep
import com.aayanrehman.realphotostudio.camera.ProControl
import com.aayanrehman.realphotostudio.camera.ProSettings
import com.aayanrehman.realphotostudio.camera.codeKind
import com.aayanrehman.realphotostudio.camera.codeLabel
import com.aayanrehman.realphotostudio.director.Cue
import com.aayanrehman.realphotostudio.director.FRAME_WIDTH
import com.aayanrehman.realphotostudio.director.FrameReading
import com.aayanrehman.realphotostudio.director.Mark
import com.aayanrehman.realphotostudio.director.ShotSpec
import com.aayanrehman.realphotostudio.director.Stencil
import com.aayanrehman.realphotostudio.director.Tone
import com.aayanrehman.realphotostudio.director.stencil
import com.aayanrehman.realphotostudio.shoot.Occasion
import com.aayanrehman.realphotostudio.shoot.PoseGuide
import com.aayanrehman.realphotostudio.director.GuideStep
import com.aayanrehman.realphotostudio.director.Suggestion
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.width
import com.aayanrehman.realphotostudio.director.DirectorState
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.director.PlaceScore
import com.aayanrehman.realphotostudio.director.Stage
import com.aayanrehman.realphotostudio.director.Subject
import com.aayanrehman.realphotostudio.director.Tilt
import com.aayanrehman.realphotostudio.shoot.AppSettings
import com.aayanrehman.realphotostudio.shoot.Look
import com.aayanrehman.realphotostudio.shoot.TipMode
import androidx.activity.compose.BackHandler
import com.aayanrehman.realphotostudio.director.stage
import com.aayanrehman.realphotostudio.shoot.Idea
import com.aayanrehman.realphotostudio.shoot.Shot
import com.aayanrehman.realphotostudio.shoot.Txt
import com.composables.icons.lucide.R as Lucide
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

enum class CameraMode(val title: Txt, val photoId: String) {
    GUIDED(Txt("Guided", "गाइड"), "guided"),
    PHOTO(Txt("Photo", "फ़ोटो"), "photo"),
    VIDEO(Txt("Video", "वीडियो"), "video"),
    PRO(Txt("Pro", "प्रो"), "pro"),
    MOON(Txt("Moon", "चाँद"), "moon"),
}

enum class Flash { OFF, AUTO, ON }

/** Everything that the user can set on the camera. */
data class CameraSettings(
    val flash: Flash = Flash.OFF,
    val timer: Int = 0,
    val grid: Boolean = false,
    val zoom: Float = 1f,
    val exposure: Int = 0,
    val pro: ProSettings = ProSettings(),
    val voice: Boolean = true,
    /** Photo and Guided use it. Video is always tall. */
    val shape: PhotoShape = PhotoShape.USUAL,
    /** The filter on the live picture and on the photo. */
    val look: Look = Look.REAL,
    /** The focus and the light do not change until the next tap. */
    val locked: Boolean = false,
    val mic: Boolean = true,
    /** Pro mode also saves the data of the sensor, for editing on a computer. */
    val raw: Boolean = false,
    /** Night mode turns on alone in a dark place. False when the user turned it off. */
    val night: Boolean = true,
)

/** The video that the camera records now. */
data class RecordingState(val seconds: Long, val paused: Boolean = false)

/** The layout of the camera screen. [viewfinder] draws the live picture. */
@Composable
fun CameraContent(
    mode: CameraMode,
    shot: Shot,
    shots: List<Shot>,
    state: DirectorState,
    settings: CameraSettings,
    limits: CameraLimits,
    language: Language,
    /** What the camera sees now. The marks follow it. */
    reading: FrameReading? = null,
    /** The pose with fixed steps, or null for a usual photo. */
    guide: PoseGuide? = null,
    onStep: (GuideStep) -> Unit = {},
    onNext: () -> Unit = {},
    /** The plan of the place also shows poses. Then the user selects one with [onPose]. */
    canPose: Boolean = false,
    occasion: Occasion? = null,
    onPose: (Suggestion) -> Unit = {},
    problem: String? = null,
    countdown: Int = 0,
    idea: Idea? = null,
    reference: File? = null,
    /** The shape of a pose that the user added. */
    outline: File? = null,
    lastPhoto: File? = null,
    canSwitch: Boolean = true,
    suggestions: Boolean = true,
    recording: RecordingState? = null,
    /** The QR code that the camera sees. */
    code: String? = null,
    /** What the app does now, for example during a burst. */
    busy: String? = null,
    /** The live light graph, while the app reads the place. */
    bars: List<Float>? = null,
    /** The app read the place, and no change was necessary. */
    allGood: Boolean = false,
    /** What the app changed before this photo. */
    tuned: List<Tuned> = emptyList(),
    startWithTuned: Boolean = false,
    onUndo: (TuneKind) -> Unit = {},
    tip: Tip? = null,
    /** True when the app already used the tip. The user can then undo it. */
    tipDone: Boolean = false,
    friend: Boolean = false,
    /** The score of this place, during the search for a good place. */
    place: PlaceScore? = null,
    bestPlace: Int = 0,
    /** The words for the cue in this place. Null gives the usual words. */
    cueText: String? = null,
    /** The guide takes the photo alone. */
    autoPhoto: Boolean = true,
    /** The place is dark, so night mode is possible. */
    dark: Boolean = false,
    /** A light that the user must remove: a position in the picture, as fractions. */
    mark: Offset? = null,
    canScan: Boolean = true,
    scan: ScanView? = null,
    app: AppSettings = AppSettings(),
    tilt: Tilt? = null,
    /** The user holds the phone sideways. The drawings for an upright phone are then wrong. */
    sideways: Boolean = false,
    /** Opens with the panel. Only for the tests. */
    startWithMore: Boolean = false,
    onApp: (AppSettings) -> Unit = {},
    /** A long press on the picture. The position is a fraction. */
    onLock: (Offset) -> Unit = {},
    onSnapshot: () -> Unit = {},
    moon: MoonStep = MoonStep.FIND,
    onTip: (Boolean) -> Unit = {},
    onTipOption: (TipOption) -> Unit = {},
    onAskNext: () -> Unit = {},
    onSkip: () -> Unit = {},
    onFriend: () -> Unit = {},
    onPlace: (Boolean) -> Unit = {},
    onAutoPhoto: (Boolean) -> Unit = {},
    onScan: (ScanAction) -> Unit = {},
    onMode: (CameraMode) -> Unit = {},
    onShot: (Shot) -> Unit = {},
    onSettings: (CameraSettings) -> Unit = {},
    onIdea: () -> Unit = {},
    onIdeaClose: () -> Unit = {},
    onSuggestions: (Boolean) -> Unit = {},
    /** The position is a fraction (0 to 1) of the live picture. */
    onFocus: (Offset) -> Unit = {},
    onClose: () -> Unit = {},
    onSwitch: () -> Unit = {},
    onShutter: () -> Unit = {},
    /** True when a long press starts. False when the finger goes up. */
    onHold: (Boolean) -> Unit = {},
    onPause: () -> Unit = {},
    onCode: (String) -> Unit = {},
    onLastPhoto: () -> Unit = {},
    viewfinder: @Composable (Modifier) -> Unit,
) {
    val glass = rememberHazeState()
    var control by remember { mutableStateOf(ProControl.ISO) }
    var more by remember(mode) { mutableStateOf(startWithMore) }
    BackHandler(enabled = more) { more = false }
    val photoShape = when (mode) {
        CameraMode.VIDEO -> PhotoShape.TALL
        CameraMode.PHOTO, CameraMode.GUIDED -> settings.shape
        else -> PhotoShape.USUAL
    }
    // The guide needs the feet in view, so its tall picture stays above the controls.
    val tall = photoShape == PhotoShape.TALL && mode != CameraMode.GUIDED

    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        // The preview keeps the shape of the photo. The user sees exactly what the camera takes.
        // The usual shape becomes smaller on a short screen, so that all controls always have space.
        // The tall shape goes behind the controls.
        // The change of the shape is a movement, not a jump. The camera does not start again.
        val usual = minOf(maxWidth * 4 / 3, maxHeight - 254.dp)
        val high = when {
            tall -> minOf(maxWidth * 16 / 9, maxHeight)
            photoShape == PhotoShape.SQUARE -> usual * 3 / 4
            else -> usual
        }
        val previewHeight by animateDpAsState(high, tween(260), label = "height")
        val previewWidth by animateDpAsState(high * photoShape.ratio, tween(260), label = "width")
        val previewTop by animateDpAsState(if (tall) 0.dp else 56.dp + (usual - high) / 2, tween(260), label = "top")
        val shape = Modifier.fillMaxWidth().height(usual)
        Box(Modifier.align(Alignment.TopCenter).offset(y = previewTop).size(previewWidth, previewHeight).clip(PanelShape)) {
            viewfinder(Modifier.fillMaxSize().hazeSource(glass))
            TouchLayer(settings, limits, onSettings, onFocus, onLock, onFlip = { if (canSwitch) onSwitch() })
            if (bars != null) Sweep()
            if (settings.grid && mode != CameraMode.GUIDED) Grid()
            if (app.level && tilt != null && mode != CameraMode.GUIDED) LevelLine(tilt)
            if (tall) {
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.5f), 0.14f to Color.Transparent,
                            0.7f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.6f),
                        ),
                    ),
                )
            }
            if (mode == CameraMode.GUIDED && busy == null && problem == null && state.holdProgress > 0f) HoldFrame(state.holdProgress)
            // The marks use the full 3:4 picture that the app checks. The other shapes show only a part of it.
            val full = if (previewWidth * 4 < previewHeight * 3) previewHeight else previewWidth * 4 / 3
            Box(Modifier.align(Alignment.Center).requiredSize(full * 3 / 4, full)) {
                if (mode == CameraMode.GUIDED && countdown == 0 && place == null && scan == null && !sideways && app.stencil && problem == null && busy == null) {
                    // During an instruction there is only the outline, or the frame. It becomes green when the pose is ready.
                    val shown = if (state.instruct) Cue.FIND_FACE else state.cue
                    val drawing = remember(shot.spec, reading, shown) { stencil(shot.spec, reading, shown) }
                    if (guide != null) PoseOutline(guide.outline, mirror = reading?.around?.mirror == true, quiet = !state.instruct && !drawing.ready, ready = drawing.ready, Modifier.fillMaxSize())
                    if (outline != null) PoseOutline(outline, mirror = reading?.around?.mirror == true, ready = drawing.ready, Modifier.fillMaxSize())
                    // The outline shows the place. A frame around it is too much.
                    StencilView(if (guide == null && outline == null) drawing else drawing.copy(marks = drawing.marks.filter { it !is Mark.Corners }), Modifier.fillMaxSize())
                }
                if (mode == CameraMode.MOON && busy == null && (moon == MoonStep.FIND || moon == MoonStep.CENTER)) StencilView(MoonPlace, Modifier.fillMaxSize())
                if (mark != null && scan == null && busy == null) LightMark(mark)
            }
        }
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (recording != null) {
                RecordingTime(recording, language)
            } else {
                TopTools(mode, settings, limits, suggestions, canScan, scan != null || place != null, language, more, { more = !more }, onSettings, onSuggestions, { if (canScan) onScan(ScanAction.START) else onPlace(it) }, onClose)
            }
            Box(if (tall) Modifier.weight(1f).fillMaxWidth() else shape) {
                if ((reference != null || guide != null) && scan == null) Example(reference, guide, language, Modifier.align(Alignment.TopEnd).padding(12.dp))
                if (dark && scan == null && busy == null && idea == null && (mode == CameraMode.PHOTO || mode == CameraMode.GUIDED)) {
                    NightChip(settings.night && settings.flash != Flash.ON, language, glass, Modifier.align(Alignment.TopStart).padding(12.dp)) {
                        onSettings(settings.copy(night = it, flash = if (it && settings.flash == Flash.ON) Flash.OFF else settings.flash))
                    }
                }
                // The example picture is in the corner on the right.
                val lockPlace = if (guide != null || reference != null) Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 68.dp) else Modifier.align(Alignment.TopEnd).padding(12.dp)
                if (settings.locked && scan == null && busy == null) LockChip(language, glass, lockPlace)
                if (scan == null && busy == null && idea == null && countdown == 0 && recording == null && !more && (mode == CameraMode.PHOTO || mode == CameraMode.GUIDED)) {
                    val below = if (dark || (settings.locked && (guide != null || reference != null))) 68.dp else 12.dp
                    TuneSign(bars, allGood, tuned, language, glass, Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = below, end = if (guide != null || reference != null) 102.dp else 12.dp), startWithTuned, onUndo)
                }
                if (idea != null && scan == null) {
                    QuickIdea(idea, language, glass, onIdea, onIdeaClose, { onSuggestions(false) }, if (reference != null) 108 else 12)
                }
                if (countdown > 0) Countdown(countdown, settings.timer, Modifier.align(Alignment.Center))
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp),
                    Arrangement.spacedBy(10.dp),
                    Alignment.CenterHorizontally,
                ) {
                    if (more && recording == null) {
                        MorePanel(mode, settings, limits, app, language, glass, onSettings, onApp, onFriend, onIdea.takeIf { suggestions }) { more = false }
                        return@Column
                    }
                    if (code != null) CodeCard(code, language, glass) { onCode(code) }
                    if (tip != null && busy == null && scan == null) TipCard(tip, tipDone, app.tips, language, glass, onTip, onTipOption, onAskNext) { onApp(app.copy(tips = it)) }
                    if (mode != CameraMode.GUIDED && scan == null) ZoomRow(settings, limits, glass, onSettings)
                    when {
                        problem != null -> MessagePanel(problem, glass)
                        busy != null -> AgentBusyPanel(busy, glass)
                        scan is ScanView.Looking -> LookPanel(scan, language, glass, onScan)
                        scan is ScanView.Turning -> TurnPanel(scan, language, glass, onScan)
                        place != null -> PlacePanel(place, bestPlace, language, glass) { onPlace(false) }
                        mode == CameraMode.GUIDED && guide != null -> StepPanel(guide, state, cueText ?: state.cue.text(language, friend), language, glass, onNext)
                        mode == CameraMode.GUIDED -> CuePanel(state.cue, cueText ?: state.cue.text(language, friend), shot.spec, language, glass, onSkip)
                        mode == CameraMode.MOON -> MessagePanel(
                            when (moon) {
                                MoonStep.FIND -> language.pick("Point the phone at the moon.", "फ़ोन चाँद की तरफ़ कीजिए।")
                                MoonStep.CENTER -> language.pick("Put the moon in the middle.", "चाँद को बीच में लाइए।")
                                MoonStep.ADJUST -> language.pick("Setting the zoom and the light…", "ज़ूम और रोशनी सेट हो रही है…")
                                MoonStep.STEADY -> language.pick("Rest the phone on a wall. Then use the 3 s timer.", "फ़ोन दीवार पर टिकाइए। फिर 3 सेकंड का टाइमर।")
                                MoonStep.READY -> language.pick("Ready. The app takes 20 photos and joins the best.", "तैयार। ऐप 20 फ़ोटो लेकर सबसे अच्छी जोड़ेगा।")
                            },
                            glass,
                        )
                        mode == CameraMode.PRO -> ProPanel(control, settings, limits, language, glass, onSettings)
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(64.dp), Alignment.Center) {
                when (mode) {
                    CameraMode.GUIDED -> if (guide != null) StepRow(state.step ?: GuideStep.PLACE, state.cue == Cue.HOLD && !state.instruct && state.step != null, language, onStep) else ShotRow(shot, shots, language, onShot)
                    CameraMode.PRO -> ProRow(control, settings, limits, language) { control = it }
                    // The moon needs less light than the camera selects. Phones with manual control do this alone.
                    CameraMode.MOON -> if (!limits.manual) ExposureSlider(settings, limits, language, onSettings)
                    CameraMode.PHOTO, CameraMode.VIDEO -> ExposureSlider(settings, limits, language, onSettings)
                }
            }
            ShutterRow(
                mode, shot.spec.subject.takesItself, state.holdProgress, recording, language, lastPhoto, canSwitch, autoPhoto, onAutoPhoto,
                settings.timer, countdown > 0, { onSettings(settings.copy(timer = it)) },
                if (tall) Modifier.height(112.dp) else Modifier.weight(1f), onShutter, onHold, onPause, onSwitch, onLastPhoto, onSnapshot,
            )
            Box(Modifier.height(52.dp)) {
                if (recording == null) {
                    ModeRow(CameraMode.entries.filter { suggestions || it != CameraMode.GUIDED || it == mode }, mode, language, onMode)
                }
            }
        }
        if (scan is ScanView.Ready) PlanScreen(scan.plan, language, canPose, occasion, onPose, onScan)
    }
}

@Composable
private fun RecordingTime(recording: RecordingState, language: Language) {
    Row(Modifier.height(56.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Row(
            Modifier.background(if (recording.paused) Color.Black.copy(alpha = 0.6f) else Red, CircleShape).padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            val time = String.format(Locale.US, "%d:%02d", recording.seconds / 60, recording.seconds % 60)
            Text(if (recording.paused) language.pick("Paused $time", "रुका है $time") else time, style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
    }
}

private val Red = Color(0xFFE5383B)

/** Shows where the code goes before the user opens it. */
@Composable
private fun CodeCard(code: String, language: Language, glass: HazeState, onOpen: () -> Unit) {
    val kind = codeKind(code)
    Row(
        Modifier.fillMaxWidth().glass(glass, RoundedCornerShape(18.dp), dark = true).clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Icon(painterResource(Lucide.drawable.lucide_ic_qr_code), null, Modifier.size(24.dp), MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(
                when (kind) {
                    CodeKind.LINK -> language.pick("Open the link", "लिंक खोलें")
                    CodeKind.PAYMENT -> language.pick("Pay with UPI", "UPI से भुगतान करें")
                    CodeKind.TEXT -> language.pick("Copy the text", "टेक्स्ट कॉपी करें")
                },
                style = MaterialTheme.typography.labelLarge, color = Color.White,
            )
            Text(codeLabel(code), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(painterResource(Lucide.drawable.lucide_ic_chevron_right), null, Modifier.size(20.dp), Color.White)
    }
}

@Composable
private fun TopTools(
    mode: CameraMode,
    settings: CameraSettings,
    limits: CameraLimits,
    suggestions: Boolean,
    canScan: Boolean,
    placing: Boolean,
    language: Language,
    more: Boolean,
    onMore: () -> Unit,
    onSettings: (CameraSettings) -> Unit,
    onSuggestions: (Boolean) -> Unit,
    onPlace: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        ToolButton(Lucide.drawable.lucide_ic_x, language.pick("Close", "बंद करें"), onClick = onClose)
        if ((if (mode == CameraMode.VIDEO) limits.hasFlash else limits.anyFlash) && mode != CameraMode.PRO && mode != CameraMode.MOON) {
            // A video light is only on or off.
            val next = when (settings.flash) {
                Flash.OFF -> if (mode == CameraMode.VIDEO) Flash.ON else Flash.AUTO
                Flash.AUTO -> Flash.ON
                Flash.ON -> Flash.OFF
            }
            ToolButton(
                if (settings.flash == Flash.OFF) Lucide.drawable.lucide_ic_zap_off else Lucide.drawable.lucide_ic_zap,
                when (settings.flash) {
                    Flash.OFF -> language.pick("Flash is off", "फ़्लैश बंद है")
                    Flash.AUTO -> language.pick("Flash is automatic", "फ़्लैश ऑटो है")
                    Flash.ON -> language.pick("Flash is on", "फ़्लैश चालू है")
                },
                active = settings.flash != Flash.OFF,
                badge = if (settings.flash == Flash.AUTO) language.pick("Auto", "ऑटो") else null,
            ) { onSettings(settings.copy(flash = next)) }
        }
        if (mode == CameraMode.PHOTO || mode == CameraMode.GUIDED) ShapeButton(settings.shape, language) { onSettings(settings.copy(shape = settings.shape.next())) }
        // In Guided mode the timer is next to the shutter, because the top row is full.
        if (mode != CameraMode.GUIDED) TimerButton(settings.timer, language) { onSettings(settings.copy(timer = it)) }
        // Guided mode has a frame for the person in place of the grid.
        if (mode == CameraMode.PRO || mode == CameraMode.MOON) {
            ToolButton(
                Lucide.drawable.lucide_ic_grid_3x3,
                if (settings.grid) language.pick("Hide the grid", "ग्रिड हटाएँ") else language.pick("Show the grid", "ग्रिड दिखाएँ"),
                active = settings.grid,
            ) { onSettings(settings.copy(grid = !settings.grid)) }
        }
        if (mode == CameraMode.PRO && limits.raw) {
            ToolButton(
                Lucide.drawable.lucide_ic_file_image,
                if (settings.raw) language.pick("Save only JPEG", "सिर्फ़ JPEG सेव करें") else language.pick("Save RAW too", "RAW भी सेव करें"),
                active = settings.raw, badge = if (settings.raw) "RAW" else null,
            ) { onSettings(settings.copy(raw = !settings.raw)) }
        }
        if (mode == CameraMode.VIDEO) {
            ToolButton(
                if (settings.mic) Lucide.drawable.lucide_ic_mic else Lucide.drawable.lucide_ic_mic_off,
                if (settings.mic) language.pick("Record without sound", "बिना आवाज़ के रिकॉर्ड करें") else language.pick("Record with sound", "आवाज़ के साथ रिकॉर्ड करें"),
            ) { onSettings(settings.copy(mic = !settings.mic)) }
        }
        if (suggestions && (mode == CameraMode.GUIDED || (mode == CameraMode.PHOTO && canScan))) {
            ToolButton(Lucide.drawable.lucide_ic_scan_eye, language.pick("Scan this place", "यह जगह स्कैन करें"), active = placing) { onPlace(!placing) }
        }
        if (mode == CameraMode.GUIDED) {
            ToolButton(
                if (settings.voice) Lucide.drawable.lucide_ic_volume_2 else Lucide.drawable.lucide_ic_volume_x,
                if (settings.voice) language.pick("Turn the voice off", "आवाज़ बंद करें") else language.pick("Turn the voice on", "आवाज़ चालू करें"),
            ) { onSettings(settings.copy(voice = !settings.voice)) }
        }
        if (mode == CameraMode.PHOTO || mode == CameraMode.VIDEO || mode == CameraMode.GUIDED) {
            ToolButton(Lucide.drawable.lucide_ic_sliders_horizontal, language.pick("More settings", "और सेटिंग"), active = more, onClick = onMore)
        }
        if (mode == CameraMode.PHOTO && !suggestions) {
            ToolButton(Lucide.drawable.lucide_ic_lightbulb_off, language.pick("Turn suggestions on", "सुझाव चालू करें")) { onSuggestions(true) }
        }
    }
}

/** Tap to focus. Pinch to zoom. Tap two times to change the camera, also during a video. The buttons on the screen do the same, so no gesture is necessary. */
@Composable
private fun BoxScope.TouchLayer(
    settings: CameraSettings,
    limits: CameraLimits,
    onSettings: (CameraSettings) -> Unit,
    onFocus: (Offset) -> Unit,
    onLock: (Offset) -> Unit,
    onFlip: () -> Unit,
) {
    val lock by rememberUpdatedState(onLock)
    val flip by rememberUpdatedState(onFlip)
    val current by rememberUpdatedState(settings)
    val change by rememberUpdatedState(onSettings)
    val focus by rememberUpdatedState(onFocus)
    var spot by remember { mutableStateOf<Offset?>(null) }
    LaunchedEffect(spot) {
        if (spot != null) {
            delay(1_200)
            spot = null
        }
    }
    Box(
        Modifier.matchParentSize()
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { flip() }, onLongPress = {
                    spot = it
                    lock(Offset(it.x / size.width, it.y / size.height))
                }) {
                    spot = it
                    focus(Offset(it.x / size.width, it.y / size.height))
                }
            }
            .pointerInput(limits.zoom) {
                detectTransformGestures { _, _, scale, _ ->
                    if (scale != 1f) change(current.copy(zoom = (current.zoom * scale).coerceIn(limits.zoom)))
                }
            },
    )
    spot?.let {
        Box(
            Modifier.offset { IntOffset(it.x.roundToInt() - 32.dp.roundToPx(), it.y.roundToInt() - 32.dp.roundToPx()) }
                .size(64.dp).border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp)),
        )
    }
}

@Composable
private fun Grid() {
    Canvas(Modifier.fillMaxSize()) {
        val line = Color.White.copy(alpha = 0.4f)
        for (part in 1..2) {
            val x = size.width * part / 3
            val y = size.height * part / 3
            drawLine(line, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
            drawLine(line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        }
    }
}

/** A suggestion for this moment. A tap shows the next one. */
@Composable
private fun BoxScope.QuickIdea(idea: Idea, language: Language, glass: HazeState, onNext: () -> Unit, onClose: () -> Unit, onOff: () -> Unit, end: Int) {
    Column(
        Modifier.align(Alignment.TopStart).fillMaxWidth().padding(start = 12.dp, top = 12.dp, end = end.dp)
            .glass(glass, RoundedCornerShape(18.dp), dark = true),
    ) {
        Row(Modifier.padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(Lucide.drawable.lucide_ic_lightbulb), null, Modifier.size(20.dp), MaterialTheme.colorScheme.primary)
            Text(idea.quick.of(language), Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.labelLarge, color = Color.White)
            ToolButton(Lucide.drawable.lucide_ic_x, language.pick("Hide the idea", "आइडिया हटाएँ"), onClick = onClose)
        }
        Row(Modifier.padding(start = 2.dp)) {
            TextButton(onNext) { Text(language.pick("Another idea", "दूसरा आइडिया"), style = MaterialTheme.typography.labelMedium) }
            TextButton(onOff) {
                Text(language.pick("Turn suggestions off", "सुझाव बंद करें"), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
            }
        }
    }
}

@Composable
private fun CuePanel(cue: Cue, words: String, spec: ShotSpec, language: Language, glass: HazeState, onSkip: () -> Unit) {
    // The feet and the hands are near the bottom. A low panel does not hide them.
    val small = spec.fullBody || spec.pose != null
    Column(Modifier.fillMaxWidth().glass(glass, dark = true).padding(if (small) 8.dp else 14.dp), Arrangement.spacedBy(10.dp)) {
        Row(Modifier.heightIn(min = if (small) 40.dp else 0.dp), verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(
                words, Modifier.weight(1f),
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "cue",
            ) { text ->
                Text(
                    text, Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                    style = if (small && cue.advice) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall, color = Color.White, textAlign = TextAlign.Center,
                )
            }
            if (small && cue.advice) TextButton(onSkip) { Text(language.pick("Skip", "छोड़ें"), style = MaterialTheme.typography.labelLarge) }
        }
        if (!small) Checklist(cue, spec.subject, language)
        if (cue.advice && !small) {
            TextButton(onSkip, Modifier.align(Alignment.CenterHorizontally)) {
                Text(language.pick("Skip this", "इसे छोड़ें"), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** The photo to copy, small in the corner. A tap makes it large, and small again. */
@Composable
private fun Example(reference: File?, guide: PoseGuide?, language: Language, modifier: Modifier) {
    var large by remember { mutableStateOf(false) }
    val width by animateDpAsState(if (large) 210.dp else 84.dp, label = "example")
    val name = language.pick("The photo to copy", "जिस फ़ोटो जैसा पोज़ चाहिए")
    val shape = RoundedCornerShape(14.dp)
    val frame = modifier.width(width).aspectRatio(0.75f).clip(shape).border(2.dp, Color.White, shape)
        .clickable(onClickLabel = if (large) language.pick("Make it small", "छोटा कीजिए") else language.pick("Make it large", "बड़ा कीजिए"), role = Role.Button) { large = !large }
    if (guide != null) Image(painterResource(guide.example), name, frame, contentScale = ContentScale.Crop)
    else if (reference != null) Photo(reference, name, 4, ContentScale.Crop, frame)
}

/** The instruction of this step, or one correction with the instruction below it. */
@Composable
private fun StepPanel(guide: PoseGuide, state: DirectorState, correction: String, language: Language, glass: HazeState, onNext: () -> Unit) {
    val step = state.step ?: GuideStep.PLACE
    val instruction = guide.words(step).of(language)
    val starting = state.step == null || state.instruct
    val fixing = !starting && state.cue != Cue.HOLD
    Row(
        Modifier.fillMaxWidth().glass(glass, dark = true).padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp).heightIn(min = 48.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Icon(painterResource(step.icon), null, Modifier.size(24.dp), MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            AnimatedContent(if (starting) instruction else correction, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "step") { text ->
                Text(text, Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.titleMedium, color = Color.White)
            }
            if (fixing) Text(instruction, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (step != GuideStep.FACE || (fixing && state.cue.advice)) {
            TextButton(onNext) { Text(language.pick("Next", "आगे"), style = MaterialTheme.typography.labelLarge) }
        } else {
            Box(Modifier.width(10.dp))
        }
    }
}

/** Light runs around the picture while the user holds the pose. The photo comes when it closes. */
@Composable
private fun HoldFrame(progress: Float) = Canvas(Modifier.fillMaxSize()) {
    val width = 5.dp.toPx()
    val round = 24.dp.toPx() - width / 2
    val edge = Path().apply { addRoundRect(RoundRect(width / 2, width / 2, size.width - width / 2, size.height - width / 2, CornerRadius(round))) }
    val part = Path()
    PathMeasure().apply {
        setPath(edge, true)
        getSegment(0f, length * progress.coerceIn(0f, 1f), part, true)
    }
    drawPath(part, Ready.copy(alpha = 0.35f), style = Stroke(width * 3, cap = StrokeCap.Round))
    drawPath(part, Ready, style = Stroke(width, cap = StrokeCap.Round))
}

/** The four steps. A tap goes to a step again. */
@Composable
private fun StepRow(step: GuideStep, ready: Boolean, language: Language, onStep: (GuideStep) -> Unit) {
    // A small tap in the hand for each step that is done. The user looks at the pose, not at the row.
    val haptics = LocalHapticFeedback.current
    val finished = if (ready) GuideStep.entries.size else step.ordinal
    val before = remember { intArrayOf(finished) }
    LaunchedEffect(finished) {
        if (finished > before[0]) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        before[0] = finished
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        GuideStep.entries.forEach { item ->
            val state = if (item < step || ready) CheckState.DONE else if (item == step) CheckState.ACTIVE else CheckState.WAITING
            Box(
                Modifier.weight(1f).height(48.dp).clip(CircleShape).selectable(item == step, role = Role.Tab) { onStep(item) }, Alignment.Center,
            ) { CheckItem(item.title.of(language), state, Lucide.drawable.lucide_ic_check) }
        }
    }
}

/** Reusable calm concentric optical arcs used in both the busy indicator and the room scan ring. */
@Composable
internal fun AgentArcs(modifier: Modifier = Modifier, accent: Color = MaterialTheme.colorScheme.primary, showDot: Boolean = true) {
    val reducedMotion = !android.animation.ValueAnimator.areAnimatorsEnabled()
    val outerAngle: Float
    val innerAngle: Float
    val dotScale: Float
    if (reducedMotion) {
        outerAngle = 35f
        innerAngle = 215f
        dotScale = 1f
    } else {
        val pulse = rememberInfiniteTransition(label = "agentArcs")
        outerAngle = pulse.animateFloat(0f, 360f, infiniteRepeatable(tween(2_200, easing = LinearEasing)), label = "outer").value
        innerAngle = pulse.animateFloat(360f, 0f, infiniteRepeatable(tween(1_500, easing = LinearEasing)), label = "inner").value
        dotScale = pulse.animateFloat(0.65f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "dot").value
    }
    Canvas(modifier) {
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawArc(accent.copy(alpha = 0.25f), 0f, 360f, false, style = stroke)
        drawArc(accent, outerAngle, 110f, false, style = stroke)
        drawArc(
            Color.White.copy(alpha = 0.7f),
            innerAngle,
            75f,
            false,
            topLeft = Offset(5.dp.toPx(), 5.dp.toPx()),
            size = androidx.compose.ui.geometry.Size(size.width - 10.dp.toPx(), size.height - 10.dp.toPx()),
            style = stroke,
        )
        if (showDot) drawCircle(accent.copy(alpha = 0.85f), radius = 2.6.dp.toPx() * dotScale)
    }
}

/** A calm, optical-instrument loading card for multi-step camera work (stacking, scanning, best-shot picking). */
@Composable
private fun AgentBusyPanel(text: String, glass: HazeState) {
    val accent = MaterialTheme.colorScheme.primary
    val reducedMotion = !android.animation.ValueAnimator.areAnimatorsEnabled()
    val dotPhase = if (reducedMotion) 0f else rememberInfiniteTransition(label = "busyDots")
        .animateFloat(0f, 3f, infiniteRepeatable(tween(1_200, easing = LinearEasing)), label = "dots").value
    Row(
        Modifier.fillMaxWidth().glass(glass, RoundedCornerShape(18.dp), dark = true)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        Arrangement.spacedBy(14.dp),
        Alignment.CenterVertically,
    ) {
        AgentArcs(Modifier.size(28.dp), accent = accent)
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = Color.White)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(3) { index ->
                val active = dotPhase.toInt() % 3 == index
                Box(Modifier.size(5.dp).clip(CircleShape).background(if (active) accent else Color.White.copy(alpha = 0.28f)))
            }
        }
    }
}

/** One change that the app offers, or already made. The user always has the last word. */
@Composable
private fun TipCard(
    tip: Tip,
    done: Boolean,
    tipMode: TipMode,
    language: Language,
    glass: HazeState,
    onAnswer: (Boolean) -> Unit,
    onOption: (TipOption) -> Unit,
    onAskNext: () -> Unit,
    onTipMode: (TipMode) -> Unit,
) {
    val words: @Composable (Modifier) -> Unit = { modifier ->
        Row(modifier, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Icon(
                painterResource(if (done) Lucide.drawable.lucide_ic_circle_check else Lucide.drawable.lucide_ic_sparkles), null,
                Modifier.size(20.dp), MaterialTheme.colorScheme.primary,
            )
            Column {
                Text(tip.title.of(language), style = MaterialTheme.typography.labelLarge, color = Color.White)
                Text(tip.reason.of(language), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
            }
        }
    }
    val answers: @Composable () -> Unit = {
        if (tip.apply == null) {
            // Only the user can do this one, so the app cannot offer to do it.
            TextButton({ onAnswer(true) }) { Text(language.pick("OK", "ठीक है"), style = MaterialTheme.typography.labelLarge) }
        } else if (done) {
            // "Ask next" keeps the current setting and switches to Ask mode; "Undo" reverts and suppresses this tip.
            TextButton(onAskNext) {
                Text(language.pick("Ask next", "अगली बार पूछें"), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.82f))
            }
            TextButton({ onAnswer(false) }) { Text(language.pick("Undo", "वापस करें"), style = MaterialTheme.typography.labelLarge) }
        } else {
            if (tipMode == TipMode.ASK) {
                // Seamless upgrade: accept this change and turn on Auto for future safe fixes.
                TextButton({
                    onTipMode(TipMode.AUTO)
                    onAnswer(true)
                }) {
                    Text(language.pick("Auto", "ऑटो"), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
                }
            }
            ToolButton(Lucide.drawable.lucide_ic_x, language.pick("Not now", "अभी नहीं")) { onAnswer(false) }
            Box(
                Modifier.height(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)
                    .clickable(role = Role.Button) { onAnswer(true) }.padding(horizontal = 20.dp),
                Alignment.Center,
            ) { Text(language.pick("Use", "लगाएँ"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary) }
        }
    }
    val extraOptions: @Composable (Modifier) -> Unit = { modifier ->
        if (!done && tip.options.isNotEmpty()) {
            Row(
                modifier.horizontalScroll(rememberScrollState()),
                Arrangement.spacedBy(8.dp),
            ) {
                tip.options.forEach { option ->
                    Box(
                        Modifier.height(34.dp).clip(CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                            .clickable(role = Role.Button) { onOption(option) }
                            .padding(horizontal = 12.dp),
                        Alignment.Center,
                    ) {
                        Text(option.label.of(language), style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
            }
        }
    }
    BoxWithConstraints(
        Modifier.fillMaxWidth().glass(glass, RoundedCornerShape(18.dp), dark = true).semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        val narrow = maxWidth < 330.dp
        Column {
            // On a narrow phone the buttons go below the words. The card then stays low and does not hide the face.
            if (narrow) {
                Column(Modifier.padding(start = 14.dp, top = 10.dp, end = 6.dp, bottom = 6.dp)) {
                    words(Modifier.fillMaxWidth())
                    // The choices are in the same row as the buttons, so that the card stays low.
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { extraOptions(Modifier) }
                        answers()
                    }
                }
            } else {
                Row(Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 6.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                    words(Modifier.weight(1f))
                    answers()
                }
            }
            if (!narrow) extraOptions(Modifier.fillMaxWidth().padding(start = 14.dp, end = 12.dp, bottom = 10.dp))
        }
    }
}

/** A ring around the light that the user must remove. */
@Composable
private fun LightMark(spot: Offset) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxSize()) {
        val center = Offset(spot.x.coerceIn(0.06f, 0.94f) * size.width, spot.y.coerceIn(0.06f, 0.94f) * size.height)
        drawCircle(Color.Black.copy(alpha = 0.45f), 34.dp.toPx(), center, style = Stroke(6.dp.toPx()))
        drawCircle(color, 34.dp.toPx(), center, style = Stroke(3.dp.toPx()))
    }
}

private val MoonPlace = Stencil(marks = listOf(Mark.Ring(FRAME_WIDTH / 2, 0.42f, 0.2f, 0.2f, Tone.GUIDE)))

/** Shows the shape of the photo. Each tap selects the next one. */
@Composable
private fun ShapeButton(shape: PhotoShape, language: Language, onClick: () -> Unit) {
    val label = language.pick("Photo shape: ${shape.title}", "फ़ोटो का आकार: ${shape.title}")
    Box(
        Modifier.size(56.dp, 48.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = language.pick("Change the shape", "आकार बदलें"), onClick = onClick)
            .semantics { contentDescription = label },
        Alignment.Center,
    ) {
        Text(
            shape.title,
            Modifier.clearAndSetSemantics {}.border(1.5.dp, Color.White, RoundedCornerShape(7.dp)).padding(horizontal = 6.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1,
        )
    }
}

/** Night mode turns on alone. A tap turns it off, and on again. */
@Composable
private fun NightChip(on: Boolean, language: Language, glass: HazeState, modifier: Modifier, onNight: (Boolean) -> Unit) {
    val color = if (on) MaterialTheme.colorScheme.primary else Color.White
    Row(
        modifier.height(48.dp).glass(glass, CircleShape, dark = true).toggleable(on, role = Role.Switch, onValueChange = onNight).padding(horizontal = 16.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
    ) {
        Icon(painterResource(Lucide.drawable.lucide_ic_moon), null, Modifier.size(18.dp), color)
        Text(
            if (on) language.pick("Night mode is on", "नाइट मोड चालू है") else language.pick("Night mode is off", "नाइट मोड बंद है"),
            style = MaterialTheme.typography.labelMedium, color = color,
        )
    }
}

/** The user turns slowly. The number shows how good each place is. */
@Composable
private fun PlacePanel(place: PlaceScore, best: Int, language: Language, glass: HazeState, onDone: () -> Unit) {
    Column(Modifier.fillMaxWidth().glass(glass, dark = true).padding(16.dp), Arrangement.spacedBy(10.dp)) {
        Text(language.pick("Turn slowly. Find the highest number.", "धीरे-धीरे घूमिए। सबसे बड़ा नंबर ढूँढिए।"), style = MaterialTheme.typography.bodyMedium, color = Color.White)
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${place.score}", style = MaterialTheme.typography.displaySmall, color = if (place.score >= best - 5) Ready else Color.White)
            Column(Modifier.weight(1f)) {
                Text(place.tip.of(language), style = MaterialTheme.typography.labelLarge, color = Color.White)
                Text(language.pick("Best so far: $best", "अब तक सबसे अच्छा: $best"), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
            }
        }
        PrimaryButton(language.pick("Take the photo here", "यहीं फ़ोटो लें"), Modifier.fillMaxWidth(), Lucide.drawable.lucide_ic_check, onClick = onDone)
    }
}

@Composable
private fun MessagePanel(text: String, glass: HazeState) {
    Text(
        text,
        Modifier.fillMaxWidth().glass(glass, RoundedCornerShape(18.dp), dark = true).padding(14.dp).semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyMedium, color = Color.White, textAlign = TextAlign.Center,
    )
}

@Composable
private fun Checklist(cue: Cue, subject: Subject, language: Language) {
    // Food does not pose, and a child does not wait for a pose.
    val stages = when (subject) {
        Subject.PERSON, Subject.COUPLE, Subject.GROUP -> Stage.entries
        Subject.CHILD -> listOf(Stage.LIGHT, Stage.POSITION, Stage.EXPRESSION)
        else -> listOf(Stage.LIGHT, Stage.POSITION)
    }
    val current = when (cue) {
        Cue.FIND_FACE, Cue.ONE_PERSON, Cue.FIND_PEOPLE, Cue.FIND_THING -> -1 // The checks start when one person is in the frame.
        else -> cue.stage?.ordinal ?: Stage.entries.size
    }
    Row(Modifier.fillMaxWidth()) {
        stages.forEach { stage ->
            CheckItem(
                text = when (stage) {
                    Stage.LIGHT -> language.pick("Light", "रोशनी")
                    Stage.POSITION -> language.pick("Position", "जगह")
                    Stage.POSE -> language.pick("Pose", "पोज़")
                    Stage.EXPRESSION -> language.pick("Look", "भाव")
                },
                state = when {
                    stage.ordinal < current -> CheckState.DONE
                    stage.ordinal == current -> CheckState.ACTIVE
                    else -> CheckState.WAITING
                },
                doneIcon = Lucide.drawable.lucide_ic_check,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private fun zoomText(value: Float) =
    if (value % 1f == 0f) "${value.toInt()}×" else String.format(Locale.US, "%.1f×", value)

@Composable
private fun ZoomRow(settings: CameraSettings, limits: CameraLimits, glass: HazeState, onSettings: (CameraSettings) -> Unit) {
    val stops = (listOf(limits.zoom.start.takeIf { it < 1f }) + listOf(1f, 2f, 5f, 10f)).filterNotNull().filter { it in limits.zoom }
    if (stops.size < 2) return
    val nearest = stops.lastOrNull { it <= settings.zoom + 0.01f } ?: stops.first()
    Row(Modifier.glass(glass, CircleShape, dark = true)) {
        stops.forEach { stop ->
            val selected = stop == nearest
            Box(Modifier.size(48.dp).selectable(selected, role = Role.RadioButton) { onSettings(settings.copy(zoom = stop)) }, Alignment.Center) {
                Text(
                    if (selected) zoomText(settings.zoom) else zoomText(stop),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) MaterialTheme.colorScheme.primary else Color.White,
                )
            }
        }
    }
}

/** For example "+1.3". Zero is the usual brightness of the camera. */
internal fun exposureText(exposure: Int, step: Float, language: Language): String =
    if (exposure == 0) language.pick("Normal", "सामान्य") else String.format(java.util.Locale.US, "%+.1f", exposure * step)

@Composable
private fun ExposureSlider(settings: CameraSettings, limits: CameraLimits, language: Language, onSettings: (CameraSettings) -> Unit) {
    if (limits.exposure.isEmpty() || limits.exposure.first == limits.exposure.last) return
    val label = language.pick("Brightness", "रोशनी")
    Row(Modifier.padding(horizontal = 28.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        // The name and the value are always visible, so that the user knows what the bar does.
        Column(Modifier.width(76.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(Lucide.drawable.lucide_ic_sun_medium), null, Modifier.size(14.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                Text(exposureText(settings.exposure, limits.exposureStep, language), style = MaterialTheme.typography.labelMedium, color = if (settings.exposure == 0) Color.White else MaterialTheme.colorScheme.primary, maxLines = 1)
            }
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        StudioSlider(settings.exposure.toFloat(), label, limits.exposure.first.toFloat()..limits.exposure.last.toFloat(), Modifier.weight(1f)) {
            onSettings(settings.copy(exposure = it.roundToInt()))
        }
    }
}

@Composable
private fun ShotRow(shot: Shot, shots: List<Shot>, language: Language, onShot: (Shot) -> Unit) {
    // The selected type is always visible, with the one before it.
    val place = (shots.indexOfFirst { it.id == shot.id } - 1).coerceAtLeast(0)
    val row = rememberLazyListState(place)
    LaunchedEffect(place) { row.animateScrollToItem(place) }
    LazyRow(state = row, contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(shots) { item ->
            val selected = item.id == shot.id
            Row(
                Modifier.height(52.dp).clip(CircleShape)
                    .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                    .selectable(selected, role = Role.RadioButton) { onShot(item) }.padding(start = 6.dp, end = 16.dp),
                Arrangement.spacedBy(8.dp),
                Alignment.CenterVertically,
            ) {
                val picture = item.example
                if (picture != null) {
                    Image(painterResource(picture), null, Modifier.size(40.dp).clip(CircleShape), FaceCrop, ContentScale.Crop)
                } else {
                    Box(Modifier.size(2.dp, 40.dp))
                }
                Text(
                    item.title.of(language), style = MaterialTheme.typography.labelMedium,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun ProRow(control: ProControl, settings: CameraSettings, limits: CameraLimits, language: Language, onControl: (ProControl) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), Arrangement.spacedBy(6.dp)) {
        ProControl.entries.forEach { item ->
            val steps = remember(item, limits) { item.steps(limits) }
            val selected = item == control
            Column(
                Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
                    .selectable(selected, role = Role.Tab) { onControl(item) },
                Arrangement.Center,
                Alignment.CenterHorizontally,
            ) {
                Text(item.title.of(language), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    steps[item.selected(steps, settings.pro)].label.of(language), style = MaterialTheme.typography.labelLarge, maxLines = 1,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                )
            }
        }
    }
}

/** The control that the user selected, with one line that explains it. */
@Composable
private fun ProPanel(
    control: ProControl,
    settings: CameraSettings,
    limits: CameraLimits,
    language: Language,
    glass: HazeState,
    onSettings: (CameraSettings) -> Unit,
) {
    val steps = remember(control, limits) { control.steps(limits) }
    if (steps.size < 2) {
        return MessagePanel(language.pick("This phone does not let apps change this.", "यह फ़ोन ऐप को इसे बदलने नहीं देता।"), glass)
    }
    Column(Modifier.fillMaxWidth().glass(glass, dark = true).padding(horizontal = 18.dp, vertical = 12.dp)) {
        Text(control.explain.of(language), style = MaterialTheme.typography.bodyMedium, color = Color.White)
        val label = control.title.of(language)
        StudioSlider(
            control.selected(steps, settings.pro).toFloat(), label, 0f..steps.lastIndex.toFloat(), steps = steps.size - 2,
        ) { onSettings(settings.copy(pro = steps[it.roundToInt()].apply(settings.pro))) }
    }
}

/** Each tap selects the next time: off, 3, 5 or 10 seconds. */
@Composable
private fun TimerButton(timer: Int, language: Language, onTimer: (Int) -> Unit) = ToolButton(
    Lucide.drawable.lucide_ic_timer,
    if (timer == 0) language.pick("Timer is off", "टाइमर बंद है") else language.pick("Timer: $timer seconds", "टाइमर: $timer सेकंड"),
    active = timer > 0,
    badge = if (timer > 0) language.pick("${timer}s", "$timer से") else null,
) { onTimer(when (timer) { 0 -> 3; 3 -> 5; 5 -> 10; else -> 0 }) }

/** The number becomes smaller into its place, and the ring empties. */
@Composable
private fun Countdown(left: Int, total: Int, modifier: Modifier) {
    val color = MaterialTheme.colorScheme.primary
    val ring = remember { Animatable(left / maxOf(total, left, 1).toFloat()) }
    LaunchedEffect(Unit) { ring.animateTo(0f, tween(left * 1_000, easing = LinearEasing)) }
    val pop = remember { Animatable(1f) }
    LaunchedEffect(left) {
        pop.snapTo(1.6f)
        pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
    }
    Box(modifier.size(176.dp), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val line = Stroke(6.dp.toPx(), cap = StrokeCap.Round)
            val edge = line.width / 2
            val inner = Size(size.width - line.width, size.height - line.width)
            drawCircle(Color.Black.copy(alpha = 0.28f))
            drawArc(Color.White.copy(alpha = 0.3f), 0f, 360f, false, Offset(edge, edge), inner, style = line)
            drawArc(color, -90f, 360f * ring.value, false, Offset(edge, edge), inner, style = line)
        }
        Text(
            "$left", Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value }.semantics { liveRegion = LiveRegionMode.Assertive },
            style = MaterialTheme.typography.displaySmall.copy(fontSize = 92.sp, lineHeight = 100.sp), color = Color.White,
        )
    }
}

@Composable
private fun ShutterRow(
    mode: CameraMode,
    takesItself: Boolean,
    progress: Float,
    recording: RecordingState?,
    language: Language,
    lastPhoto: File?,
    canSwitch: Boolean,
    autoPhoto: Boolean,
    onAutoPhoto: (Boolean) -> Unit,
    timer: Int,
    counting: Boolean,
    onTimer: (Int) -> Unit,
    modifier: Modifier,
    onShutter: () -> Unit,
    onHold: (Boolean) -> Unit,
    onPause: () -> Unit,
    onSwitch: () -> Unit,
    onLastPhoto: () -> Unit,
    onSnapshot: () -> Unit,
) {
    Row(modifier.fillMaxWidth().padding(horizontal = 32.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Box(Modifier.size(56.dp)) {
            if (recording != null) {
                ToolButton(
                    if (recording.paused) Lucide.drawable.lucide_ic_play else Lucide.drawable.lucide_ic_pause,
                    if (recording.paused) language.pick("Continue the video", "वीडियो जारी रखें") else language.pick("Pause the video", "वीडियो रोकें"),
                    Modifier.fillMaxSize(), background = Color.Black.copy(alpha = 0.55f), onClick = onPause,
                )
            } else if (lastPhoto != null) {
                Photo(
                    lastPhoto, language.pick("Open the last photo", "पिछली फ़ोटो खोलें"), 16, ContentScale.Crop,
                    Modifier.fillMaxSize().arrives(lastPhoto.path).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onLastPhoto),
                )
            }
        }
        val label = when {
            counting -> language.pick("Stop the timer", "टाइमर रोकें")
            recording != null -> language.pick("Stop the video", "वीडियो खत्म करें")
            mode == CameraMode.VIDEO -> language.pick("Start the video", "वीडियो शुरू करें")
            else -> language.pick("Take the photo now", "अभी फ़ोटो लें")
        }
        // The empty box on the other side keeps the shutter in the middle.
        if (mode == CameraMode.GUIDED) if (takesItself) AutoSwitch(autoPhoto, language, onAutoPhoto) else Box(Modifier.size(48.dp))
        if (recording != null) Box(Modifier.size(48.dp))
        Shutter(progress, mode == CameraMode.VIDEO, recording != null || counting, label, onShutter, onHold)
        if (mode == CameraMode.GUIDED) TimerButton(timer, language, onTimer)
        if (recording != null) {
            ToolButton(
                Lucide.drawable.lucide_ic_camera, language.pick("Take a photo too", "फ़ोटो भी लें"), Modifier.size(48.dp),
                background = Color.Black.copy(alpha = 0.55f), onClick = onSnapshot,
            )
        }
        Box(Modifier.size(56.dp), Alignment.Center) {
            if (canSwitch) {
                ToolButton(
                    Lucide.drawable.lucide_ic_switch_camera, language.pick("Change the camera", "कैमरा बदलें"), Modifier.fillMaxSize(),
                    background = MaterialTheme.colorScheme.surfaceVariant, onClick = onSwitch,
                )
            }
        }
    }
}

/** On: the guide takes the photo when all is correct. Off: only the user takes it. */
@Composable
private fun AutoSwitch(on: Boolean, language: Language, onChange: (Boolean) -> Unit) {
    val color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    val name = language.pick("Automatic photo", "अपने आप फ़ोटो")
    Column(
        Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).toggleable(on, role = Role.Switch, onValueChange = onChange).semantics { contentDescription = name },
        Arrangement.Center, Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(if (on) Lucide.drawable.lucide_ic_aperture else Lucide.drawable.lucide_ic_hand), null, Modifier.size(22.dp), color)
        Text(if (on) language.pick("Auto", "ऑटो") else language.pick("Manual", "खुद"), style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1, softWrap = false)
    }
}

/** The ring fills during the hold. A tap takes the photo at any time. A long press records a video. */
@Composable
private fun Shutter(progress: Float, video: Boolean, recording: Boolean, label: String, onClick: () -> Unit, onHold: (Boolean) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val click by rememberUpdatedState(onClick)
    val hold by rememberUpdatedState(onHold)
    var down by remember { mutableStateOf(false) }
    val button by animateFloatAsState(if (down && motionOn()) 0.84f else 1f, bouncy(), label = "shutter")
    val touch = Modifier.pointerInput(Unit) {
        detectTapGestures(
            onPress = {
                down = true
                tryAwaitRelease()
                down = false
                hold(false)
            },
            onLongPress = { hold(true) },
            onTap = { click() },
        )
    }
    val action = Modifier.semantics(mergeDescendants = true) {
        contentDescription = label
        role = Role.Button
        onClick { click(); true }
    }
    Canvas(Modifier.size(78.dp).clip(CircleShape).then(touch).then(action)) {
        val width = 4.dp.toPx()
        val radius = (size.minDimension - width) / 2
        drawCircle(Color.White.copy(alpha = 0.35f), radius, style = Stroke(width))
        drawArc(
            accent, -90f, 360f * progress, false, Offset(width / 2, width / 2), Size(radius * 2, radius * 2),
            style = Stroke(width, cap = StrokeCap.Round),
        )
        if (recording) {
            val side = 28.dp.toPx()
            drawRoundRect(Red, Offset((size.width - side) / 2, (size.height - side) / 2), Size(side, side), CornerRadius(7.dp.toPx()))
        } else {
            drawCircle(if (video) Red else Color.White, (radius - 7.dp.toPx()) * button)
        }
    }
}

@Composable
private fun ModeRow(modes: List<CameraMode>, mode: CameraMode, language: Language, onMode: (CameraMode) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 4.dp), Arrangement.spacedBy(4.dp)) {
        modes.forEach { item ->
            val selected = item == mode
            Box(
                Modifier.height(48.dp).clip(CircleShape).selectable(selected, role = Role.Tab) { onMode(item) }.padding(horizontal = 14.dp),
                Alignment.Center,
            ) {
                Text(
                    item.title.of(language), style = MaterialTheme.typography.labelLarge,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
