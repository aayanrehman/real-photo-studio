package com.aayanrehman.realphotostudio.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.director.Language
import com.composables.icons.lucide.R as Lucide
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

/*
 * Components in the style of shadcn/ui: neutral surfaces, thin borders, one accent.
 * Every control that the user can touch is at least 48 dp high.
 */

val CardShape = RoundedCornerShape(20.dp)
val PanelShape = RoundedCornerShape(24.dp)
private val ControlShape = RoundedCornerShape(16.dp)
val ScreenEdge = 20.dp

private val PaperGlass = glassStyle(Color.White, tint = 0.72f)
private val SmokeGlass = glassStyle(Color(0xFF0B0B0C), tint = 0.48f)

private fun glassStyle(color: Color, tint: Float) = HazeBlurStyle {
    blurRadius(28.dp)
    noiseFactor(0.04f)
    backgroundColor(color)
    colorEffects(listOf(HazeColorEffect.tint(color.copy(alpha = tint))))
    // Android 11 and older cannot blur. They get a nearly solid panel, which stays readable.
    fallbackColorEffect(HazeColorEffect.tint(color.copy(alpha = 0.92f)))
}

/** A semi-transparent panel that blurs the content of [state] behind it. */
fun Modifier.glass(state: HazeState, shape: Shape = PanelShape, dark: Boolean = false, edge: Boolean = true): Modifier {
    val panel = clip(shape).hazeBlur(input = HazeInput.Sources(state), style = if (dark) SmokeGlass else PaperGlass)
    if (!edge) return panel
    val light = if (dark) 0.24f else 0.9f
    return panel.border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(light), Color.White.copy(light / 4))), shape)
}

@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
    /** Marigold on a light screen. Only for the one main action. */
    bright: Boolean = false,
    onClick: () -> Unit,
) {
    val touch = remember { MutableInteractionSource() }
    val colors = if (bright) ButtonDefaults.buttonColors(containerColor = Marigold, contentColor = Ink) else ButtonDefaults.buttonColors()
    Button(onClick, modifier.gives(touch).heightIn(min = 52.dp), enabled, ControlShape, colors, contentPadding = ButtonPadding, interactionSource = touch) {
        ButtonContent(text, icon)
    }
}

@Composable
fun SecondaryButton(
    text: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) = OutlinedButton(
    onClick,
    modifier.heightIn(min = 52.dp),
    enabled,
    ControlShape,
    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onBackground),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f)),
    contentPadding = ButtonPadding,
) { ButtonContent(text, icon) }

private val ButtonPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)

@Composable
private fun ButtonContent(text: String, @DrawableRes icon: Int?) {
    if (icon != null) {
        Icon(painterResource(icon), null, Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
    }
    Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** An icon with a 48 dp touch area. [badge] shows the present value, such as "3s". */
@Composable
fun ToolButton(
    @DrawableRes icon: Int,
    label: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    badge: String? = null,
    background: Color = Color.Transparent,
    onClick: () -> Unit,
) {
    val color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
    Row(
        modifier.heightIn(min = 48.dp).clip(CircleShape).background(background).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 13.dp),
        Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), label, Modifier.size(22.dp), color)
        if (badge != null) Text(badge, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

/** One option in a row. The fill and the text color both show the selection. */
@Composable
fun Chip(text: String, selected: Boolean, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (selected) colors.secondaryContainer else colors.surfaceVariant, label = "chip")
    val content = if (selected) colors.onSecondaryContainer else colors.onSurface
    // The colored part is 40 dp high. The touch area is 48 dp high.
    Box(modifier.heightIn(min = 48.dp).selectable(selected, interactionSource = null, indication = null, role = Role.Tab, onClick = onClick), Alignment.Center) {
        Row(
            Modifier.heightIn(min = 40.dp).clip(CircleShape).background(fill).padding(horizontal = 16.dp),
            Arrangement.spacedBy(8.dp),
            Alignment.CenterVertically,
        ) {
            if (icon != null) Icon(painterResource(icon), null, Modifier.size(18.dp), content)
            Text(text, style = MaterialTheme.typography.labelMedium, color = content, maxLines = 1)
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = ScreenEdge, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (action != null) {
            TextButton(onAction) {
                Text(action, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

/** Keeps faces in view when a tall picture is cut to a different shape. */
val FaceCrop = BiasAlignment(0f, -0.55f)

/** For an idea that has no example picture. */
val NoPicture = Brush.linearGradient(listOf(Color(0xFFE08A1E), Color(0xFF8A3B12)))

/** A picture with white text at the bottom. The dark fade keeps the text readable on all pictures. */
@Composable
fun PictureCard(
    @DrawableRes picture: Int?,
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    topLabel: String? = null,
    @DrawableRes icon: Int? = null,
    /** 0 to 1. A bar at the bottom shows it. */
    progress: Float? = null,
    /** The user already has this photo. */
    done: String? = null,
    onClick: () -> Unit,
) {
    val touch = remember { MutableInteractionSource() }
    Box(modifier.gives(touch).clip(CardShape).background(Color(0xFF2A2A2D)).clickable(touch, LocalIndication.current, role = Role.Button, onClick = onClick)) {
        if (picture != null) {
            Image(painterResource(picture), null, Modifier.matchParentSize(), FaceCrop, ContentScale.Crop)
        } else {
            Box(Modifier.matchParentSize().background(NoPicture), Alignment.Center) {
                if (icon != null) Icon(painterResource(icon), null, Modifier.padding(bottom = 36.dp).size(56.dp), Color.White)
            }
        }
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(0.42f to Color.Transparent, 0.74f to Color.Black.copy(alpha = 0.58f), 1f to Color.Black.copy(alpha = 0.82f)),
            ),
        )
        if (topLabel != null) {
            Text(
                topLabel,
                Modifier.padding(12.dp).background(Color.Black.copy(alpha = 0.55f), CircleShape).padding(horizontal = 10.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
            )
        }
        if (done != null) {
            Box(Modifier.align(Alignment.TopEnd).padding(10.dp).size(28.dp).background(Marigold, CircleShape), Alignment.Center) {
                Icon(painterResource(Lucide.drawable.lucide_ic_check), done, Modifier.size(17.dp), Ink)
            }
        }
        if (progress != null && progress > 0f) {
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(5.dp).background(Color.White.copy(alpha = 0.25f))) {
                Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(5.dp).background(Marigold))
            }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 2)
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.88f), maxLines = 2)
            }
        }
    }
}

@Composable
fun LanguageSwitch(language: Language, onLanguage: (Language) -> Unit) {
    Row(Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp)) {
        Language.entries.forEach { option ->
            val selected = option == language
            Box(
                Modifier.heightIn(min = 40.dp).clip(CircleShape)
                    .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .selectable(selected, role = Role.RadioButton) { onLanguage(option) }
                    .padding(horizontal = 14.dp),
                Alignment.Center,
            ) {
                Text(
                    option.pick("English", "हिन्दी"),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The part after the handle is gray, so the value is easy to see. */
@Composable
fun StudioSlider(value: Float, label: String, range: ClosedFloatingPointRange<Float>, modifier: Modifier = Modifier, steps: Int = 0, onValue: (Float) -> Unit) = Slider(
    value,
    onValue,
    modifier.semantics { contentDescription = label },
    valueRange = range,
    steps = steps,
    colors = SliderDefaults.colors(
        inactiveTrackColor = Color.White.copy(alpha = 0.22f),
        inactiveTickColor = Color.White.copy(alpha = 0.6f),
    ),
)

enum class CheckState { DONE, ACTIVE, WAITING }

/** One item of the live checklist. The icon and the color both show the state. */
@Composable
fun CheckItem(text: String, state: CheckState, @DrawableRes doneIcon: Int, modifier: Modifier = Modifier) {
    val color by animateColorAsState(
        when (state) {
            CheckState.DONE -> Ready
            CheckState.ACTIVE -> MaterialTheme.colorScheme.primary
            CheckState.WAITING -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "check",
    )
    Row(modifier.pops(state == CheckState.DONE), Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
        if (state == CheckState.DONE) {
            Icon(painterResource(doneIcon), null, Modifier.size(15.dp), color)
        } else {
            val dot = Modifier.size(7.dp)
            Box(if (state == CheckState.ACTIVE) dot.background(color, CircleShape) else dot.border(1.dp, color, CircleShape))
        }
        Text(text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
    }
}
