package com.aayanrehman.realphotostudio.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.MirrorMode
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.video.ExperimentalPersistentRecording
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aayanrehman.realphotostudio.camera.AutoLight
import com.aayanrehman.realphotostudio.camera.CameraLimits
import com.aayanrehman.realphotostudio.camera.CodeKind
import com.aayanrehman.realphotostudio.camera.FrameAnalyzer
import com.aayanrehman.realphotostudio.camera.FrameReader
import com.aayanrehman.realphotostudio.camera.Heading
import com.aayanrehman.realphotostudio.camera.Metered
import com.aayanrehman.realphotostudio.camera.MoonAnalyzer
import com.aayanrehman.realphotostudio.camera.MoonStep
import com.aayanrehman.realphotostudio.camera.Motion
import com.aayanrehman.realphotostudio.camera.NightSensor
import com.aayanrehman.realphotostudio.camera.RoomAnalyzer
import com.aayanrehman.realphotostudio.camera.SharedAnalyzer
import com.aayanrehman.realphotostudio.camera.canSaveRaw
import com.aayanrehman.realphotostudio.camera.joinMoon
import com.aayanrehman.realphotostudio.camera.joinNight
import com.aayanrehman.realphotostudio.camera.measureLight
import com.aayanrehman.realphotostudio.camera.pickBest
import com.aayanrehman.realphotostudio.camera.planMoon
import com.aayanrehman.realphotostudio.camera.ProSettings
import com.aayanrehman.realphotostudio.camera.QrAnalyzer
import com.aayanrehman.realphotostudio.camera.VolumeShutter
import com.aayanrehman.realphotostudio.camera.applySettings
import com.aayanrehman.realphotostudio.camera.codeKind
import com.aayanrehman.realphotostudio.camera.moonSettings
import com.aayanrehman.realphotostudio.camera.readLimits
import com.aayanrehman.realphotostudio.camera.turnTo
import com.aayanrehman.realphotostudio.director.Cue
import com.aayanrehman.realphotostudio.director.Coach
import com.aayanrehman.realphotostudio.director.Director
import com.aayanrehman.realphotostudio.director.Guidance
import com.aayanrehman.realphotostudio.shoot.Occasion
import com.aayanrehman.realphotostudio.shoot.guideOf
import com.aayanrehman.realphotostudio.shoot.opensFront
import com.aayanrehman.realphotostudio.director.DirectorState
import com.aayanrehman.realphotostudio.director.FrameReading
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.director.PlaceScore
import com.aayanrehman.realphotostudio.director.RoomFound
import com.aayanrehman.realphotostudio.director.RoomScan
import com.aayanrehman.realphotostudio.director.found
import com.aayanrehman.realphotostudio.director.Talk
import com.aayanrehman.realphotostudio.director.Voice
import com.aayanrehman.realphotostudio.director.describe
import com.aayanrehman.realphotostudio.director.isLate
import com.aayanrehman.realphotostudio.director.lines
import com.aayanrehman.realphotostudio.director.placeScore
import com.aayanrehman.realphotostudio.camera.Level
import com.aayanrehman.realphotostudio.camera.Grade
import com.aayanrehman.realphotostudio.camera.LightIdea
import com.aayanrehman.realphotostudio.camera.LightIdeas
import com.aayanrehman.realphotostudio.camera.ideasFor
import com.aayanrehman.realphotostudio.camera.LightPlanner
import com.aayanrehman.realphotostudio.camera.Region
import com.aayanrehman.realphotostudio.camera.TrainedEye
import com.aayanrehman.realphotostudio.camera.centered
import com.aayanrehman.realphotostudio.camera.develop
import com.aayanrehman.realphotostudio.camera.findFaces
import com.aayanrehman.realphotostudio.camera.loadSmall
import com.aayanrehman.realphotostudio.camera.plan
import com.aayanrehman.realphotostudio.camera.readLight
import com.aayanrehman.realphotostudio.camera.spotsIn
import com.aayanrehman.realphotostudio.camera.toPixels
import com.aayanrehman.realphotostudio.camera.toReading
import com.aayanrehman.realphotostudio.camera.words
import com.google.mlkit.common.MlKitException
import com.aayanrehman.realphotostudio.camera.keepAsSeen
import com.aayanrehman.realphotostudio.director.Subject
import com.aayanrehman.realphotostudio.director.Tilt
import com.aayanrehman.realphotostudio.director.people
import com.aayanrehman.realphotostudio.shoot.Edits
import com.aayanrehman.realphotostudio.shoot.Look
import com.aayanrehman.realphotostudio.shoot.Shots
import com.aayanrehman.realphotostudio.shoot.VideoSize
import com.aayanrehman.realphotostudio.shoot.applyEdits
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.location.Location
import android.location.LocationManager
import android.media.MediaActionSound
import android.util.Range
import android.util.Rational
import android.util.Log
import android.view.Surface
import android.view.View
import androidx.activity.compose.LocalActivity
import com.aayanrehman.realphotostudio.shoot.AppSettings
import com.aayanrehman.realphotostudio.shoot.GUIDES
import com.aayanrehman.realphotostudio.shoot.Idea
import com.aayanrehman.realphotostudio.shoot.Shot
import com.aayanrehman.realphotostudio.shoot.TipMemory
import com.aayanrehman.realphotostudio.shoot.TipMode
import com.aayanrehman.realphotostudio.shoot.Txt
import com.aayanrehman.realphotostudio.shoot.quickIdeas
import java.io.File
import java.io.IOException
import java.io.Serializable
import java.util.Calendar
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** New photos from the camera. Guided mode takes some, and [best] is the one that the app prefers. */
data class Taken(val mode: CameraMode, val files: List<File>, val best: Int = 0, val raw: File? = null, /** The first photo comes from many photos. */ val joined: Boolean = false, /** A color filter changed the photo, so it gets no signature. */ val filtered: Boolean = false) : Serializable

/** What the recorder must do. */
private data class VideoSpec(val size: VideoSize, val sixty: Boolean, val steady: Boolean) {
    /** Most front cameras cannot do these. The user then cannot change the camera during the video. */
    val oneCamera: Boolean get() = sixty || size == VideoSize.UHD
}

/** The camera writes the light here from its own thread. */
private class LightMeter { @Volatile var now: Metered? = null }

private const val GUIDED_BURST = 3
/** With more people, a photo with all eyes open is less likely. */
private const val GROUP_BURST = 6
private const val HOLD_BURST = 30
private const val MOON_BURST = 20
private const val NIGHT_BURST = 6
private val PEOPLE = setOf(Subject.PERSON, Subject.COUPLE, Subject.GROUP)
/** The automatic light does these in small steps, so it needs no card. */
private val LIGHT_TIPS = setOf(TipKind.DARKER, TipKind.BRIGHTER, TipKind.COLOR)

@Composable
fun CameraScreen(
    mode: CameraMode,
    shot: Shot,
    shots: List<Shot>,
    firstIdea: Idea?,
    /** The shape of a pose that the user added. */
    outline: File?,
    lastPhoto: File?,
    /** The folder for new photos. */
    drafts: File,
    app: AppSettings,
    memory: TipMemory,
    /** Look for a good place first, for example before a pack. */
    startWithPlace: Boolean,
    /** The app must not change the shot, for example in a pack. */
    fixedShot: Boolean,
    /** The scan also shows poses. Not in a pack, because its photos are fixed. */
    canPose: Boolean,
    occasion: Occasion?,
    onApp: (AppSettings) -> Unit,
    onMode: (CameraMode) -> Unit,
    onShot: (Shot) -> Unit,
    onClose: () -> Unit,
    onLastPhoto: () -> Unit,
    onPhoto: (Taken) -> Unit,
    onVideo: (File) -> Unit,
) {
    val context = LocalContext.current
    val language = app.language
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
        asked = true
    }

    if (granted) {
        LiveCamera(mode, shot, shots, firstIdea, outline, lastPhoto, drafts, app, memory, startWithPlace, fixedShot, canPose, occasion, onApp, onMode, onShot, onClose, onLastPhoto, onPhoto, onVideo)
        return
    }

    LaunchedEffect(Unit) { if (!asked) launcher.launch(Manifest.permission.CAMERA) }
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(24.dp),
        Arrangement.Bottom,
    ) {
        Text(
            language.pick("Allow the camera to take photos.", "फ़ोटो लेने के लिए कैमरा चालू कीजिए।"),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            language.pick("Your photos stay on this phone.", "तस्वीरें इसी फ़ोन में रहती हैं।"),
            Modifier.padding(top = 8.dp, bottom = 24.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PrimaryButton(language.pick("Allow camera", "कैमरा चालू करें"), Modifier.fillMaxWidth()) {
            launcher.launch(Manifest.permission.CAMERA)
        }
        // Android stops showing the question after two refusals. Settings is then the only way.
        if (asked) {
            TextButton(
                onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                    )
                    onClose()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(language.pick("Open settings", "सेटिंग्स खोलें"), style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@SuppressLint("MissingPermission") // The microphone is on only after the user allows it.
@OptIn(ExperimentalPersistentRecording::class)
@Composable
private fun LiveCamera(
    mode: CameraMode,
    shot: Shot,
    shots: List<Shot>,
    firstIdea: Idea?,
    /** The shape of a pose that the user added. */
    outline: File?,
    lastPhoto: File?,
    /** The folder for new photos. */
    drafts: File,
    app: AppSettings,
    memory: TipMemory,
    startWithPlace: Boolean,
    fixedShot: Boolean,
    canPose: Boolean,
    occasion: Occasion?,
    onApp: (AppSettings) -> Unit,
    onMode: (CameraMode) -> Unit,
    onShot: (Shot) -> Unit,
    onClose: () -> Unit,
    onLastPhoto: () -> Unit,
    onPhoto: (Taken) -> Unit,
    onVideo: (File) -> Unit,
) {
    val context = LocalContext.current
    val language = app.language
    val owner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val currentOnPhoto by rememberUpdatedState(onPhoto)

    val currentOnVideo by rememberUpdatedState(onVideo)
    val currentOnMode by rememberUpdatedState(onMode)
    val currentMode by rememberUpdatedState(mode)
    val currentApp by rememberUpdatedState(app)
    /** The camera that the user chose for a pose. The next time, the pose opens with it. */
    val cameras = remember { context.getSharedPreferences("cameras", Context.MODE_PRIVATE) }
    var frontCamera by rememberSaveable { mutableStateOf(mode == CameraMode.GUIDED && cameras.getBoolean(shot.id, opensFront(shot.id))) }
    LaunchedEffect(shot.id) {
        if (mode != CameraMode.GUIDED) return@LaunchedEffect
        frontCamera = cameras.getBoolean(shot.id, opensFront(shot.id))
    }
    var settings by remember { mutableStateOf(CameraSettings(voice = app.voice, grid = app.grid)) }
    var limits by remember { mutableStateOf(CameraLimits()) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var canSwitch by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var problem by remember { mutableStateOf<String?>(null) }
    var taking by remember { mutableStateOf(false) }
    var countdown by remember { mutableIntStateOf(0) }
    var timer by remember { mutableStateOf<Job?>(null) }
    var idea by remember { mutableStateOf(firstIdea) }
    var ideaTurn by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf(Waiting) }
    var code by remember { mutableStateOf<String?>(null) }
    /** What the app does now, for example during a burst. */
    var busy by remember { mutableStateOf<String?>(null) }

    val meter = remember { LightMeter() }
    val level = remember { Level(context) }
    DisposableEffect(level) { onDispose { level.close() } }
    var tilt by remember { mutableStateOf<Tilt?>(null) }
    var sideways by remember { mutableStateOf(false) }
    var analysisNow by remember { mutableStateOf<ImageAnalysis?>(null) }
    val click = remember { MediaActionSound().apply { load(MediaActionSound.SHUTTER_CLICK) } }
    DisposableEffect(click) { onDispose { click.release() } }
    val beep = remember { Beep() }
    DisposableEffect(beep) { onDispose { beep.close() } }
    val motion = remember { Motion(context) }
    DisposableEffect(motion) { onDispose { motion.close() } }
    var director by remember { mutableStateOf<Guidance?>(null) }
    val pose = remember(shot.id) { guideOf(shot.id) }
    val picker = remember(mode) { TipPicker(memory.stopped()) }
    var tip by remember(mode) { mutableStateOf<Tip?>(null) }
    /** The last automatic change, with the settings before it. */
    var changed by remember(mode) { mutableStateOf<Pair<Tip, CameraSettings>?>(null) }
    /** What the app changed before this photo. The screen shows each change with its movement. */
    var tuned by remember(mode) { mutableStateOf(emptyList<Tuned>()) }
    var tunedAt by remember { mutableLongStateOf(0L) }
    var tunedId by remember { mutableIntStateOf(0) }
    fun tune(kind: TuneKind, from: Float, to: Float, why: Txt, look: Grade? = null) {
        val now = SystemClock.elapsedRealtime()
        // The light moves in small steps. Together they are one change.
        val same = kind == TuneKind.LIGHT && tuned.lastOrNull()?.kind == kind && now - tunedAt < 2_000
        tunedAt = now
        tuned = tuned.with(kind, from, to, why, tunedId++, same, look)
        Log.i("Tune", if (look == null) "$kind $from to $to" else "$kind ${look.words { it.name }}")
    }
    /** The light and the color that the app selected for this place. The live picture and the photo use it. */
    var look by remember(mode) { mutableStateOf(Grade.PLAIN) }
    /** The user said no to it. */
    var lookOff by remember(mode) { mutableStateOf(false) }
    /** What a photographer would try in this place. The user selects one, or none. */
    var lightIdeas by remember(mode) { mutableStateOf<LightIdeas?>(null) }
    var lightIdea by remember(mode) { mutableStateOf<LightIdea?>(null) }
    val eye = remember { runCatching { TrainedEye.load(context) }.onFailure { Log.w("Tune", "No trained model", it) }.getOrNull() }
    var allGood by remember { mutableStateOf(false) }
    /** The app changed the zoom, so the picture moves slowly to it. A zoom by the user is immediate. */
    var glide by remember { mutableStateOf<Float?>(null) }
    var zoomByHand by remember(shot.id, mode) { mutableStateOf(false) }
    /** The user moved the brightness. The app then leaves it alone until the camera starts again. */
    var lightByHand by remember { mutableStateOf(false) }
    /** The app selected the shape for the pose. A shape from the user stays. */
    var autoShape by remember { mutableStateOf(false) }
    /** The pose that already has its shape. A new start of the camera must not remove a shape from the user. */
    var shapedFor by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(shot.id, mode, app.tips, camera != null) {
        if (mode == CameraMode.GUIDED) {
            if (camera == null || shapedFor == shot.id) return@LaunchedEffect
            // The live picture comes first, so that the user sees the change.
            delay(1_100)
            shapedFor = shot.id
        } else {
            shapedFor = null
        }
        val wanted = if (mode == CameraMode.GUIDED && app.tips == TipMode.AUTO) shapeFor(shot.spec) else if (mode == CameraMode.PHOTO && autoShape) PhotoShape.USUAL else return@LaunchedEffect
        autoShape = mode == CameraMode.GUIDED
        if (wanted != settings.shape) {
            if (mode == CameraMode.GUIDED) {
                tune(TuneKind.SHAPE, settings.shape.ordinal.toFloat(), wanted.ordinal.toFloat(), if (wanted == PhotoShape.TALL) Txt("Room for the whole body", "पूरे शरीर के लिए जगह") else Txt("The best shape for this pose", "इस पोज़ के लिए सही आकार"))
            }
            settings = settings.copy(shape = wanted)
        }
    }
    LaunchedEffect(app.tips) {
        if (app.tips == TipMode.OFF) {
            tip = null
            changed = null
        }
    }
    val heading = remember { Heading(context) }
    DisposableEffect(heading) { onDispose { heading.close() } }
    /** The search with one number is for phones that cannot tell their direction. */
    var placing by rememberSaveable { mutableStateOf(startWithPlace && !heading.available) }
    var room by remember { mutableStateOf<RoomScan?>(if (startWithPlace && heading.available) RoomScan() else null) }
    var scan by remember { mutableStateOf<ScanView?>(room?.let { ScanView.Looking(it.seen, null, null) }) }
    /** The best direction, in degrees. */
    var target by remember { mutableFloatStateOf(0f) }
    val looking = scan is ScanView.Looking
    /** True when the camera that is open now is the front camera. */
    var selfie by remember { mutableStateOf(false) }
    var dark by remember { mutableStateOf(false) }
    var last by remember { mutableStateOf<FrameReading?>(null) }
    val nightNow = dark && settings.night && settings.flash != Flash.ON && (mode == CameraMode.PHOTO || mode == CameraMode.GUIDED)
    val currentNight by rememberUpdatedState(nightNow)
    val currentScan by rememberUpdatedState(scan)
    var place by remember { mutableStateOf<PlaceScore?>(null) }
    var bestPlace by remember { mutableIntStateOf(0) }
    var moonStep by remember { mutableStateOf(MoonStep.FIND) }
    /** The user changed the moon settings. The app then does not change them. */
    var moonByHand by remember(mode) { mutableStateOf(false) }

    var recording by remember { mutableStateOf<Recording?>(null) }
    var paused by remember { mutableStateOf(false) }
    var seconds by remember { mutableLongStateOf(0L) }
    /** True from a long press on the shutter until the finger goes up. */
    var holding by remember { mutableStateOf(false) }
    var backToPhoto by remember { mutableStateOf(false) }
    var micGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    var micAsked by rememberSaveable { mutableStateOf(false) }

    val previewView = remember {
        PreviewView(context).apply {
            // The glass can blur the live preview only in this mode.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            // The screen shows the part of the picture that the photo keeps.
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val liveLight = remember { LiveLight(previewView) }
    val shape = if (mode == CameraMode.VIDEO) Tall else FourByThree
    val raw = mode == CameraMode.PRO && settings.raw
    val capture = remember(shape, raw, mode == CameraMode.MOON, app.smallFiles) {
        ImageCapture.Builder()
            .setJpegQuality(if (app.smallFiles) 75 else 95)
            // The moon moves. Many quick photos are better than a few slow ones.
            .setCaptureMode(if (mode == CameraMode.MOON) ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY else ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setOutputFormat(if (raw) ImageCapture.OUTPUT_FORMAT_RAW_JPEG else ImageCapture.OUTPUT_FORMAT_JPEG)
            .setResolutionSelector(shape)
            .build()
    }
    // One recorder for both cameras. This lets a video continue when the user changes the camera.
    var videoSpec by remember { mutableStateOf(VideoSpec(app.videoSize, sixty = false, steady = false)) }
    val videoCapture = remember(videoSpec) {
        val sizes = listOf(Quality.UHD, Quality.FHD, Quality.HD, Quality.SD)
        val quality = QualitySelector.fromOrderedList(
            sizes.drop(when (videoSpec.size) { VideoSize.UHD -> 0; VideoSize.FULL -> 1; VideoSize.HD -> 2 }), FallbackStrategy.lowerQualityOrHigherThan(Quality.SD),
        )
        VideoCapture.Builder(Recorder.Builder().setQualitySelector(quality).build())
            .setMirrorMode(MirrorMode.MIRROR_MODE_ON_FRONT_ONLY)
            .setVideoStabilizationEnabled(videoSpec.steady)
            .apply { if (videoSpec.sixty) setTargetFrameRate(Range(60, 60)) }
            .build()
    }
    val voice = remember(language) { Voice(context, language) }
    DisposableEffect(voice) { onDispose { voice.close() } }
    val talk = remember { Talk() }
    var voiceOf by remember { mutableStateOf(shot.id) }
    LaunchedEffect(shot.id) {
        // The voice selects a new speaker when it starts. After that, each new pose gets the next one.
        if (voiceOf != shot.id) voice.change()
        voiceOf = shot.id
    }

    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    /** What goes in the photo file: the area, when the user wants it. */
    fun details() = ImageCapture.Metadata().apply {
        if (currentApp.placeTag) location = lastPlace(context)
    }

    /** Takes one photo. A selfie stays as the user sees it on the screen. */
    suspend fun shootTo(file: File, details: ImageCapture.Metadata, rawFile: File? = null) {
        val asSeen = selfie && currentApp.mirrorSelfie
        if (rawFile == null) {
            // CameraX cuts the photo to the shape on the screen. The camera does not start again for this.
            val ratio = (if (currentMode == CameraMode.PHOTO || currentMode == CameraMode.GUIDED) settings.shape else PhotoShape.USUAL).let { Rational((it.ratio * 144).roundToInt(), 144) }
            val lying = capture.targetRotation == Surface.ROTATION_90 || capture.targetRotation == Surface.ROTATION_270
            capture.setCropAspectRatio(if (lying) Rational(ratio.denominator, ratio.numerator) else ratio)
        }
        capture.save(ContextCompat.getMainExecutor(context), file, rawFile, details)
        if (asSeen) withContext(Dispatchers.Default) { file.keepAsSeen() }
    }

    /**
     * Gives the light to new photos. It measures the photo itself, because the place can change at the moment of the press.
     * All photos of one burst get the same light, so that the user can compare them.
     */
    suspend fun light(files: List<File>, best: Int = 0) {
        if (eye == null || lookOff || currentApp.tips != TipMode.AUTO || raw) return
        try {
            val start = SystemClock.elapsedRealtime()
            var wanted: Grade? = null
            for (file in listOf(files[best]) + files.filterIndexed { i, _ -> i != best }) {
                val small = withContext(Dispatchers.IO) { loadSmall(file) }
                val spots = findFaces(small).map { it.toReading(small.width, small.height) }.spotsIn(Region.FULL)
                withContext(Dispatchers.Default) {
                    val use = wanted ?: (lightIdea?.look ?: eye.plan(readLight(small.toPixels(), spots)).look.let { if (it.farFrom(look)) it else look }).also { wanted = it }
                    file.develop(use, spots, if (currentApp.smallFiles) 78 else 95)
                }
            }
            Log.i("Tune", "PHOTO ${wanted?.words { it.name }} in ${SystemClock.elapsedRealtime() - start} ms")
        } catch (error: MlKitException) {
            // The photo stays as the camera took it.
            Log.w("Tune", "No light for the photo", error)
        } catch (error: IOException) {
            Log.w("Tune", "No light for the photo", error)
        }
    }

    fun takePhoto() {
        if (taking || camera == null) return
        taking = true
        val takenIn = currentMode
        val look = settings.look.takeIf { takenIn == CameraMode.PHOTO } ?: Look.REAL
        val details = details()
        if (app.sound) click.play(MediaActionSound.SHUTTER_CLICK)
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        fun failed() {
            problem = language.pick("The photo did not save. Try again.", "फ़ोटो सेव नहीं हुई। फिर कोशिश कीजिए।")
            attempt++
        }
        val executor = ContextCompat.getMainExecutor(context)
        val draft = File(drafts, "draft.jpg")
        scope.launch {
            try {
                if (currentNight) {
                    val files = List(NIGHT_BURST) { File(drafts, "night-$it.jpg") }
                    try {
                        files.forEachIndexed { index, file ->
                            busy = language.pick("Night mode. Hold still: ${index + 1} of $NIGHT_BURST", "नाइट मोड। स्थिर रहिए: $NIGHT_BURST में से ${index + 1}")
                            shootTo(file, details)
                        }
                        busy = language.pick("Making the photo clear", "फ़ोटो साफ़ कर रहे हैं")
                        val best = pickBest(files, takenIn == CameraMode.GUIDED && shot.spec.wantsSmile)
                        val single = File(drafts, "draft-1.jpg")
                        withContext(Dispatchers.Default) {
                            val joined = joinNight(files, best)
                            val saved = draft.outputStream().use { joined.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                            joined.recycle()
                            if (!saved) throw IOException("Cannot write the photo")
                            files[best].copyTo(single, overwrite = true)
                            if (look != Look.REAL) draft.repaint(Edits().with(look))
                        }
                        // In Guided mode the user can also select the photo without the night work.
                        currentOnPhoto(Taken(takenIn, if (takenIn == CameraMode.GUIDED) listOf(draft, single) else listOf(draft), joined = true, filtered = look != Look.REAL))
                    } finally {
                        files.forEach { it.delete() }
                    }
                } else when (takenIn) {
                    CameraMode.GUIDED -> {
                        busy = language.pick("Hold still", "स्थिर रहिए")
                        val files = List(if (shot.spec.subject == Subject.PERSON) GUIDED_BURST else GROUP_BURST) { File(drafts, "draft-$it.jpg") }
                        files.forEach { shootTo(it, details) }
                        busy = language.pick("Finding the best photo", "सबसे अच्छी फ़ोटो चुन रहे हैं")
                        val best = pickBest(files, shot.spec.wantsSmile)
                        busy = language.pick("Setting the light", "रोशनी ठीक कर रहे हैं")
                        light(files, best)
                        currentOnPhoto(Taken(takenIn, files, best))
                    }
                    CameraMode.MOON -> {
                        val files = List(MOON_BURST) { File(drafts, "moon-$it.jpg") }
                        try {
                            files.forEachIndexed { index, file ->
                                busy = language.pick("Do not touch the phone. ${index + 1} of $MOON_BURST", "फ़ोन मत छुइए। $MOON_BURST में से ${index + 1}")
                                capture.save(executor, file)
                            }
                            busy = language.pick("Joining the sharpest photos", "सबसे साफ़ फ़ोटो जोड़ रहे हैं")
                            withContext(Dispatchers.Default) {
                                val joined = joinMoon(files)
                                val saved = draft.outputStream().use { joined.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                                joined.recycle()
                                if (!saved) throw IOException("Cannot write the photo")
                            }
                        } finally {
                            files.forEach { it.delete() }
                        }
                        currentOnPhoto(Taken(takenIn, listOf(draft)))
                    }
                    // Keep this photo also when the user closes the camera before it is saved.
                    else -> withContext(NonCancellable) {
                        val rawFile = if (raw) File(drafts, "draft.dng") else null
                        shootTo(draft, details, rawFile)
                        if (takenIn == CameraMode.PHOTO) light(listOf(draft))
                        if (look != Look.REAL) withContext(Dispatchers.Default) { draft.repaint(Edits().with(look)) }
                        currentOnPhoto(Taken(takenIn, listOf(draft), raw = rawFile, filtered = look != Look.REAL))
                    }
                }
            } catch (_: ImageCaptureException) {
                failed()
            } catch (_: IOException) {
                failed()
            } finally {
                busy = null
                taking = false
            }
        }
    }

    /** Takes photos until the finger goes up. */
    var bursting by remember { mutableStateOf(false) }
    fun startBurst() {
        if (taking || camera == null) return
        taking = true
        bursting = true
        val details = details()
        scope.launch {
            var count = 0
            /** These photos wait for their light, so that the burst stays fast. */
            val waiting = mutableListOf<File>()
            try {
                while (bursting && count < HOLD_BURST) {
                    val file = File(drafts, "burst-$count.jpg")
                    if (currentApp.sound) click.play(MediaActionSound.SHUTTER_CLICK)
                    shootTo(file, details)
                    count++
                    busy = language.pick("$count photos", "$count फ़ोटो")
                    if (look.plain) currentOnPhoto(Taken(CameraMode.PHOTO, listOf(file))) else waiting += file
                }
            } catch (_: ImageCaptureException) {
                problem = language.pick("The photo did not save. Try again.", "फ़ोटो सेव नहीं हुई। फिर कोशिश कीजिए।")
                attempt++
            } catch (_: IOException) {
                problem = language.pick("The photo did not save. Try again.", "फ़ोटो सेव नहीं हुई। फिर कोशिश कीजिए।")
                attempt++
            } finally {
                bursting = false
                // Keep all photos also when the user closes the camera now.
                withContext(NonCancellable) {
                    waiting.forEachIndexed { index, file ->
                        busy = language.pick("Setting the light: ${index + 1} of ${waiting.size}", "रोशनी ठीक कर रहे हैं: ${waiting.size} में से ${index + 1}")
                        light(listOf(file))
                        currentOnPhoto(Taken(CameraMode.PHOTO, listOf(file)))
                    }
                }
                busy = null
                taking = false
            }
        }
    }

    /** A photo during a video. It has the size of the live picture. */
    fun takeSnapshot() {
        val picture = previewView.bitmap ?: return
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            val file = File(drafts, "video-photo.jpg")
            val saved = withContext(Dispatchers.IO) { file.outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 95, it) } }
            if (saved) currentOnPhoto(Taken(CameraMode.PHOTO, listOf(file)))
        }
    }

    /** Shows on the screen what a tip changed. */
    fun showChanges(before: CameraSettings, why: Txt) {
        val now = settings
        if (now.exposure != before.exposure) tune(TuneKind.LIGHT, before.exposure * limits.exposureStep, now.exposure * limits.exposureStep, why)
        if (now.shape != before.shape) tune(TuneKind.SHAPE, before.shape.ordinal.toFloat(), now.shape.ordinal.toFloat(), why)
        if (now.flash != before.flash) tune(TuneKind.FLASH, 0f, 1f, why)
        if (now.look != before.look) tune(TuneKind.COLOR, 0f, 1f, Txt("The colors were flat", "रंग फीके थे"))
        if (now.zoom != before.zoom) {
            glide = before.zoom
            tune(TuneKind.ZOOM, before.zoom, now.zoom, why)
        }
    }

    fun undo(kind: TuneKind) {
        tuned = tuned.filter { it.kind != kind }
        changed = null
        when (kind) {
            TuneKind.LIGHT -> {
                lightByHand = true
                settings = settings.copy(exposure = 0)
            }
            TuneKind.ZOOM -> {
                zoomByHand = true
                glide = settings.zoom
                settings = settings.copy(zoom = 1f.coerceIn(limits.zoom))
                listOf(TipKind.ZOOM, TipKind.CLOSER).forEach { picker.finish(it) }
            }
            TuneKind.SHAPE -> {
                autoShape = false
                settings = settings.copy(shape = PhotoShape.USUAL)
                picker.finish(TipKind.TALL)
            }
            TuneKind.FLASH -> {
                settings = settings.copy(flash = Flash.OFF)
                picker.finish(TipKind.FLASH)
            }
            TuneKind.COLOR -> settings = settings.copy(look = Look.REAL)
            TuneKind.LOOK -> {
                // Without the idea, the app looks at the light again. Without the light of the app, it stays off.
                if (lightIdea != null) lightIdea = null else {
                    lookOff = true
                    lightIdeas = null
                }
                look = Grade.PLAIN
                liveLight.set(Grade.PLAIN, show = false, nowMs = SystemClock.elapsedRealtime())
            }
        }
    }

    fun useLight(idea: LightIdea) {
        if (lightIdea?.key == idea.key) {
            undo(TuneKind.LOOK)
            tuned = tuned.filter { it.kind != TuneKind.LOOK }
            return
        }
        lightIdea = idea
        look = idea.look
        allGood = false
        tune(TuneKind.LOOK, 0f, 1f, idea.name, idea.look)
        liveLight.set(look, show = true, nowMs = SystemClock.elapsedRealtime())
    }

    fun useTip(new: Tip, autoApplied: Boolean = false) {
        val before = settings
        val apply = new.apply
        if (apply != null) settings = apply(settings)
        if (mode == CameraMode.PHOTO) showChanges(before, new.reason)
        picker.finish(new.kind, accepted = true, nowMs = SystemClock.elapsedRealtime(), ev = sceneEv(meter.now?.ev, before.exposure, limits))
        tip = null
        if (apply != null && autoApplied) changed = new to before else memory.answer(new.kind.name, accepted = true)
    }

    fun applyTipOption(option: TipOption) {
        val current = tip ?: return
        val beforeExposure = settings.exposure
        val before = settings
        option.apply?.let { settings = it(settings) }
        if (mode == CameraMode.PHOTO) showChanges(before, current.reason)
        val kind = option.kind ?: current.kind
        val ev = sceneEv(meter.now?.ev, beforeExposure, limits)
        picker.finish(kind, accepted = true, nowMs = SystemClock.elapsedRealtime(), ev = ev)
        picker.finish(current.kind, accepted = true, nowMs = SystemClock.elapsedRealtime(), ev = ev)
        memory.answer(kind.name, accepted = true)
        tip = null
    }

    // An automatic change that the user does not undo counts as a "yes".
    LaunchedEffect(changed) {
        val (used) = changed ?: return@LaunchedEffect
        delay(4_500)
        memory.answer(used.kind.name, accepted = true)
        changed = null
    }

    fun warn(text: String) {
        problem = text
        scope.launch {
            delay(2_500)
            if (problem == text) problem = null
        }
    }

    fun startVideo() {
        if (recording != null || camera == null) return
        val file = File(context.cacheDir, "${System.currentTimeMillis()}.mp4")
        var next = videoCapture.output.prepareRecording(context, FileOutputOptions.Builder(file).build())
        if (settings.mic && micGranted) next = next.withAudioEnabled()
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        paused = false
        seconds = 0
        recording = next.asPersistentRecording().start(ContextCompat.getMainExecutor(context)) { event ->
            if (event is VideoRecordEvent.Finalize) {
                recording = null
                // Some errors, such as a full disk, still leave a good video.
                if (event.error != VideoRecordEvent.Finalize.ERROR_NO_VALID_DATA && file.length() > 0) {
                    currentOnVideo(file)
                } else {
                    file.delete()
                    warn(language.pick("The video did not save. Try again.", "वीडियो सेव नहीं हुआ। फिर कोशिश कीजिए।"))
                }
                if (backToPhoto) {
                    backToPhoto = false
                    currentOnMode(CameraMode.PHOTO)
                }
            } else {
                seconds = event.recordingStats.recordedDurationNanos / 1_000_000_000
            }
        }
    }

    fun fire() = if (currentMode == CameraMode.VIDEO) startVideo() else takePhoto()

    val micQuestion = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        micGranted = it
        micAsked = true
        if (!it) settings = settings.copy(mic = false)
        if (currentMode == CameraMode.VIDEO) startVideo()
    }

    // The recording does not stop alone when the user leaves the app or this screen.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { recording?.stop() }
    DisposableEffect(Unit) { onDispose { recording?.stop() } }

    /** Starts the timer when it is on. A second tap stops it. */
    fun shutter() {
        recording?.let { return it.stop() }
        if (currentMode == CameraMode.VIDEO && settings.mic && !micGranted && !micAsked) {
            return micQuestion.launch(Manifest.permission.RECORD_AUDIO)
        }
        if (countdown > 0) {
            timer?.cancel()
            countdown = 0
            return
        }
        if (settings.timer == 0) return fire()
        voice.stop()
        timer = scope.launch {
            for (second in settings.timer downTo 1) {
                countdown = second
                if (currentApp.sound) beep.play(last = second <= 3)
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                delay(1_000)
            }
            countdown = 0
            fire()
        }
    }

    // A volume button is also a shutter. In Guided mode it changes the volume of the voice.
    DisposableEffect(mode, shape, app.autoPhoto, shot.id) {
        VolumeShutter.onPress = if (mode == CameraMode.GUIDED && app.autoPhoto && shot.spec.subject.takesItself) null else ::shutter
        onDispose { VolumeShutter.onPress = null }
    }

    LaunchedEffect(mode, capture, frontCamera, attempt, shot.id, language, raw, app.suggestions, looking, videoCapture, app.videoSize, app.smooth60, app.steadyVideo) {
        // After a failed photo, show the message for a short time. Then start again.
        if (problem != null) {
            delay(2_500)
            problem = null
        }
        state = Waiting
        last = null
        val provider = try {
            ProcessCameraProvider.awaitInstance(context)
        } catch (error: RuntimeException) {
            if (error is CancellationException) throw error
            problem = language.pick("The camera did not start.", "कैमरा शुरू नहीं हुआ।")
            return@LaunchedEffect
        }
        val hasFront = provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
        val hasBack = provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
        if (!hasFront && !hasBack) {
            problem = language.pick("This device has no camera.", "इस डिवाइस में कैमरा नहीं है।")
            return@LaunchedEffect
        }
        canSwitch = hasFront && hasBack && mode != CameraMode.MOON
        // The back camera shows the place while the user turns.
        val useFront = !hasBack || (hasFront && frontCamera && mode != CameraMode.MOON && !looking)
        selfie = useFront
        val selector = if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA

        if (raw && !canSaveRaw(provider.getCameraInfo(selector))) {
            // The other camera of this phone has no RAW. This change starts the effect again.
            settings = settings.copy(raw = false)
            return@LaunchedEffect
        }

        if (mode == CameraMode.VIDEO && recording == null) {
            val infos = listOfNotNull(CameraSelector.DEFAULT_FRONT_CAMERA.takeIf { hasFront }, CameraSelector.DEFAULT_BACK_CAMERA.takeIf { hasBack }).map(provider::getCameraInfo)
            val wanted = VideoSpec(
                app.videoSize,
                sixty = app.smooth60 && provider.getCameraInfo(selector).supportedFrameRateRanges.any { it.upper >= 60 },
                steady = app.steadyVideo && infos.all { Recorder.getVideoCapabilities(it).isStabilizationSupported },
            )
            if (wanted != videoSpec) {
                // A new recorder starts this effect again.
                videoSpec = wanted
                return@LaunchedEffect
            }
        }

        var active = true
        /** How many frames had more people than the shot. */
        var more = 0
        var analyzer: FrameReader? = null
        moonByHand = false
        lightByHand = false
        lookOff = false
        look = Grade.PLAIN
        lightIdeas = null
        lightIdea = null
        liveLight.set(Grade.PLAIN, show = false, nowMs = SystemClock.elapsedRealtime())
        meter.now = null
        val light = { meter.now?.ev }
        fun complete(reading: FrameReading) =
            reading.copy(around = reading.around.copy(late = isLate(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)), mirror = useFront, nightMode = currentNight,
                subject = if (mode == CameraMode.GUIDED) shot.spec.subject else Subject.PERSON,
                inHand = mode == CameraMode.GUIDED && useFront && pose?.framing?.inHand == true,
                tilt = level.tilt?.let { if (useFront) it.copy(down = -it.down) else it },
            ))
        val autoLight = AutoLight()
        fun adjustLight(reading: FrameReading) {
            if (!active || taking || countdown > 0 || lightByHand || settings.locked || settings.flash == Flash.ON || currentScan != null || currentApp.tips != TipMode.AUTO) return
            val next = autoLight.update(reading.light, sceneEv(reading.light.ev, settings.exposure, limits), settings.exposure, limits, SystemClock.elapsedRealtime())
            if (next == settings.exposure) return
            val why = when {
                next > settings.exposure && next > 0 -> Txt("The light is behind you", "रोशनी आपके पीछे है")
                next < settings.exposure && next < 0 -> Txt("Your face was too bright", "चेहरे पर रोशनी ज़्यादा थी")
                else -> Txt("The light changed", "रोशनी बदल गई")
            }
            tune(TuneKind.LIGHT, settings.exposure * limits.exposureStep, next * limits.exposureStep, why)
            settings = settings.copy(exposure = next)
        }
        var planner = eye?.let(::LightPlanner)
        var reading = false
        /** The place where the user selected an idea. The idea stays until the light is clearly different. */
        var ideaPlace: Double? = null
        var leftAt = 0L
        /** The shape of the photo, when the app must measure its light now. */
        val measured = {
            if (active && planner != null && !reading && !taking && !lookOff && !currentNight && currentScan == null && currentApp.tips == TipMode.AUTO) settings.shape.ratio else null
        }
        /** Selects the light and the color for this place. It continues during the timer, because a lamp can go off. */
        fun seeLight(seen: FrameReading) {
            val plans = planner
            if (!active || eye == null || plans == null) return
            // The live picture is a mirror for a selfie. Sideways, the places on the screen are different, so a face gets no light of its own there.
            val spots = if (sideways) emptyList() else seen.faces.spotsIn(centered(FRAME, settings.shape.ratio)).map { if (useFront) it.copy(x = 1 - it.x) else it }
            liveLight.follow(spots)
            if (currentNight || currentApp.tips != TipMode.AUTO) {
                // When the light is on again, the app looks at the place from the start.
                planner = LightPlanner(eye)
                lightIdeas = null
                lightIdea = null
                if (!look.plain) {
                    look = Grade.PLAIN
                    liveLight.set(look, show = false, nowMs = SystemClock.elapsedRealtime())
                    tuned = tuned.filter { it.kind != TuneKind.LOOK }
                }
                return
            }
            val picture = seen.picture ?: return
            reading = true
            scope.launch {
                val (light, change) = try {
                    withContext(Dispatchers.Default) { readLight(picture, seen.faces.spotsIn(seen.kept)).let { it to if (lightIdea == null && ideaPlace == null) plans.update(it, SystemClock.elapsedRealtime()) else null } }
                } finally {
                    reading = false
                }
                if (lightIdea != null) {
                    val now = SystemClock.elapsedRealtime()
                    val place = ideaPlace ?: light.frame.also { ideaPlace = it }
                    if (abs(light.frame - place) < 40) leftAt = 0L else if (leftAt == 0L) leftAt = now
                    if (leftAt == 0L || now - leftAt < 900) return@launch
                    lightIdea = null
                }
                if (ideaPlace != null) {
                    // The idea ended. The app looks at the place from the start.
                    ideaPlace = null
                    leftAt = 0L
                    planner = LightPlanner(eye)
                    return@launch
                }
                if (change == null || !active || lookOff) return@launch
                if (taking || currentNight) {
                    // The screen did not show this light, so find it again after the photo.
                    planner = LightPlanner(eye)
                    return@launch
                }
                val before = look
                look = change.look
                if (!change.quiet || lightIdeas == null) {
                    val found = withContext(Dispatchers.Default) { ideasFor(light, change.look) }
                    // The user can select an idea during this work.
                    if (lightIdea != null || lookOff) return@launch
                    lightIdeas = found
                    Log.i("Tune", "IDEAS ${found.title.of(Language.ENGLISH)}: " + found.list.joinToString { "${it.key} ${it.look.words { part -> part.name }}" })
                }
                liveLight.set(look, show = !change.quiet, nowMs = SystemClock.elapsedRealtime())
                if (look.plain) {
                    tuned = tuned.filter { it.kind != TuneKind.LOOK }
                    allGood = !change.quiet && tuned.none { it.active }
                    if (allGood) {
                        delay(if (lightIdeas?.list.isNullOrEmpty()) 1_800 else 9_000)
                        allGood = false
                    }
                } else if (change.quiet && !before.plain) {
                    // The same problem with a different amount: only the numbers change.
                    tuned = tuned.map { if (it.kind == TuneKind.LOOK) it.copy(look = look) else it }
                } else {
                    tune(TuneKind.LOOK, 0f, 1f, change.title, look)
                }
            }
        }
        var smallSince = 0L
        fun guideZoom(reading: FrameReading) {
            val now = SystemClock.elapsedRealtime()
            val wanted = if (taking || useFront || zoomByHand || settings.locked || currentApp.tips != TipMode.AUTO || state.holdProgress > 0f || shot.spec.subject !in PEOPLE || now - tunedAt < 2_700) null
            else poseZoom(reading, shot.spec, settings.zoom, limits)
            if (wanted == null) smallSince = 0L else if (smallSince == 0L) smallSince = now
            if (wanted == null || now - smallSince < 900) return
            smallSince = 0L
            glide = settings.zoom
            tune(TuneKind.ZOOM, settings.zoom, wanted, if (wanted > settings.zoom) Txt("You look small in the frame", "आप फ़्रेम में छोटे दिख रहे हैं") else Txt("You are close now", "अब आप पास हैं"))
            settings = settings.copy(zoom = wanted)
        }
        fun offerTip(raw: FrameReading) {
            if (mode == CameraMode.PHOTO) seeLight(raw)
            if (mode == CameraMode.PHOTO) adjustLight(raw)
            // During the timer the picture stays the same.
            if (!active || taking || countdown > 0 || changed != null || currentScan != null) return
            val reading = complete(raw)
            last = reading
            val ev = sceneEv(meter.now?.ev, settings.exposure, limits)
            val found = picker.update(findTip(mode, reading, settings, limits, meter.now, motion.still, if (currentApp.tips == TipMode.AUTO) picker.done + LIGHT_TIPS else picker.done, sideways), SystemClock.elapsedRealtime(), ev)
            // The color is an edit, so the user always decides.
            if (found?.apply != null && currentApp.tips == TipMode.AUTO && found.kind != TipKind.COLOR) useTip(found, autoApplied = true) else tip = found
        }
        val analysis = ImageAnalysis.Builder().setResolutionSelector(FourByThree).setTargetRotation(level.rotation).build()
        analysisNow = analysis
        if (looking) {
            val place = room ?: RoomScan().also { room = it }
            var sees: Txt? = null
            var seesAt = 0L
            var found = RoomFound()
            if (settings.voice) voice.say(language.pick("Turn around slowly. Show me the place.", "धीरे-धीरे पूरा घूमिए। मुझे जगह दिखाइए।"))
            analyzer = RoomAnalyzer(light) { look ->
                if (active && currentScan is ScanView.Looking) {
                    val degrees = heading.degrees?.let { if (useFront) (it + 180f) % 360f else it }
                    if (degrees != null) place.add(degrees, look)
                    val now = SystemClock.elapsedRealtime()
                    // Keep the words for a moment, so that the user can read them.
                    if (now - seesAt > 1_500) {
                        val late = isLate(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
                        sees = look.describe(late)
                        found = place.found(GUIDES, late)
                        seesAt = now
                    }
                    scan = ScanView.Looking(place.seen, degrees?.let(RoomScan::sectorOf), sees, found)
                }
            }
        } else if (mode == CameraMode.GUIDED) {
            val stopped = memory.stopped()
            val without = Cue.entries.filter { it.name in stopped }.toSet()
            val guide: Guidance = if (pose != null) Coach(shot.spec, without) else Director(shot.spec, without)
            state = Waiting
            guide.auto = currentApp.autoPhoto && shot.spec.subject.takesItself
            director = guide
            var spoken: Txt? = null
            var spokenAt = 0L
            analyzer = FrameAnalyzer(withBody = true, light, measured) { reading ->
                val now = SystemClock.elapsedRealtime()
                if (active && !taking && countdown == 0 && currentScan == null) {
                    if (placing) {
                        val score = placeScore(reading)
                        // Move slowly to the new value, so that the number is easy to read.
                        val calm = place?.let { (it.score * 0.8f + score.score * 0.2f).roundToInt() } ?: score.score
                        place = score.copy(score = calm)
                        bestPlace = maxOf(bestPlace, calm)
                        if (settings.voice && score.tip != spoken && now - spokenAt > 4_000) {
                            spoken = score.tip
                            spokenAt = now
                            voice.say(score.tip.of(language))
                        }
                    } else {
                        val full = complete(reading)
                        last = full
                        seeLight(reading)
                        adjustLight(full)
                        state = guide.update(full, now)
                        guideZoom(full)
                        if (state.speak) {
                            val words = talk.spoken(state, full, shot.spec, pose, currentApp.friend, currentApp.autoPhoto && shot.spec.subject.takesItself)
                            if (settings.voice) voice.say(words.of(language))
                        }
                        // The user does not have to tell the app how many people there are.
                        val count = full.people().size
                        val better = when {
                            fixedShot -> null
                            shot.spec.subject == Subject.PERSON && count == 2 -> Shots.couple
                            (shot.spec.subject == Subject.PERSON || shot.spec.subject == Subject.COUPLE) && count > 2 -> Shots.group
                            else -> null
                        }
                        more = if (better == null) 0 else more + 1
                        if (better != null && more >= 12) {
                            active = false
                            if (settings.voice) voice.say(language.pick("I see $count people.", "$count लोग दिख रहे हैं।"))
                            onShot(better)
                        } else if (state.capture) takePhoto()
                    }
                }
            }
        } else if (mode == CameraMode.PHOTO) {
            val codes = QrAnalyzer { if (active) code = it }
            analyzer = if (app.suggestions) SharedAnalyzer(codes, FrameAnalyzer(withBody = true, light, measured, ::offerTip)) else codes
        } else if (mode == CameraMode.PRO && app.suggestions) {
            analyzer = FrameAnalyzer(withBody = false, light, onReading = ::offerTip)
        } else if (mode == CameraMode.MOON) {
            analyzer = MoonAnalyzer { moon ->
                if (active && !taking) {
                    val plan = planMoon(moon, settings.zoom, settings.pro, settings.exposure, limits, motion.still)
                    moonStep = if (moonByHand && plan.step == MoonStep.ADJUST) MoonStep.READY else plan.step
                    if (!moonByHand) settings = settings.copy(zoom = plan.zoom, pro = plan.pro, exposure = plan.exposure)
                }
            }
        }
        analyzer?.let { analysis.setAnalyzer(ContextCompat.getMainExecutor(context), it) }
        val preview = Preview.Builder().setResolutionSelector(shape).measureLight { meter.now = it }.build()
        preview.surfaceProvider = previewView.surfaceProvider
        val useCases = listOfNotNull(preview, if (mode == CameraMode.VIDEO) videoCapture else capture, analysis.takeIf { analyzer != null }).toTypedArray()

        try {
            provider.unbindAll()
            val bound = provider.bindToLifecycle(owner, selector, *useCases)
            limits = readLimits(bound)
            glide = null
            // The camera starts with its usual light and zoom.
            tuned = tuned.filter { it.kind != TuneKind.LIGHT && it.kind != TuneKind.ZOOM && it.kind != TuneKind.LOOK }
            settings = settings.copy(
                zoom = if (mode == CameraMode.MOON) limits.zoom.endInclusive.coerceAtMost(10f) else 1f.coerceIn(limits.zoom),
                locked = false,
                exposure = if (mode == CameraMode.MOON) limits.exposure.first else 0,
                pro = if (mode == CameraMode.MOON) moonSettings(limits) else ProSettings(),
            )
            camera = bound
            if (mode == CameraMode.VIDEO) {
                if (recording != null && !paused) recording?.resume()
                if (holding && recording == null) startVideo()
            }
            awaitCancellation()
        } catch (error: RuntimeException) {
            // A camera can also fail in ways that only one type of phone has. The app must stay open.
            if (error is CancellationException) throw error
            recording?.stop()
            if (mode == CameraMode.VIDEO && (app.smooth60 || app.steadyVideo || app.videoSize == VideoSize.UHD)) {
                // This phone cannot use these options together. The usual video always works.
                warn(language.pick("This phone cannot do that. Usual video is on.", "यह फ़ोन ऐसा नहीं कर सकता। सामान्य वीडियो चालू है।"))
                onApp(app.copy(videoSize = VideoSize.FULL, smooth60 = false, steadyVideo = false))
                return@LaunchedEffect
            }
            if (raw) {
                // This phone cannot use RAW together with the live checks. Start again without it.
                settings = settings.copy(raw = false)
                return@LaunchedEffect
            }
            problem = language.pick("The camera did not start.", "कैमरा शुरू नहीं हुआ।")
        } finally {
            active = false
            allGood = false
            code = null
            tip = null
            camera = null
            timer?.cancel()
            countdown = 0
            analysis.clearAnalyzer()
            analysisNow = null
            provider.unbind(*useCases)
            analyzer?.close()
        }
    }

    // The photo is always the correct side up, also when the user holds the phone sideways.
    LaunchedEffect(capture, videoCapture, analysisNow) {
        while (true) {
            val rotation = level.rotation
            capture.targetRotation = rotation
            if (recording == null) videoCapture.targetRotation = rotation
            analysisNow?.targetRotation = rotation
            sideways = rotation != Surface.ROTATION_0
            tilt = if (currentApp.level) level.tilt else null
            delay(80)
        }
    }
    val filter = remember(settings.look, mode) { settings.look.takeIf { mode == CameraMode.PHOTO && it != Look.REAL }?.let { Edits().with(it).matrix() } }
    LaunchedEffect(filter, liveLight.able) {
        // The filter is on the live picture too, so the user sees the result before the photo.
        if (liveLight.able) {
            previewView.setLayerType(View.LAYER_TYPE_NONE, null)
            while (true) withFrameMillis { liveLight.step(SystemClock.elapsedRealtime(), filter) }
        } else if (filter != null) {
            previewView.setLayerType(View.LAYER_TYPE_HARDWARE, Paint().apply { colorFilter = ColorMatrixColorFilter(filter) })
        } else {
            previewView.setLayerType(View.LAYER_TYPE_NONE, null)
        }
    }

    // Night mode follows the light that the camera measures.
    LaunchedEffect(camera, mode) {
        val sensor = NightSensor()
        while (camera != null) {
            val now = sensor.update(meter.now?.ev)
            if (now && !dark && mode == CameraMode.GUIDED && settings.voice && settings.night && scan == null) {
                voice.say(language.pick("It is dark. Night mode is on.", "यहाँ अँधेरा है। नाइट मोड चालू है।"))
            }
            dark = now
            delay(400)
        }
    }

    fun showPlan() {
        val plan = room?.plan(shot.spec.takeIf { mode == CameraMode.GUIDED }, isLate(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))) ?: return
        target = plan.best * RoomScan.STEP
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        if (settings.voice) voice.say(plan.items.first().let { "${it.title.of(language)}. ${it.detail.of(language)}" })
        scan = ScanView.Ready(plan)
    }
    LaunchedEffect(scan) { if (scan is ScanView.Looking && room?.complete == true) showPlan() }

    // Shows the way to the best direction, and stops there.
    LaunchedEffect(scan is ScanView.Turning) {
        var good = 0
        var said: Boolean? = null
        while (scan is ScanView.Turning) {
            val left = heading.degrees?.let { turnTo(target, if (selfie) (it + 180f) % 360f else it) }
            good = if (left != null && abs(left) < 14f) good + 1 else 0
            if (good >= 5) {
                scan = ScanView.Turning(0, there = true)
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                if (settings.voice) voice.say(language.pick("Stop. This is the place.", "रुकिए। यही जगह है।"), now = true)
                delay(1_500)
                scan = null
            } else {
                scan = ScanView.Turning(left?.roundToInt(), there = false)
                val right = left?.let { it > 0 }
                if (right != null && right != said && abs(left) >= 14f && settings.voice) {
                    said = right
                    voice.say(if (right) language.pick("Turn right", "दाईं तरफ़ घूमिए") else language.pick("Turn left", "बाईं तरफ़ घूमिए"), now = true)
                }
                delay(100)
            }
        }
    }

    // Each effect sends one value to the camera when that value changes.
    LaunchedEffect(camera, settings.zoom) {
        val control = camera?.cameraControl ?: return@LaunchedEffect
        val to = settings.zoom.coerceIn(limits.zoom)
        val from = glide
        glide = null
        if (from == null) control.setZoomRatio(to) else animate(from.coerceIn(limits.zoom), to, animationSpec = tween(900)) { value, _ -> control.setZoomRatio(value) }
    }
    LaunchedEffect(camera, settings.exposure) {
        if (settings.exposure in limits.exposure) camera?.cameraControl?.setExposureCompensationIndex(settings.exposure)
    }
    LaunchedEffect(camera, settings.pro, settings.locked) { camera?.let { applySettings(it, settings.pro, limits, settings.locked) } }
    LaunchedEffect(camera, mode, settings.flash) {
        if (limits.hasFlash) camera?.cameraControl?.enableTorch(mode == CameraMode.VIDEO && settings.flash == Flash.ON)
    }
    val window = LocalActivity.current?.window
    LaunchedEffect(capture, mode, settings.flash, limits, dark, nightNow) {
        if (limits.screenFlash && window != null) {
            previewView.setScreenFlashWindow(window)
            capture.screenFlash = previewView.screenFlash
        }
        val white = limits.screenFlash && window != null && (settings.flash == Flash.ON || (settings.flash == Flash.AUTO && dark))
        capture.flashMode = when {
            // Night mode takes six photos. Six flashes are not good for anyone.
            nightNow || mode == CameraMode.PRO || mode == CameraMode.MOON -> ImageCapture.FLASH_MODE_OFF
            white -> ImageCapture.FLASH_MODE_SCREEN
            limits.screenFlash -> ImageCapture.FLASH_MODE_OFF
            settings.flash == Flash.ON -> ImageCapture.FLASH_MODE_ON
            settings.flash == Flash.AUTO -> ImageCapture.FLASH_MODE_AUTO
            else -> ImageCapture.FLASH_MODE_OFF
        }
    }

    BackHandler(enabled = scan != null) { scan = null }

    val warnedLight = last?.takeIf { (mode == CameraMode.GUIDED && (state.cue == Cue.REMOVE_LIGHT || state.cue == Cue.FACE_THE_LIGHT)) || tip?.kind == TipKind.LIGHT_BEHIND }
    CameraContent(
        mode = mode,
        shot = shot,
        shots = shots,
        reading = last.takeIf { mode == CameraMode.GUIDED && camera != null },
        guide = pose.takeIf { mode == CameraMode.GUIDED },
        onStep = { (director as? Coach)?.go(it) },
        onNext = { (director as? Coach)?.next() },
        canPose = canPose,
        occasion = occasion,
        onPose = {
            // The direction of the pose, or the best light when the app did not see its place.
            it.direction?.let { sector -> target = sector * RoomScan.STEP }
            scan = ScanView.Turning(null, there = false)
            onShot(it.guide.shot)
        },
        state = state,
        settings = settings,
        limits = limits,
        language = language,
        problem = problem,
        countdown = countdown,
        idea = idea.takeIf { pose == null && app.suggestions && (mode == CameraMode.GUIDED || mode == CameraMode.PHOTO) },
        outline = outline.takeIf { mode == CameraMode.GUIDED },
        lastPhoto = lastPhoto,
        canSwitch = canSwitch,
        suggestions = app.suggestions,
        recording = recording?.let { RecordingState(seconds, paused) },
        code = code,
        busy = busy,
        allGood = allGood,
        tuned = tuned,
        lightIdeas = lightIdeas,
        lightIdea = lightIdea,
        onLightIdea = ::useLight,
        onUndo = ::undo,
        // In the photo mode the sign shows an automatic change. The other modes use the card.
        tip = if (changed != null) changed?.first.takeIf { mode != CameraMode.PHOTO } else tip.takeIf { code == null },
        tipDone = changed != null,
        friend = app.friend,
        place = place.takeIf { placing },
        bestPlace = bestPlace,
        cueText = last?.takeIf { mode == CameraMode.GUIDED }?.let { talk.line(state, it, app.friend, app.autoPhoto && it.around.subject.takesItself).of(language) },
        autoPhoto = app.autoPhoto,
        dark = dark,
        mark = warnedLight?.takeIf { !sideways }?.light?.spot?.let { Offset(if (selfie) 1f - it.x else it.x, it.y) },
        canScan = heading.available,
        app = app,
        tilt = tilt,
        sideways = sideways,
        onApp = onApp,
        onSnapshot = ::takeSnapshot,
        onLock = { point ->
            if (settings.pro.focus == null) {
                val spot = previewView.meteringPointFactory.createPoint(point.x * previewView.width, point.y * previewView.height)
                val done = camera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(spot).disableAutoCancel().build())
                done?.addListener({
                    settings = settings.copy(locked = true)
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }, ContextCompat.getMainExecutor(context))
            }
        },
        scan = scan,
        onAutoPhoto = {
            director?.auto = it
            onApp(app.copy(autoPhoto = it))
        },
        onScan = { action ->
            when (action) {
                ScanAction.START -> if (scan is ScanView.Looking) scan = null else {
                    val new = RoomScan()
                    room = new
                    tip = null
                    scan = ScanView.Looking(new.seen, null, null)
                }
                ScanAction.FINISH -> showPlan()
                ScanAction.TURN -> scan = ScanView.Turning(null, there = false)
                ScanAction.CLOSE -> scan = null
            }
        },
        moon = moonStep,
        onTipOption = ::applyTipOption,
        onAskNext = {
            changed?.first?.let { memory.answer(it.kind.name, accepted = true) }
            changed = null
            onApp(app.copy(tips = TipMode.ASK))
        },
        onTip = { yes ->
            val (used, before) = changed ?: (tip to null)
            if (before != null && used != null) {
                // Undo reverts the auto-applied setting and suppresses that tip for this session.
                if (!yes) {
                    settings = before
                    picker.finish(used.kind, accepted = false)
                }
                memory.answer(used.kind.name, accepted = yes)
                changed = null
            } else if (used != null) {
                if (yes) {
                    useTip(used)
                } else {
                    memory.answer(used.kind.name, accepted = false)
                    picker.finish(used.kind, accepted = false)
                    tip = null
                }
            }
        },
        onSkip = {
            director?.skip(state.cue)
            memory.answer(state.cue.name, accepted = false)
        },
        onFriend = {
            onApp(app.copy(friend = !app.friend))
            // A friend uses the better camera, on the back.
            if (!app.friend) frontCamera = false
        },
        onPlace = { start ->
            placing = start
            place = null
            bestPlace = 0
        },
        onMode = onMode,
        onShot = onShot,
        onSettings = {
            if (settings.voice && !it.voice) voice.stop()
            // Ask for the microphone again when the user turns the sound on.
            if (it.mic && !settings.mic && !micGranted) micAsked = false
            if (it.exposure != settings.exposure) {
                // The user sets the light. The app then leaves all of it alone.
                lightByHand = true
                lightIdea = null
                undo(TuneKind.LOOK)
            }
            if (it.zoom != settings.zoom) {
                zoomByHand = true
                picker.finish(TipKind.ZOOM)
            }
            // The sign shows only what the app changed.
            tuned = tuned.filter { one ->
                when (one.kind) {
                    TuneKind.LIGHT -> it.exposure == settings.exposure
                    TuneKind.ZOOM -> it.zoom == settings.zoom
                    TuneKind.SHAPE -> it.shape == settings.shape
                    TuneKind.FLASH -> it.flash == settings.flash
                    TuneKind.COLOR -> it.look == settings.look
                    TuneKind.LOOK -> true
                }
            }
            if (it.shape != settings.shape) {
                autoShape = false
                picker.finish(TipKind.TALL)
            }
            if (settings.voice != it.voice || settings.grid != it.grid) onApp(app.copy(voice = it.voice, grid = it.grid))
            if (mode == CameraMode.MOON && (it.zoom != settings.zoom || it.exposure != settings.exposure)) moonByHand = true
            settings = it
        },
        onIdea = {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            idea = quickIdeas(hour, shot, count = 1, turn = ideaTurn++).firstOrNull()
        },
        onIdeaClose = { idea = null },
        onSuggestions = { on ->
            onApp(app.copy(tips = if (on) TipMode.AUTO else TipMode.OFF))
            if (!on) {
                idea = null
                voice.stop()
                if (mode == CameraMode.GUIDED) onMode(CameraMode.PHOTO)
            }
        },
        onFocus = { point ->
            // A manual focus stays where the user put it. A tap also removes the lock.
            if (settings.locked) settings = settings.copy(locked = false)
            if (settings.pro.focus == null) {
                val spot = previewView.meteringPointFactory.createPoint(point.x * previewView.width, point.y * previewView.height)
                camera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(spot).build())
            }
        },
        onClose = onClose,
        onSwitch = {
            if (recording != null && videoSpec.oneCamera) {
                warn(language.pick("4K and 60 fps use one camera. Stop the video first.", "4K और 60 fps में एक ही कैमरा चलता है। पहले वीडियो रोकिए।"))
            } else {
                // No sound without a picture: the video pauses until the other camera is ready.
                recording?.pause()
                frontCamera = !frontCamera
                if (mode == CameraMode.GUIDED) cameras.edit { putBoolean(shot.id, frontCamera) }
            }
        },
        onShutter = ::shutter,
        onHold = { start ->
            if (!start && bursting) {
                bursting = false
            } else if (start && mode == CameraMode.PHOTO && app.holdBurst && countdown == 0) {
                startBurst()
            } else if (start && mode == CameraMode.PHOTO && countdown == 0 && !taking) {
                if (!micGranted && !micAsked) {
                    micQuestion.launch(Manifest.permission.RECORD_AUDIO)
                } else {
                    holding = true
                    onMode(CameraMode.VIDEO)
                }
            } else if (!start && holding) {
                holding = false
                val video = recording
                if (video != null) {
                    backToPhoto = true
                    video.stop()
                } else {
                    onMode(CameraMode.PHOTO)
                }
            }
        },
        onPause = {
            if (paused) recording?.resume() else recording?.pause()
            paused = !paused
        },
        onCode = { openCode(context, it) },
        onLastPhoto = onLastPhoto,
    ) { modifier -> AndroidView({ previewView }, modifier) }
}

/** Takes one photo and waits until the file is complete. [raw] also gets the data of the sensor. */
private suspend fun ImageCapture.save(executor: Executor, file: File, raw: File? = null, details: ImageCapture.Metadata = ImageCapture.Metadata()): Unit = suspendCancellableCoroutine { next ->
    var left = if (raw == null) 1 else 2
    val callback = object : ImageCapture.OnImageSavedCallback {
        override fun onImageSaved(results: ImageCapture.OutputFileResults) {
            if (--left == 0 && next.isActive) next.resume(Unit)
        }

        override fun onError(exception: ImageCaptureException) {
            if (next.isActive) next.resumeWithException(exception)
        }
    }
    val options = ImageCapture.OutputFileOptions.Builder(file).setMetadata(details).build()
    if (raw == null) takePicture(options, executor, callback) else takePicture(ImageCapture.OutputFileOptions.Builder(raw).build(), options, executor, callback)
}

/** Changes a new photo in its file: a filter or the square shape. */
private fun File.repaint(edits: Edits) {
    val photo = ImageDecoder.decodeBitmap(ImageDecoder.createSource(this)) { decoder, _, _ -> decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE }
    val done = photo.applyEdits(edits)
    val saved = outputStream().use { done.compress(Bitmap.CompressFormat.JPEG, 95, it) }
    done.recycle()
    if (!saved) throw IOException("Cannot write the photo")
}

/** The last area that the phone knows. The user allows this in the settings. */
private fun lastPlace(context: Context): Location? {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return null
    val manager = context.getSystemService(LocationManager::class.java)
    return manager.getProviders(true).mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.time }
}

private val Waiting = DirectorState(Cue.FIND_FACE, 0f, speak = false, capture = false)

/** Opens a link or a payment in its app. Copies all other text. */
private fun openCode(context: Context, code: String) {
    if (codeKind(code) != CodeKind.TEXT) {
        try {
            return context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(code.trim())))
        } catch (_: ActivityNotFoundException) {
            // No app can open it. Copy the text.
        }
    }
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(null, code))
}

/** The shape of an upright camera frame. */
private const val FRAME = 3f / 4f

private val Tall = ResolutionSelector.Builder()
    .setAspectRatioStrategy(AspectRatioStrategy(AspectRatio.RATIO_16_9, AspectRatioStrategy.FALLBACK_RULE_AUTO))
    .build()

private val FourByThree = ResolutionSelector.Builder()
    .setAspectRatioStrategy(AspectRatioStrategy(AspectRatio.RATIO_4_3, AspectRatioStrategy.FALLBACK_RULE_AUTO))
    .build()
