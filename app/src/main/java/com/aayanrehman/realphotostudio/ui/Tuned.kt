package com.aayanrehman.realphotostudio.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.camera.Grade
import com.aayanrehman.realphotostudio.camera.LightIdea
import com.aayanrehman.realphotostudio.camera.LightIdeas
import com.aayanrehman.realphotostudio.camera.words
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.shoot.Txt
import com.composables.icons.lucide.R as Lucide
import dev.chrisbanes.haze.HazeState
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.delay

enum class TuneKind(val title: Txt) {
    LIGHT(Txt("Camera brightness", "कैमरे की चमक")), ZOOM(Txt("Zoom", "ज़ूम")), SHAPE(Txt("Shape", "आकार")), FLASH(Txt("Flash", "फ़्लैश")), COLOR(Txt("Color", "रंग")),
    /** The settings of the trained model, all together. */
    LOOK(Txt("Light", "रोशनी"))
}

/** One change that the app made to the camera. [from] and [to] are the real values of the camera: EV, zoom, or the number of the shape. */
data class Tuned(val kind: TuneKind, val from: Float, val to: Float, val why: Txt, val id: Int, val look: Grade? = null) {
    /** False when the camera is at its usual value again. Then there is nothing to undo. */
    val active: Boolean get() = when (kind) { TuneKind.LIGHT -> abs(to) > 0.05f; TuneKind.ZOOM -> abs(to - 1f) > 0.05f; TuneKind.LOOK -> look?.plain == false; else -> true }
}

/** Adds a change. A new step of the light soon after the last one continues the same movement. */
fun List<Tuned>.with(kind: TuneKind, from: Float, to: Float, why: Txt, id: Int, sameMove: Boolean = false, look: Grade? = null): List<Tuned> {
    val old = find { it.kind == kind }
    return if (old != null && sameMove) map { if (it == old) old.copy(to = to, why = why) else it } else filter { it != old } + Tuned(kind, from, to, why, id, look)
}

private fun Tuned.text(value: Float, language: Language): String = when (kind) {
    TuneKind.LIGHT -> if (abs(value) < 0.05f) "0" else String.format(Locale.US, "%s%.1f", if (value > 0) "+" else "−", abs(value))
    TuneKind.ZOOM -> String.format(Locale.US, "%.1f×", value)
    TuneKind.SHAPE -> PhotoShape.entries[value.toInt()].title
    TuneKind.FLASH -> language.pick("Auto", "ऑटो")
    TuneKind.COLOR -> language.pick("Rich", "गहरा")
    TuneKind.LOOK -> look?.words { it.title.of(language) }?.joinToString(", ")?.ifEmpty { null } ?: language.pick("No change", "कोई बदलाव नहीं")
}

private const val SHOW_MS = 2_600L
private const val MOVE_MS = 900

/**
 * Shows what the app does before the photo: each change with its real values, then a small button.
 * In [good] light it changes nothing alone. It then says what a photographer would try in this place.
 */
@Composable
internal fun TuneSign(
    good: Boolean, tuned: List<Tuned>, language: Language, glass: HazeState, modifier: Modifier = Modifier, startOpen: Boolean = false,
    ideas: LightIdeas? = null, chosen: LightIdea? = null, onIdea: (LightIdea) -> Unit = {},
    /** True while the sign is the large list of ideas. The screen then moves it below the face. */
    onLarge: (Boolean) -> Unit = {}, onUndo: (TuneKind) -> Unit,
) {
    /** The last change that the user saw. The changes wait for each other. */
    var seen by remember { mutableIntStateOf(if (startOpen) Int.MAX_VALUE else -1) }
    var open by remember { mutableStateOf(startOpen) }
    val next = tuned.firstOrNull { it.id > seen }
    LaunchedEffect(next?.id, next?.to) {
        if (next != null) {
            open = false
            delay(SHOW_MS)
            seen = next.id
        }
    }
    val active = tuned.filter { it.active }
    val some = ideas?.takeIf { it.list.isNotEmpty() }
    var dismissed by remember(good) { mutableStateOf(false) }
    val large = next == null && some != null && (open || (good && !dismissed && active.isEmpty()))
    SideEffect { onLarge(large) }
    if (next == null && !good && active.isEmpty() && some == null) return
    val arrive = remember { Animatable(0.85f) }
    LaunchedEffect(Unit) { arrive.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)) }
    Box(
        modifier.graphicsLayer { scaleX = arrive.value; scaleY = arrive.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f) }
            .glass(glass, RoundedCornerShape(24.dp), dark = true).animateContentSize(spring(0.8f, Spring.StiffnessMediumLow))
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        when {
            next != null -> ChangeRow(next, language)
            open && (active.isNotEmpty() || some != null) -> TuneList(active, some, chosen, language, { open = false }, onIdea, onUndo)
            good && !dismissed && active.isEmpty() && some != null -> TuneList(active, some, chosen, language, { dismissed = true }, onIdea, onUndo)
            good && active.isEmpty() && some == null -> SignRow(
                { Icon(painterResource(Lucide.drawable.lucide_ic_check), null, Modifier.size(22.dp), MaterialTheme.colorScheme.secondary) },
                language.pick("The light is good. No change", "रोशनी अच्छी है। कोई बदलाव नहीं"),
            )
            else -> {
                val label = if (active.isEmpty()) language.pick("Light ideas for this place", "इस जगह के लिए रोशनी के आइडिया")
                else language.pick("What the camera changed: ", "कैमरे ने क्या बदला: ") + active.joinToString { "${it.kind.title.of(language)} ${it.text(it.to, language)}" }
                Row(
                    Modifier.height(48.dp).clickable(role = Role.Button) { open = true }.padding(horizontal = 14.dp).semantics { contentDescription = label },
                    Arrangement.spacedBy(7.dp), Alignment.CenterVertically,
                ) {
                    Icon(painterResource(Lucide.drawable.lucide_ic_sliders_horizontal), null, Modifier.size(18.dp), MaterialTheme.colorScheme.primary)
                    Text(chosen?.name?.of(language) ?: if (active.isEmpty()) language.pick("Ideas", "आइडिया") else "${active.size}", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun SignRow(picture: @Composable () -> Unit, text: String) {
    Row(Modifier.heightIn(min = 48.dp).padding(start = 8.dp, end = 16.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Box(Modifier.size(36.dp), Alignment.Center) { picture() }
        Text(text, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

@Composable
private fun ChangeRow(it: Tuned, language: Language) {
    val value = remember(it.id) { Animatable(it.from) }
    // The number moves together with the live picture.
    LaunchedEffect(it.id, it.to) { value.animateTo(it.to, tween(MOVE_MS, easing = FastOutSlowInEasing)) }
    val moves = it.kind == TuneKind.LIGHT || it.kind == TuneKind.ZOOM
    Row(Modifier.heightIn(min = 52.dp).padding(start = 8.dp, top = 5.dp, end = 14.dp, bottom = 5.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        val color = MaterialTheme.colorScheme.primary
        Canvas(Modifier.size(36.dp)) { glyph(it, value.value, color) }
        if (it.kind == TuneKind.LOOK) return@Row Column(Modifier.weight(1f, fill = false)) {
            Text(it.why.of(language), style = MaterialTheme.typography.labelLarge, color = Color.White)
            Text(it.text(it.to, language), style = MaterialTheme.typography.bodySmall, color = color)
        }
        Column(Modifier.weight(1f, fill = false)) {
            Text(it.kind.title.of(language), style = MaterialTheme.typography.labelLarge, color = Color.White)
            Text(it.why.of(language), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
        }
        Text(it.text(if (moves) value.value else it.to, language), Modifier.widthIn(min = 44.dp), style = MaterialTheme.typography.titleMedium, color = color, maxLines = 1)
    }
}

/** A needle for the light, a frame that comes nearer for the zoom, and a frame that changes for the shape. */
private fun DrawScope.glyph(it: Tuned, value: Float, color: Color) {
    val unit = size.width / 36f
    val line = Stroke(2.6f * unit, cap = StrokeCap.Round)
    val quiet = Color.White.copy(alpha = 0.34f)
    when (it.kind) {
        TuneKind.LIGHT -> {
            drawArc(quiet, 135f, 270f, false, Offset(3 * unit, 3 * unit), Size(30 * unit, 30 * unit), style = line)
            rotate(value.coerceIn(-1.5f, 1.5f) * 85f) { drawLine(color, center, Offset(center.x, 7 * unit), line.width, StrokeCap.Round) }
            drawCircle(color, 3.4f * unit)
        }
        TuneKind.ZOOM -> {
            corners(30 * unit, 7 * unit, quiet, line)
            // The inner frame shows the part of the old picture that is left.
            corners(30 * unit * (minOf(it.from, it.to) / value).coerceIn(0.35f, 1f), 7 * unit, color, line)
        }
        TuneKind.SHAPE -> {

            val old = PhotoShape.entries[it.from.toInt()].ratio
            val new = PhotoShape.entries[it.to.toInt()].ratio
            val part = if (it.from == it.to) 1f else (value - it.from) / (it.to - it.from)
            val ratio = old + (new - old) * part
            val high = if (ratio >= 1f) 24 * unit else 29 * unit
            val box = Size(high * ratio, high)
            drawRoundRect(color, Offset(center.x - box.width / 2, center.y - high / 2), box, CornerRadius(4.5f * unit), line)
        }
        // A picture before (left) and after (right).
        TuneKind.LOOK -> {
            drawCircle(quiet, 13 * unit)
            drawArc(color, -90f, 180f, true, Offset(5 * unit, 5 * unit), Size(26 * unit, 26 * unit))
        }
        TuneKind.FLASH, TuneKind.COLOR -> {
            val colors = if (it.kind == TuneKind.FLASH) listOf(color) else listOf(Color(0xFFE4572E), Color(0xFF3FA66B), Color(0xFF3B7DD8))
            colors.forEachIndexed { index, one -> drawCircle(one, 7 * unit, Offset(center.x + (index - (colors.size - 1) / 2f) * 9 * unit, center.y)) }
        }
    }
}

private fun DrawScope.corners(side: Float, arm: Float, color: Color, line: Stroke) {
    val reach = side / 2
    val part = minOf(arm, reach * 0.6f)
    for (sx in listOf(-1f, 1f)) for (sy in listOf(-1f, 1f)) {
        val corner = Offset(center.x + sx * reach, center.y + sy * reach)
        drawLine(color, corner, corner.copy(x = corner.x - sx * part), line.width, StrokeCap.Round)
        drawLine(color, corner, corner.copy(y = corner.y - sy * part), line.width, StrokeCap.Round)
    }
}

@Composable
private fun TuneList(active: List<Tuned>, ideas: LightIdeas?, chosen: LightIdea?, language: Language, onClose: () -> Unit, onIdea: (LightIdea) -> Unit, onUndo: (TuneKind) -> Unit) {
    Column((if (ideas == null) Modifier.width(256.dp) else Modifier.fillMaxWidth()).padding(start = 16.dp, end = 4.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (active.isEmpty() && ideas != null) Column(Modifier.weight(1f).padding(top = 8.dp)) {
                Text(ideas.title.of(language), style = MaterialTheme.typography.labelLarge, color = Color.White)
                Text(language.pick("No fix needed. Try one of these:", "सुधार की ज़रूरत नहीं। इनमें से एक आज़माइए:"), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
            } else Text(language.pick("Set for this photo", "इस फ़ोटो के लिए"), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose), Alignment.Center) {
                Icon(painterResource(Lucide.drawable.lucide_ic_x), language.pick("Close the list", "सूची बंद करें"), Modifier.size(18.dp), Color.White)
            }
        }
        // The selected idea is in the row of ideas already.
        active.filter { it.kind != TuneKind.LOOK || chosen == null }.forEach {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${it.kind.title.of(language)} ${it.text(it.to, language)}", style = if (it.kind == TuneKind.LOOK) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge, color = Color.White)
                    Text(it.why.of(language), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
                }
                val label = language.pick("Undo ${it.kind.title.of(language)}", "${it.kind.title.of(language)} वापस करें")
                Box(Modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button) { onUndo(it.kind) }.padding(horizontal = 12.dp).semantics { contentDescription = label }, Alignment.Center) {
                    Text(language.pick("Undo", "वापस"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        // A low row, so that the user still sees the face.
        if (ideas != null) Row(Modifier.padding(top = 4.dp, bottom = 8.dp).horizontalScroll(rememberScrollState()).height(IntrinsicSize.Min), Arrangement.spacedBy(6.dp)) {
            ideas.list.forEach {
                val on = it.key == chosen?.key
                val shape = RoundedCornerShape(14.dp)
                Column(
                    Modifier.width(158.dp).fillMaxHeight().heightIn(min = 48.dp).clip(shape).background(Color.White.copy(alpha = if (on) 0.26f else 0.11f))
                        .clickable(role = Role.Button) { onIdea(it) }.semantics { selected = on }.padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Text(it.name.of(language), style = MaterialTheme.typography.labelLarge, color = Color.White)
                    Text(it.look.words { part -> part.title.of(language) }.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
