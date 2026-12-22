package com.aayanrehman.realphotostudio.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aayanrehman.realphotostudio.camera.CameraLimits
import com.aayanrehman.realphotostudio.camera.CodeKind
import com.aayanrehman.realphotostudio.camera.FrameAnalyzer
import com.aayanrehman.realphotostudio.camera.ProSettings
import com.aayanrehman.realphotostudio.camera.QrAnalyzer
import com.aayanrehman.realphotostudio.camera.VolumeShutter
import com.aayanrehman.realphotostudio.camera.applySettings
import com.aayanrehman.realphotostudio.camera.codeKind
import com.aayanrehman.realphotostudio.camera.moonSettings
import com.aayanrehman.realphotostudio.camera.readLimits
import com.aayanrehman.realphotostudio.director.Cue
import com.aayanrehman.realphotostudio.director.Director
import com.aayanrehman.realphotostudio.director.DirectorState
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.director.Voice
import com.aayanrehman.realphotostudio.shoot.AppSettings
import com.aayanrehman.realphotostudio.shoot.COPY_SHOT_ID
import com.aayanrehman.realphotostudio.shoot.Idea
import com.aayanrehman.realphotostudio.shoot.Shot
import com.aayanrehman.realphotostudio.shoot.quickIdeas
import java.io.File
import java.util.Calendar
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun CameraScreen(
    mode: CameraMode,
    shot: Shot,
    shots: List<Shot>,
    firstIdea: Idea?,
    reference: File?,
    lastPhoto: File?,
    output: File,
    app: AppSettings,
    onApp: (AppSettings) -> Unit,
    onMode: (CameraMode) -> Unit,
    onShot: (Shot) -> Unit,
    onClose: () -> Unit,
    onLastPhoto: () -> Unit,
    onPhoto: (CameraMode) -> Unit,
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
        LiveCamera(mode, shot, shots, firstIdea, reference, lastPhoto, output, app, onApp, onMode, onShot, onClose, onLastPhoto, onPhoto, onVideo)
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
    reference: File?,
    lastPhoto: File?,
    output: File,
    app: AppSettings,
    onApp: (AppSettings) -> Unit,
    onMode: (CameraMode) -> Unit,
    onShot: (Shot) -> Unit,
    onClose: () -> Unit,
    onLastPhoto: () -> Unit,
    onPhoto: (CameraMode) -> Unit,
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
    var frontCamera by rememberSaveable { mutableStateOf(mode == CameraMode.GUIDED) }
    var settings by remember { mutableStateOf(CameraSettings(voice = app.voice)) }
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
            scaleType = PreviewView.ScaleType.FIT_CENTER
        }
    }
    val shape = if (mode == CameraMode.VIDEO || (mode == CameraMode.PHOTO && settings.tall)) Tall else FourByThree
    val capture = remember(shape) {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setResolutionSelector(shape)
            .build()
    }
    // One recorder for both cameras. This lets a video continue when the user changes the camera.
    val videoCapture = remember {
        val quality = QualitySelector.fromOrderedList(
            listOf(Quality.FHD, Quality.HD, Quality.SD), FallbackStrategy.lowerQualityOrHigherThan(Quality.SD),
        )
        VideoCapture.Builder(Recorder.Builder().setQualitySelector(quality).build())
            .setMirrorMode(MirrorMode.MIRROR_MODE_ON_FRONT_ONLY)
            .build()
    }
    val voice = remember(language) { Voice(context, language) }
    DisposableEffect(voice) { onDispose { voice.close() } }

    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    fun takePhoto() {
        if (taking || camera == null) return
        taking = true
        val takenIn = currentMode
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        capture.takePicture(
            ImageCapture.OutputFileOptions.Builder(output).build(),
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(results: ImageCapture.OutputFileResults) {
                    currentOnPhoto(takenIn)
                    taking = false
                }

                override fun onError(exception: ImageCaptureException) {
                    problem = language.pick("The photo did not save. Try again.", "फ़ोटो सेव नहीं हुई। फिर कोशिश कीजिए।")
                    taking = false
                    attempt++
                }
            },
        )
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
        timer = scope.launch {
            for (second in settings.timer downTo 1) {
                countdown = second
                delay(1_000)
            }
            countdown = 0
            fire()
        }
    }

    // A volume button is also a shutter. In Guided mode it changes the volume of the voice.
    DisposableEffect(mode, shape) {
        VolumeShutter.onPress = if (mode == CameraMode.GUIDED) null else ::shutter
        onDispose { VolumeShutter.onPress = null }
    }

    LaunchedEffect(mode, shape, frontCamera, attempt, shot.id, language) {
        // After a failed photo, show the message for a short time. Then start again.
        if (problem != null) {
            delay(2_500)
            problem = null
        }
        state = Waiting
        val provider = try {
            ProcessCameraProvider.awaitInstance(context)
        } catch (_: IllegalStateException) {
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
        val useFront = !hasBack || (hasFront && frontCamera && mode != CameraMode.MOON)
        val selector = if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA

        var active = true
        var analyzer: AutoCloseable? = null
        val analysis = ImageAnalysis.Builder().setResolutionSelector(FourByThree).build()
        if (mode == CameraMode.GUIDED) {
            val director = Director(shot.spec)
            val faces = FrameAnalyzer { reading ->
                if (active && !taking && countdown == 0) {
                    state = director.update(reading, SystemClock.elapsedRealtime())
                    if (state.speak && settings.voice) voice.say(state.cue.text(language))
                    if (state.capture) takePhoto()
                }
            }
            analysis.setAnalyzer(ContextCompat.getMainExecutor(context), faces)
            analyzer = faces
        } else if (mode == CameraMode.PHOTO) {
            val codes = QrAnalyzer { if (active) code = it }
            analysis.setAnalyzer(ContextCompat.getMainExecutor(context), codes)
            analyzer = codes
        }
        val preview = Preview.Builder().setResolutionSelector(shape).build()
        preview.surfaceProvider = previewView.surfaceProvider
        val useCases = listOfNotNull(preview, if (mode == CameraMode.VIDEO) videoCapture else capture, analysis.takeIf { analyzer != null }).toTypedArray()

        try {
            provider.unbindAll()
            val bound = provider.bindToLifecycle(owner, selector, *useCases)
            limits = readLimits(bound)
            settings = settings.copy(
                zoom = if (mode == CameraMode.MOON) limits.zoom.endInclusive.coerceAtMost(10f) else 1f.coerceIn(limits.zoom),
                exposure = if (mode == CameraMode.MOON) limits.exposure.first else 0,
                pro = if (mode == CameraMode.MOON) moonSettings(limits) else ProSettings(),
            )
            camera = bound
            if (mode == CameraMode.VIDEO) {
                if (recording != null && !paused) recording?.resume()
                if (holding && recording == null) startVideo()
            }
            awaitCancellation()
        } catch (_: IllegalArgumentException) {
            recording?.stop()
            problem = language.pick("The camera did not start.", "कैमरा शुरू नहीं हुआ।")
        } finally {
            active = false
            code = null
            camera = null
            timer?.cancel()
            countdown = 0
            analysis.clearAnalyzer()
            provider.unbind(*useCases)
            analyzer?.close()
        }
    }

    // Each effect sends one value to the camera when that value changes.
    LaunchedEffect(camera, settings.zoom) { camera?.cameraControl?.setZoomRatio(settings.zoom.coerceIn(limits.zoom)) }
    LaunchedEffect(camera, settings.exposure) {
        if (settings.exposure in limits.exposure) camera?.cameraControl?.setExposureCompensationIndex(settings.exposure)
    }
    LaunchedEffect(camera, settings.pro) { camera?.let { applySettings(it, settings.pro, limits) } }
    LaunchedEffect(camera, mode, settings.flash) {
        if (limits.hasFlash) camera?.cameraControl?.enableTorch(mode == CameraMode.VIDEO && settings.flash == Flash.ON)
    }
    LaunchedEffect(capture, mode, settings.flash) {
        capture.flashMode = when {
            mode == CameraMode.PRO || mode == CameraMode.MOON -> ImageCapture.FLASH_MODE_OFF
            settings.flash == Flash.ON -> ImageCapture.FLASH_MODE_ON
            settings.flash == Flash.AUTO -> ImageCapture.FLASH_MODE_AUTO
            else -> ImageCapture.FLASH_MODE_OFF
        }
    }

    CameraContent(
        mode = mode,
        shot = shot,
        shots = shots,
        state = state,
        settings = settings,
        limits = limits,
        language = language,
        problem = problem,
        countdown = countdown,
        idea = idea.takeIf { app.suggestions && (mode == CameraMode.GUIDED || mode == CameraMode.PHOTO) },
        reference = reference.takeIf { mode == CameraMode.GUIDED && shot.id == COPY_SHOT_ID },
        lastPhoto = lastPhoto,
        canSwitch = canSwitch,
        suggestions = app.suggestions,
        recording = recording?.let { RecordingState(seconds, paused) },
        code = code,
        onMode = onMode,
        onShot = onShot,
        onSettings = {
            if (settings.voice && !it.voice) voice.stop()
            // Ask for the microphone again when the user turns the sound on.
            if (it.mic && !settings.mic && !micGranted) micAsked = false
            if (settings.voice != it.voice) onApp(app.copy(voice = it.voice))
            settings = it
        },
        onIdea = {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            idea = quickIdeas(hour, shot, count = 1, turn = ideaTurn++).firstOrNull()
        },
        onIdeaClose = { idea = null },
        onSuggestions = { on ->
            onApp(app.copy(suggestions = on))
            if (!on) {
                idea = null
                voice.stop()
                if (mode == CameraMode.GUIDED) onMode(CameraMode.PHOTO)
            }
        },
        onFocus = { point ->
            // A manual focus stays where the user put it.
            if (settings.pro.focus == null) {
                val spot = previewView.meteringPointFactory.createPoint(point.x * previewView.width, point.y * previewView.height)
                camera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(spot).build())
            }
        },
        onClose = onClose,
        onSwitch = {
            // No sound without a picture: the video pauses until the other camera is ready.
            recording?.pause()
            frontCamera = !frontCamera
        },
        onShutter = ::shutter,
        onHold = { start ->
            if (start && mode == CameraMode.PHOTO && countdown == 0 && !taking) {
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

private val Tall = ResolutionSelector.Builder()
    .setAspectRatioStrategy(AspectRatioStrategy(AspectRatio.RATIO_16_9, AspectRatioStrategy.FALLBACK_RULE_AUTO))
    .build()

private val FourByThree = ResolutionSelector.Builder()
    .setAspectRatioStrategy(AspectRatioStrategy(AspectRatio.RATIO_4_3, AspectRatioStrategy.FALLBACK_RULE_AUTO))
    .build()
