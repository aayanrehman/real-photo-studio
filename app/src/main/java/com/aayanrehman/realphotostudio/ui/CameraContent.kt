package com.aayanrehman.realphotostudio.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.director.Cue
import com.aayanrehman.realphotostudio.director.DirectorState
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.director.Stage
import com.aayanrehman.realphotostudio.director.stage
import com.aayanrehman.realphotostudio.shoot.Shot
import com.composables.icons.lucide.R as Lucide
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/** The layout of the camera screen. [viewfinder] draws the live picture. */
@Composable
fun CameraContent(
    shot: Shot,
    state: DirectorState,
    problem: String?,
    language: Language,
    voiceOn: Boolean,
    canSwitch: Boolean,
    onClose: () -> Unit,
    onVoice: () -> Unit,
    onSwitch: () -> Unit,
    onShutter: () -> Unit,
    viewfinder: @Composable (Modifier) -> Unit,
) {
    val glass = rememberHazeState()
    val ready = state.cue == Cue.HOLD && problem == null

    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        // The preview keeps the shape of the photo. The user sees exactly what the camera takes.
        // On a short screen it becomes smaller, so that the shutter always has space.
        val previewHeight = minOf((maxWidth - 16.dp) * 4 / 3, maxHeight - 120.dp)
        val showTip = maxHeight - previewHeight > 200.dp
        Column(Modifier.fillMaxSize().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.height(previewHeight).aspectRatio(3f / 4f).clip(PanelShape)) {
                viewfinder(Modifier.fillMaxSize().hazeSource(glass))
                Guide(shot, ready)

                Row(Modifier.fillMaxWidth().padding(12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    GlassIconButton(Lucide.drawable.lucide_ic_x, language.pick("Close", "बंद करें"), glass, onClick = onClose)
                    Text(
                        shot.title(language),
                        Modifier.glass(glass, CircleShape, dark = true).padding(horizontal = 18.dp, vertical = 9.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    GlassIconButton(
                        if (voiceOn) Lucide.drawable.lucide_ic_volume_2 else Lucide.drawable.lucide_ic_volume_x,
                        if (voiceOn) language.pick("Turn the voice off", "आवाज़ बंद करें") else language.pick("Turn the voice on", "आवाज़ चालू करें"),
                        glass,
                        onClick = onVoice,
                    )
                }

                Column(
                    Modifier.align(Alignment.BottomCenter).padding(12.dp).fillMaxWidth()
                        .glass(glass, dark = true).padding(horizontal = 14.dp, vertical = 14.dp),
                    Arrangement.spacedBy(12.dp),
                ) {
                    AnimatedContent(
                        problem ?: state.cue.text(language),
                        Modifier.fillMaxWidth(),
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
                        label = "cue",
                    ) { text ->
                        Text(
                            text,
                            Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Checklist(state.cue, language)
                }
            }

            if (showTip) {
                Text(
                    shot.tip(language),
                    Modifier.padding(top = 22.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 32.dp)) {
                Shutter(
                    state.holdProgress,
                    language.pick("Take the photo now", "अभी फ़ोटो लें"),
                    Modifier.align(Alignment.Center),
                    onShutter,
                )
                if (canSwitch) {
                    GlassIconButton(
                        Lucide.drawable.lucide_ic_switch_camera,
                        language.pick("Change the camera", "कैमरा बदलें"),
                        glass,
                        Modifier.align(Alignment.CenterEnd),
                        onSwitch,
                    )
                }
            }
        }
    }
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

private val LockEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

/** The outline shows where to stand. The corners close in and turn green when all is correct. */
@Composable
private fun Guide(shot: Shot, ready: Boolean) {
    val color by animateColorAsState(
        if (ready) Ready else MaterialTheme.colorScheme.onBackground, tween(220, easing = LockEasing), label = "color",
    )
    val inset by animateDpAsState(if (ready) 30.dp else 22.dp, tween(220, easing = LockEasing), label = "inset")
    Silhouette(shot.spec, color.copy(alpha = if (ready) 0.9f else 0.5f), Modifier.fillMaxSize(), dashed = !ready)
    Canvas(Modifier.fillMaxSize()) {
        val i = inset.toPx()
        // The corners sit between the top buttons and the cue panel.
        val top = 78.dp.toPx() + (inset - 22.dp).toPx()
        val bottomEdge = size.height - 142.dp.toPx() - (inset - 22.dp).toPx()
        val length = 24.dp.toPx()
        for (right in listOf(false, true)) {
            for (bottom in listOf(false, true)) {
                val corner = Offset(if (right) size.width - i else i, if (bottom) bottomEdge else top)
                val dx = if (right) -length else length
                val dy = if (bottom) -length else length
                drawLine(color, corner, corner.copy(x = corner.x + dx), 2.dp.toPx(), StrokeCap.Round)
                drawLine(color, corner, corner.copy(y = corner.y + dy), 2.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}

/** The ring fills during the hold. A tap takes the photo at any time. */
@Composable
private fun Shutter(progress: Float, label: String, modifier: Modifier, onClick: () -> Unit) {
    val track = MaterialTheme.colorScheme.outline
    val brass = MaterialTheme.colorScheme.primary
    val button = MaterialTheme.colorScheme.onBackground
    Canvas(
        modifier
            .size(80.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        val width = 4.dp.toPx()
        val radius = (size.minDimension - width) / 2
        drawCircle(track, radius, style = Stroke(width))
        drawArc(
            brass, -90f, 360f * progress, false,
            Offset(width / 2, width / 2), Size(radius * 2, radius * 2),
            style = Stroke(width, cap = StrokeCap.Round),
        )
        drawCircle(button, radius - 8.dp.toPx())
    }
}
