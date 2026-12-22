package com.aayanrehman.realphotostudio.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aayanrehman.realphotostudio.camera.CameraLimits
import com.aayanrehman.realphotostudio.camera.ProControl
import com.aayanrehman.realphotostudio.camera.ProSettings
import com.aayanrehman.realphotostudio.director.Cue
import com.aayanrehman.realphotostudio.director.DirectorState
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.director.Stage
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
)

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
    problem: String? = null,
    countdown: Int = 0,
    idea: Idea? = null,
    reference: File? = null,
    lastPhoto: File? = null,
    canSwitch: Boolean = true,
    onMode: (CameraMode) -> Unit = {},
    onShot: (Shot) -> Unit = {},
    onSettings: (CameraSettings) -> Unit = {},
    onIdea: () -> Unit = {},
    onIdeaClose: () -> Unit = {},
    /** The position is a fraction (0 to 1) of the live picture. */
    onFocus: (Offset) -> Unit = {},
    onClose: () -> Unit = {},
    onSwitch: () -> Unit = {},
    onShutter: () -> Unit = {},
    onLastPhoto: () -> Unit = {},
    viewfinder: @Composable (Modifier) -> Unit,
) {
    val glass = rememberHazeState()
    var control by remember { mutableStateOf(ProControl.ISO) }

    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        // The preview keeps the shape of the photo. The user sees exactly what the camera takes.
        // On a short screen it becomes smaller, so that all controls always have space.
        val previewHeight = minOf(maxWidth * 4 / 3, maxHeight - 254.dp)
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            TopTools(mode, settings, limits, language, onSettings, onIdea, onClose)
            Box(Modifier.height(previewHeight).aspectRatio(3f / 4f).clip(PanelShape)) {
                viewfinder(Modifier.fillMaxSize().hazeSource(glass))
                TouchLayer(settings, limits, onSettings, onFocus)
                if (settings.grid) Grid()
                if (mode == CameraMode.GUIDED && countdown == 0) {
                    val ready = state.cue == Cue.HOLD && problem == null
                    val color by animateColorAsState(if (ready) Ready else Color.White, tween(220), label = "outline")
                    Silhouette(shot.spec, color.copy(alpha = if (ready) 0.95f else 0.55f), Modifier.fillMaxSize(), dashed = !ready)
                }
                if (reference != null) {
                    Photo(
                        reference, language.pick("The photo to copy", "जिस फ़ोटो जैसा पोज़ चाहिए"), 4, ContentScale.Crop,
                        Modifier.align(Alignment.TopEnd).padding(12.dp).size(84.dp, 112.dp).clip(RoundedCornerShape(14.dp))
                            .border(2.dp, Color.White, RoundedCornerShape(14.dp)),
                    )
                }
                if (idea != null) QuickIdea(idea, language, glass, onIdea, onIdeaClose, if (reference != null) 108 else 12)
                if (countdown > 0) {
                    Text(
                        "$countdown", Modifier.align(Alignment.Center).semantics { liveRegion = LiveRegionMode.Assertive },
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 120.sp, lineHeight = 130.sp), color = Color.White,
                    )
                }
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp),
                    Arrangement.spacedBy(10.dp),
                    Alignment.CenterHorizontally,
                ) {
                    if (mode != CameraMode.GUIDED) ZoomRow(settings, limits, glass, onSettings)
                    when {
                        problem != null -> MessagePanel(problem, glass)
                        mode == CameraMode.GUIDED -> CuePanel(state.cue, language, glass)
                        mode == CameraMode.MOON -> MessagePanel(
                            if (limits.manual) {
                                language.pick("Rest the phone on a wall. Tap the moon, then use the 3 s timer.", "फ़ोन दीवार पर टिकाइए। चाँद पर टैप कीजिए, फिर 3 सेकंड का टाइमर।")
                            } else {
                                language.pick("Tap the moon. Then make it darker until you see detail.", "चाँद पर टैप कीजिए। फिर रोशनी कम कीजिए जब तक साफ़ न दिखे।")
                            },
                            glass,
                        )
                        mode == CameraMode.PRO -> ProPanel(control, settings, limits, language, glass, onSettings)
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(64.dp), Alignment.Center) {
                when (mode) {
                    CameraMode.GUIDED -> ShotRow(shot, shots, language, onShot)
                    CameraMode.PRO -> ProRow(control, settings, limits, language) { control = it }
                    // The moon needs less light than the camera selects. Phones with manual control do this alone.
                    CameraMode.MOON -> if (!limits.manual) ExposureSlider(settings, limits, language, onSettings)
                    CameraMode.PHOTO -> ExposureSlider(settings, limits, language, onSettings)
                }
            }
            ShutterRow(state.holdProgress, language, lastPhoto, canSwitch, Modifier.weight(1f), onShutter, onSwitch, onLastPhoto)
            ModeRow(mode, language, onMode)
        }
    }
}

@Composable
private fun TopTools(
    mode: CameraMode,
    settings: CameraSettings,
    limits: CameraLimits,
    language: Language,
    onSettings: (CameraSettings) -> Unit,
    onIdea: () -> Unit,
    onClose: () -> Unit,
) {
    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        ToolButton(Lucide.drawable.lucide_ic_x, language.pick("Close", "बंद करें"), onClick = onClose)
        if (limits.hasFlash && (mode == CameraMode.GUIDED || mode == CameraMode.PHOTO)) {
            val next = Flash.entries[(settings.flash.ordinal + 1) % Flash.entries.size]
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
        ToolButton(
            Lucide.drawable.lucide_ic_timer,
            if (settings.timer == 0) language.pick("Timer is off", "टाइमर बंद है") else language.pick("Timer: ${settings.timer} seconds", "टाइमर: ${settings.timer} सेकंड"),
            active = settings.timer > 0,
            badge = if (settings.timer > 0) language.pick("${settings.timer}s", "${settings.timer} से") else null,
        ) { onSettings(settings.copy(timer = when (settings.timer) { 0 -> 3; 3 -> 10; else -> 0 })) }
        ToolButton(
            Lucide.drawable.lucide_ic_grid_3x3,
            if (settings.grid) language.pick("Hide the grid", "ग्रिड हटाएँ") else language.pick("Show the grid", "ग्रिड दिखाएँ"),
            active = settings.grid,
        ) { onSettings(settings.copy(grid = !settings.grid)) }
        if (mode == CameraMode.GUIDED) {
            ToolButton(
                if (settings.voice) Lucide.drawable.lucide_ic_volume_2 else Lucide.drawable.lucide_ic_volume_x,
                if (settings.voice) language.pick("Turn the voice off", "आवाज़ बंद करें") else language.pick("Turn the voice on", "आवाज़ चालू करें"),
            ) { onSettings(settings.copy(voice = !settings.voice)) }
        }
        if (mode == CameraMode.GUIDED || mode == CameraMode.PHOTO) {
            ToolButton(Lucide.drawable.lucide_ic_lightbulb, language.pick("Give me an idea", "एक आइडिया दीजिए"), onClick = onIdea)
        }
    }
}

/** Tap to focus. Pinch to zoom. The buttons on the screen do the same, so no gesture is necessary. */
@Composable
private fun BoxScope.TouchLayer(
    settings: CameraSettings,
    limits: CameraLimits,
    onSettings: (CameraSettings) -> Unit,
    onFocus: (Offset) -> Unit,
) {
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
                detectTapGestures {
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
private fun BoxScope.QuickIdea(idea: Idea, language: Language, glass: HazeState, onNext: () -> Unit, onClose: () -> Unit, end: Int) {
    Row(
        Modifier.align(Alignment.TopStart).fillMaxWidth().padding(start = 12.dp, top = 12.dp, end = end.dp)
            .glass(glass, RoundedCornerShape(18.dp), dark = true).clickable(role = Role.Button, onClick = onNext).padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(Lucide.drawable.lucide_ic_lightbulb), null, Modifier.size(20.dp), MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(idea.quick.of(language), style = MaterialTheme.typography.labelLarge, color = Color.White)
            Text(language.pick("Tap for another idea", "दूसरे आइडिया के लिए टैप करें"), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
        }
        ToolButton(Lucide.drawable.lucide_ic_x, language.pick("Hide the idea", "आइडिया हटाएँ"), onClick = onClose)
    }
}

@Composable
private fun CuePanel(cue: Cue, language: Language, glass: HazeState) {
    Column(Modifier.fillMaxWidth().glass(glass, dark = true).padding(14.dp), Arrangement.spacedBy(10.dp)) {
        AnimatedContent(
            cue.text(language), Modifier.fillMaxWidth(),
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "cue",
        ) { text ->
            Text(
                text, Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.headlineSmall, color = Color.White, textAlign = TextAlign.Center,
            )
        }
        Checklist(cue, language)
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
private fun Checklist(cue: Cue, language: Language) {
    val current = when (cue) {
        Cue.FIND_FACE, Cue.ONE_PERSON -> -1 // The checks start when one person is in the frame.
        else -> cue.stage?.ordinal ?: Stage.entries.size
    }
    Row(Modifier.fillMaxWidth()) {
        Stage.entries.forEach { stage ->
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

@Composable
private fun ExposureSlider(settings: CameraSettings, limits: CameraLimits, language: Language, onSettings: (CameraSettings) -> Unit) {
    if (limits.exposure.isEmpty() || limits.exposure.first == limits.exposure.last) return
    val label = language.pick("Brightness", "रोशनी")
    Row(Modifier.padding(horizontal = 28.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Icon(painterResource(Lucide.drawable.lucide_ic_sun_medium), null, Modifier.size(20.dp), MaterialTheme.colorScheme.onSurfaceVariant)
        StudioSlider(settings.exposure.toFloat(), label, limits.exposure.first.toFloat()..limits.exposure.last.toFloat(), Modifier.weight(1f)) {
            onSettings(settings.copy(exposure = it.roundToInt()))
        }
    }
}

@Composable
private fun ShotRow(shot: Shot, shots: List<Shot>, language: Language, onShot: (Shot) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

@Composable
private fun ShutterRow(
    progress: Float,
    language: Language,
    lastPhoto: File?,
    canSwitch: Boolean,
    modifier: Modifier,
    onShutter: () -> Unit,
    onSwitch: () -> Unit,
    onLastPhoto: () -> Unit,
) {
    Row(modifier.fillMaxWidth().padding(horizontal = 32.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Box(Modifier.size(56.dp)) {
            if (lastPhoto != null) {
                Photo(
                    lastPhoto, language.pick("Open the last photo", "पिछली फ़ोटो खोलें"), 16, ContentScale.Crop,
                    Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onLastPhoto),
                )
            }
        }
        Shutter(progress, language.pick("Take the photo now", "अभी फ़ोटो लें"), onShutter)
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

/** The ring fills during the hold. A tap takes the photo at any time. */
@Composable
private fun Shutter(progress: Float, label: String, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(78.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label }) {
        val width = 4.dp.toPx()
        val radius = (size.minDimension - width) / 2
        drawCircle(Color.White.copy(alpha = 0.35f), radius, style = Stroke(width))
        drawArc(
            accent, -90f, 360f * progress, false, Offset(width / 2, width / 2), Size(radius * 2, radius * 2),
            style = Stroke(width, cap = StrokeCap.Round),
        )
        drawCircle(Color.White, radius - 7.dp.toPx())
    }
}

@Composable
private fun ModeRow(mode: CameraMode, language: Language, onMode: (CameraMode) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 4.dp), Arrangement.spacedBy(4.dp)) {
        CameraMode.entries.forEach { item ->
            val selected = item == mode
            Box(
                Modifier.height(48.dp).clip(CircleShape).selectable(selected, role = Role.Tab) { onMode(item) }.padding(horizontal = 18.dp),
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
