package com.aayanrehman.realphotostudio.camera

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import com.aayanrehman.realphotostudio.shoot.Txt

/** What this camera can do. Low-cost phones often have no manual control: then [iso] and [shutter] are null. */
data class CameraLimits(
    val zoom: ClosedFloatingPointRange<Float> = 1f..1f,
    val exposure: IntRange = 0..0,
    val hasFlash: Boolean = false,
    val iso: IntRange? = null,
    val shutter: LongRange? = null,
    /** The nearest focus distance in diopters (1 / meters). Zero means that the focus is fixed. */
    val nearestFocus: Float = 0f,
) {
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
            if (!limits.manual) emptyList() else ShutterStops.filter { SECOND / it in limits.shutter!! }
                .map { part -> step("1/$part") { it.copy(shutter = SECOND / part) } }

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
private val ShutterStops = listOf(4000L, 2000L, 1000L, 500L, 250L, 125L, 60L, 30L, 15L, 8L, 4L)
private const val SECOND = 1_000_000_000L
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
    return CameraLimits(
        zoom = if (zoom == null) 1f..1f else zoom.minZoomRatio..zoom.maxZoomRatio,
        exposure = if (exposure.isExposureCompensationSupported) {
            exposure.exposureCompensationRange.lower..exposure.exposureCompensationRange.upper
        } else {
            0..0
        },
        hasFlash = info.hasFlashUnit(),
        iso = if (manual && iso != null) iso.lower..iso.upper else null,
        shutter = if (manual && shutter != null) shutter.lower..shutter.upper else null,
        nearestFocus = camera2.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f,
    )
}

@OptIn(ExperimentalCamera2Interop::class)
fun applySettings(camera: Camera, pro: ProSettings, limits: CameraLimits) {
    val options = CaptureRequestOptions.Builder()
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
