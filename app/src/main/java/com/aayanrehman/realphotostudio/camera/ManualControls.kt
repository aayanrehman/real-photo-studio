package com.aayanrehman.realphotostudio.camera

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.video.Quality
import androidx.camera.video.Recorder
import com.aayanrehman.realphotostudio.shoot.Txt
import com.aayanrehman.realphotostudio.shoot.VideoSize
import kotlin.math.abs
import kotlin.math.log2

/** What this camera can do. Low-cost phones often have no manual control: then [iso] and [shutter] are null. */
data class CameraLimits(
    val zoom: ClosedFloatingPointRange<Float> = 1f..1f,
    val exposure: IntRange = 0..0,
    val hasFlash: Boolean = false,
    val iso: IntRange? = null,
    val shutter: LongRange? = null,
    /** The nearest focus distance in diopters (1 / meters). Zero means that the focus is fixed. */
    val nearestFocus: Float = 0f,
    /** True when the phone can also save the RAW data of the sensor. */
    val raw: Boolean = false,
    /** The front camera has no flash on most phones. The screen becomes white instead. */
    val screenFlash: Boolean = false,
    val videoSizes: Set<VideoSize> = setOf(VideoSize.HD, VideoSize.FULL),
    val smooth60: Boolean = false,
    val steadyVideo: Boolean = false,
    /** Size of one exposure compensation step in EV (from Camera2). */
    val exposureStep: Float = 1f / 3f,
) {
    val anyFlash: Boolean get() = hasFlash || screenFlash
    val manual: Boolean get() = iso != null && shutter != null
}

/** Values that the user sets. Null means automatic. */
data class ProSettings(
    val iso: Int? = null,
    val shutter: Long? = null,
    /** 0 is far away. 1 is the nearest distance. */
    val focus: Float? = null,
    val whiteBalance: Int? = null,
)

data class ProStep(val label: Txt, val apply: (ProSettings) -> ProSettings)

/** One manual control. [explain] tells a beginner what the control does. */
enum class ProControl(val title: Txt, val explain: Txt) {
    ISO(Txt("ISO", "ISO"), Txt("Higher is brighter, but adds grain.", "ज़्यादा ISO से रोशनी बढ़ती है, पर दाने आते हैं।")),
    SHUTTER(Txt("Shutter", "शटर"), Txt("Faster stops movement. Slower lets in more light.", "तेज़ शटर हलचल रोकता है। धीमा ज़्यादा रोशनी लेता है।")),
    FOCUS(Txt("Focus", "फ़ोकस"), Txt("Choose what is sharp: far or near.", "क्या साफ़ दिखे: दूर या पास।")),
    COLOR(Txt("Color", "रंग"), Txt("Match the color to the light around you.", "रंग को आसपास की रोशनी से मिलाइए।"));

    /** The first step is always automatic. A control with one step cannot be changed on this phone. */
    fun steps(limits: CameraLimits): List<ProStep> = when (this) {
        ISO -> listOf(ProStep(Auto) { it.copy(iso = null) }) +
            if (!limits.manual) emptyList() else IsoStops.filter { it in limits.iso!! }.map { value -> step("$value") { it.copy(iso = value) } }

        SHUTTER -> listOf(ProStep(Auto) { it.copy(shutter = null) }) +
            if (!limits.manual) emptyList() else ShutterStops.filter { it in limits.shutter!! }
                .map { time -> step(if (time >= SECOND) "${time / SECOND} s" else "1/${SECOND / time}") { it.copy(shutter = time) } }

        FOCUS -> listOf(ProStep(Auto) { it.copy(focus = null) }) +
            if (!limits.manual || limits.nearestFocus <= 0f) emptyList() else (0..10).map { index ->
                val label = when (index) {
                    0 -> Txt("Far", "दूर")
                    10 -> Txt("Near", "पास")
                    else -> Txt("$index", "$index")
                }
                ProStep(label) { it.copy(focus = index / 10f) }
            }

        COLOR -> listOf(
            ProStep(Auto) { it.copy(whiteBalance = null) },
            ProStep(Txt("Lamp", "लैंप")) { it.copy(whiteBalance = CameraMetadata.CONTROL_AWB_MODE_INCANDESCENT) },
            ProStep(Txt("Tube light", "ट्यूब लाइट")) { it.copy(whiteBalance = CameraMetadata.CONTROL_AWB_MODE_FLUORESCENT) },
            ProStep(Txt("Sun", "धूप")) { it.copy(whiteBalance = CameraMetadata.CONTROL_AWB_MODE_DAYLIGHT) },
            ProStep(Txt("Cloudy", "बादल")) { it.copy(whiteBalance = CameraMetadata.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT) },
        )
    }

    fun selected(steps: List<ProStep>, pro: ProSettings): Int = steps.indexOfFirst { it.apply(pro) == pro }.coerceAtLeast(0)
}

private val Auto = Txt("Auto", "ऑटो")
private val IsoStops = listOf(50, 100, 200, 400, 800, 1600, 3200, 6400)
private const val SECOND = 1_000_000_000L
private val ShutterStops = listOf(4000L, 2000L, 1000L, 500L, 250L, 125L, 60L, 30L, 15L, 8L, 4L).map { SECOND / it } + listOf(SECOND, SECOND * 2, SECOND * 4)
private fun step(label: String, apply: (ProSettings) -> ProSettings) = ProStep(Txt(label, label), apply)

/**
 * The moon is a sunlit object, so it needs a short exposure and a far focus.
 * Automatic exposure sees a dark sky and makes the moon a white spot.
 */
fun moonSettings(limits: CameraLimits): ProSettings {
    val iso = limits.iso
    val shutter = limits.shutter
    if (iso == null || shutter == null) return ProSettings()
    return ProSettings(iso = 100.coerceIn(iso), shutter = (SECOND / 250).coerceIn(shutter), focus = if (limits.nearestFocus > 0f) 0f else null)
}

/** The light that the automatic camera found. [product] is ISO x shutter time in nanoseconds. */
data class Metered(val product: Double, val aperture: Float) {
    /** The exposure value at ISO 100. It tells how much light the place has. */
    val ev: Float get() = log2(aperture * aperture * 100.0 * SECOND / product).toFloat()
}

/** A type of place, with the usual settings of a photographer for it. */
enum class Scene(val title: Txt, val reason: Txt) {
    OUTDOOR(Txt("Settings for daylight", "दिन की रोशनी की सेटिंग"), Txt("Much light: low ISO, fast shutter.", "रोशनी ज़्यादा है: कम ISO, तेज़ शटर।")),
    PORTRAIT(Txt("Settings for a portrait indoors", "घर के अंदर पोर्ट्रेट की सेटिंग"), Txt("A face in room light: 1/125 keeps it sharp.", "कमरे की रोशनी में चेहरा: 1/125 से साफ़ रहेगा।")),
    LOW_LIGHT(Txt("Settings for low light", "कम रोशनी की सेटिंग"), Txt("Little light: 1/30 and a higher ISO. Hold still.", "रोशनी कम है: 1/30 और ज़्यादा ISO। हिलिए मत।")),
    NIGHT_SKY(Txt("Settings for the night sky", "रात के आसमान की सेटिंग"), Txt("Dark, and the phone is still: 4 s, far focus.", "अँधेरा है और फ़ोन स्थिर है: 4 सेकंड, दूर फ़ोकस।"));

    fun settings(light: Metered, limits: CameraLimits): ProSettings {
        val isoRange = limits.iso ?: return ProSettings()
        val shutterRange = limits.shutter ?: return ProSettings()
        val isos = IsoStops.filter { it in isoRange }.ifEmpty { return ProSettings() }
        val times = ShutterStops.filter { it in shutterRange }.ifEmpty { return ProSettings() }
        fun nearIso(value: Double) = isos.minBy { abs(log2(it / value)) }
        fun nearTime(value: Double) = times.minBy { abs(log2(it / value)) }
        // The product stays the same, so the photo keeps the correct brightness.
        fun with(time: Double, slowestIso: Int): ProSettings {
            val iso = nearIso((light.product / time).coerceAtMost(slowestIso.toDouble()))
            return ProSettings(iso = iso, shutter = nearTime(light.product / iso))
        }
        return when (this) {
            OUTDOOR -> isos.first().let { low ->
                val time = light.product / low
                if (time <= SECOND / 250.0) ProSettings(iso = low, shutter = nearTime(time)) else with(SECOND / 250.0, 800)
            }
            PORTRAIT -> with(SECOND / 125.0, 1600)
            LOW_LIGHT -> with(SECOND / 30.0, 3200)
            NIGHT_SKY -> ProSettings(iso = nearIso(1600.0), shutter = times.last(), focus = if (limits.nearestFocus > 0f) 0f else null)
        }
    }
}

fun sceneFor(light: Metered, faces: Int, still: Boolean?): Scene? = when {
    light.ev < -1f && still == true -> Scene.NIGHT_SKY
    light.ev < 4f -> Scene.LOW_LIGHT
    light.ev >= 11f -> Scene.OUTDOOR
    faces > 0 -> Scene.PORTRAIT
    else -> null
}

fun canSaveRaw(info: CameraInfo): Boolean =
    ImageCapture.OUTPUT_FORMAT_RAW_JPEG in ImageCapture.getImageCaptureCapabilities(info).supportedOutputFormats

/** Tells [onLight] how much light the camera measures. Android calls it for each frame, on a different thread. */
@OptIn(ExperimentalCamera2Interop::class)
fun Preview.Builder.measureLight(onLight: (Metered) -> Unit): Preview.Builder {
    Camera2Interop.Extender(this).setSessionCaptureCallback(object : CameraCaptureSession.CaptureCallback() {
        override fun onCaptureCompleted(session: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult) {
            val iso = result.get(CaptureResult.SENSOR_SENSITIVITY) ?: return
            val time = result.get(CaptureResult.SENSOR_EXPOSURE_TIME) ?: return
            val boost = result.get(CaptureResult.CONTROL_POST_RAW_SENSITIVITY_BOOST) ?: 100
            if (iso > 0 && time > 0) onLight(Metered(iso * (boost / 100.0) * time, result.get(CaptureResult.LENS_APERTURE)?.takeIf { it > 0f } ?: 1.8f))
        }
    })
    return this
}

@OptIn(ExperimentalCamera2Interop::class)
fun readLimits(camera: Camera): CameraLimits {
    val info = camera.cameraInfo
    val zoom = info.zoomState.value
    val camera2 = Camera2CameraInfo.from(info)
    val manual = camera2.getCameraCharacteristic(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
        ?.contains(CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR) == true
    val iso = camera2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
    val shutter = camera2.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
    val exposure = info.exposureState
    val video = Recorder.getVideoCapabilities(info)
    val sizes = video.getSupportedQualities(DynamicRange.SDR)
    return CameraLimits(
        zoom = if (zoom == null) 1f..1f else zoom.minZoomRatio..zoom.maxZoomRatio,
        exposure = if (exposure.isExposureCompensationSupported) {
            exposure.exposureCompensationRange.lower..exposure.exposureCompensationRange.upper
        } else {
            0..0
        },
        exposureStep = if (exposure.isExposureCompensationSupported) {
            exposure.exposureCompensationStep.toFloat().takeIf { it > 0f } ?: (1f / 3f)
        } else {
            1f / 3f
        },
        hasFlash = info.hasFlashUnit(),
        iso = if (manual && iso != null) iso.lower..iso.upper else null,
        shutter = if (manual && shutter != null) shutter.lower..shutter.upper else null,
        raw = canSaveRaw(info),
        screenFlash = !info.hasFlashUnit() && info.lensFacing == CameraSelector.LENS_FACING_FRONT,
        videoSizes = buildSet {
            if (Quality.HD in sizes) add(VideoSize.HD)
            if (Quality.FHD in sizes) add(VideoSize.FULL)
            if (Quality.UHD in sizes) add(VideoSize.UHD)
        },
        smooth60 = info.supportedFrameRateRanges.any { it.upper >= 60 },
        steadyVideo = video.isStabilizationSupported,
        nearestFocus = camera2.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f,
    )
}

@OptIn(ExperimentalCamera2Interop::class)
fun applySettings(camera: Camera, pro: ProSettings, limits: CameraLimits, locked: Boolean = false) {
    val options = CaptureRequestOptions.Builder()
    if (locked) {
        options.setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, true)
        options.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, true)
    }
    if (limits.manual && (pro.iso != null || pro.shutter != null)) {
        // Android sets ISO and shutter together or not at all. A usual value fills the one that is missing.
        options.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_OFF)
        options.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, pro.iso ?: 200.coerceIn(limits.iso!!))
        options.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, pro.shutter ?: (SECOND / 60).coerceIn(limits.shutter!!))
    }
    pro.focus?.let {
        options.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_OFF)
        options.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, it * limits.nearestFocus)
    }
    pro.whiteBalance?.let { options.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, it) }
    Camera2CameraControl.from(camera.cameraControl).setCaptureRequestOptions(options.build())
}
