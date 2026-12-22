package com.aayanrehman.realphotostudio.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.director.Language
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

/*
 * Small components in the style of shadcn/ui: neutral surfaces, thin borders, one accent.
 * shadcn/ui is for the web, so these are written again for Compose.
 */

val PanelShape = RoundedCornerShape(22.dp)
private val ControlShape = RoundedCornerShape(14.dp)

private val PaperGlass = glassStyle(Color(0xFFF6F2EA), tint = 0.76f)
private val SmokeGlass = glassStyle(Color(0xFF121210), tint = 0.50f)

private fun glassStyle(color: Color, tint: Float) = HazeBlurStyle {
    blurRadius(24.dp)
    noiseFactor(0.06f)
    backgroundColor(color)
    colorEffects(listOf(HazeColorEffect.tint(color.copy(alpha = tint))))
    // Android 11 and older cannot blur. They get a nearly solid panel, which stays readable.
    fallbackColorEffect(HazeColorEffect.tint(color.copy(alpha = 0.90f)))
}

/** A semi-transparent panel that blurs the content of [state] behind it. */
fun Modifier.glass(state: HazeState, shape: Shape = PanelShape, dark: Boolean = false, edge: Boolean = true): Modifier {
    val light = if (dark) 0.28f else 0.85f
    val panel = clip(shape).hazeBlur(input = HazeInput.Sources(state), style = if (dark) SmokeGlass else PaperGlass)
    if (!edge) return panel
    // The edge catches the light at the top, as real glass does.
    return panel.border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(light), Color.White.copy(light / 5))), shape)
}

@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Button(onClick, modifier.heightIn(min = 54.dp), enabled, ControlShape, contentPadding = ButtonPadding) {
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
) {
    OutlinedButton(
        onClick,
        modifier.heightIn(min = 54.dp),
        enabled,
        ControlShape,
        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.onBackground,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)),
        contentPadding = ButtonPadding,
    ) { ButtonContent(text, icon) }
}

private val ButtonPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)

@Composable
private fun ButtonContent(text: String, @DrawableRes icon: Int?) {
    if (icon != null) {
        Icon(painterResource(icon), null, Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
    }
    Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
}

/** A round glass button with a 48 dp touch area. */
@Composable
fun GlassIconButton(@DrawableRes icon: Int, label: String, state: HazeState, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(48.dp).glass(state, CircleShape, dark = true).clickable(role = Role.Button, onClick = onClick),
        Alignment.Center,
    ) {
        Icon(painterResource(icon), label, Modifier.size(21.dp), MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
fun LanguageSwitch(language: Language, state: HazeState, onLanguage: (Language) -> Unit) {
    Row(Modifier.glass(state, CircleShape).padding(4.dp)) {
        Language.entries.forEach { option ->
            val selected = option == language
            Box(
                Modifier
                    .heightIn(min = 40.dp)
                    .clip(CircleShape)
                    .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .selectable(selected, role = Role.RadioButton) { onLanguage(option) }
                    .padding(horizontal = 16.dp),
                Alignment.Center,
            ) {
                Text(
                    option.pick("English", "हिन्दी"),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                )
            }
        }
    }
}

/** A bar with one part for each photo. */
@Composable
fun StepProgress(done: Int, total: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
        repeat(total) { index ->
            val fill by animateFloatAsState(if (index < done) 1f else 0f, label = "step")
            Box(
                Modifier.weight(1f).height(4.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.16f)),
            ) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(MaterialTheme.colorScheme.secondary))
            }
        }
    }
}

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
    Row(modifier, Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
        if (state == CheckState.DONE) {
            Icon(painterResource(doneIcon), null, Modifier.size(15.dp), color)
        } else {
            val dot = Modifier.size(7.dp)
            Box(if (state == CheckState.ACTIVE) dot.background(color, CircleShape) else dot.border(1.dp, color, CircleShape))
        }
        Text(text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
    }
}
