package com.aayanrehman.realphotostudio.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.AspectRatio
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aayanrehman.realphotostudio.camera.FrameAnalyzer
import com.aayanrehman.realphotostudio.director.Cue
import com.aayanrehman.realphotostudio.director.Director
import com.aayanrehman.realphotostudio.director.DirectorState
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.director.Voice
import com.aayanrehman.realphotostudio.shoot.Shot
import java.io.File
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay

@Composable
fun CameraScreen(shot: Shot, output: File, language: Language, onClose: () -> Unit, onPhoto: () -> Unit) {
    val context = LocalContext.current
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
        LiveDirector(shot, output, language, onClose, onPhoto)
        return
    }

    LaunchedEffect(Unit) { if (!asked) launcher.launch(Manifest.permission.CAMERA) }
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(24.dp),
        Arrangement.Bottom,
    ) {
        Text(
            language.pick("The director needs your camera.", "निर्देशन के लिए कैमरा चाहिए।"),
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

@Composable
private fun LiveDirector(shot: Shot, output: File, language: Language, onClose: () -> Unit, onPhoto: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val currentOnPhoto by rememberUpdatedState(onPhoto)

    var frontCamera by rememberSaveable { mutableStateOf(true) }
    var canSwitch by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var problem by remember { mutableStateOf<String?>(null) }
    var taking by remember { mutableStateOf(false) }
    var voiceOn by rememberSaveable { mutableStateOf(true) }
    var state by remember { mutableStateOf(DirectorState(Cue.FIND_FACE, 0f, speak = false, capture = false)) }

    val previewView = remember { PreviewView(context).apply {
            // The glass can blur the live preview only in this mode.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FIT_CENTER
        } }
    val capture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setResolutionSelector(FourByThree)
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
        if (taking) return
        taking = true
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        capture.takePicture(
            ImageCapture.OutputFileOptions.Builder(output).build(),
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(results: ImageCapture.OutputFileResults) = currentOnPhoto()

                override fun onError(exception: ImageCaptureException) {
                    problem = language.pick("The photo did not save. Try again.", "फ़ोटो सेव नहीं हुई। फिर कोशिश कीजिए।")
                    taking = false
                    attempt++
                }
            },
        )
    }

    LaunchedEffect(frontCamera, attempt, shot.id, language) {
        // After a failed photo, show the message for a short time. Then start again.
        if (problem != null) {
            delay(2_500)
            problem = null
        }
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
        canSwitch = hasFront && hasBack
        val selector = if ((frontCamera && hasFront) || !hasBack) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }

        val director = Director(shot.spec)
        var active = true
        val analyzer = FrameAnalyzer { reading ->
            if (active && !taking) {
                state = director.update(reading, SystemClock.elapsedRealtime())
                if (state.speak && voiceOn) voice.say(state.cue.text(language))
                if (state.capture) takePhoto()
            }
        }
        val analysis = ImageAnalysis.Builder().setResolutionSelector(FourByThree).build()
        analysis.setAnalyzer(ContextCompat.getMainExecutor(context), analyzer)
        val preview = Preview.Builder().setResolutionSelector(FourByThree).build()
        preview.surfaceProvider = previewView.surfaceProvider

        try {
            provider.unbindAll()
            provider.bindToLifecycle(owner, selector, preview, analysis, capture)
            awaitCancellation()
        } catch (_: IllegalArgumentException) {
            problem = language.pick("The camera did not start.", "कैमरा शुरू नहीं हुआ।")
        } finally {
            active = false
            analysis.clearAnalyzer()
            provider.unbind(preview, analysis, capture)
            analyzer.close()
        }
    }

    CameraContent(
        shot = shot,
        state = state,
        problem = problem,
        language = language,
        voiceOn = voiceOn,
        canSwitch = canSwitch,
        onClose = onClose,
        onVoice = {
            voiceOn = !voiceOn
            if (!voiceOn) voice.stop()
        },
        onSwitch = { frontCamera = !frontCamera },
        onShutter = ::takePhoto,
    ) { modifier -> AndroidView({ previewView }, modifier) }
}

private val FourByThree = ResolutionSelector.Builder()
    .setAspectRatioStrategy(AspectRatioStrategy(AspectRatio.RATIO_4_3, AspectRatioStrategy.FALLBACK_RULE_AUTO))
    .build()
