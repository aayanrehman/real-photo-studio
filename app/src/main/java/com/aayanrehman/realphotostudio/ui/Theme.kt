package com.aayanrehman.realphotostudio.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.unit.sp
import com.aayanrehman.realphotostudio.R

/** Neutral surfaces, so that the photos give the color. Marigold is the one accent. */
val Ready = Color(0xFF5FD08A)
val Ink = Color(0xFF141414)

private val CameraColors = darkColorScheme(
    primary = Color(0xFFFFB938),
    onPrimary = Ink,
    primaryContainer = Color(0xFF3A2C0C),
    onPrimaryContainer = Color(0xFFFFD78A),
    secondaryContainer = Color(0xFFFFB938),
    onSecondaryContainer = Ink,
    background = Color(0xFF0B0B0C),
    onBackground = Color(0xFFF7F7F5),
    surface = Color(0xFF19191B),
    onSurface = Color(0xFFF7F7F5),
    surfaceVariant = Color(0xFF242427),
    surfaceContainerHigh = Color(0xFF242427),
    onSurfaceVariant = Color(0xFFB4B4B8),
    outline = Color(0xFF3A3A3E),
    outlineVariant = Color(0xFF2C2C30),
)

private val GalleryColors = lightColorScheme(
    primary = Ink,
    onPrimary = Color.White,
    secondary = Color(0xFF9A5B00),
    secondaryContainer = Ink,
    onSecondaryContainer = Color.White,
    background = Color.White,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF3F3F1),
    // The dialogs use this. The usual color of the library is violet.
    surfaceContainerHigh = Color.White,
    onSurfaceVariant = Color(0xFF5C5C60),
    outline = Color(0xFFD6D6D3),
    outlineVariant = Color(0xFFE8E8E5),
)

/** Anek has Latin and Devanagari in one design, so English and Hindi look the same. */
@OptIn(ExperimentalTextApi::class)
private fun anek(weight: Int, width: Float = 100f) = Font(
    R.font.anek,
    FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(width)),
)

private val Body = FontFamily(anek(400), anek(500), anek(600))
private val Display = FontFamily(anek(700, width = 94f))

// The font draws its letters high in the line. This moves them down, to the middle of buttons.
private val Center = BaselineShift(-0.11f)

private fun style(family: FontFamily, weight: Int, size: Int, line: Int, spacing: Double = 0.0) =
    TextStyle(fontFamily = family, fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing.sp, baselineShift = Center)

private val StudioType = Typography(
    displaySmall = style(Display, 700, 34, 38, -0.5),
    headlineMedium = style(Display, 700, 28, 34, -0.3),
    headlineSmall = style(Display, 700, 24, 30, -0.2),
    titleLarge = style(Body, 600, 20, 26),
    titleMedium = style(Body, 600, 17, 22),
    bodyLarge = style(Body, 400, 17, 24),
    bodyMedium = style(Body, 400, 15, 21),
    bodySmall = style(Body, 400, 13, 18),
    labelLarge = style(Body, 600, 16, 22),
    labelMedium = style(Body, 600, 13, 18),
    labelSmall = style(Body, 600, 12, 16),
)

@Composable
fun GalleryTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = GalleryColors, typography = StudioType, content = content)

@Composable
fun CameraTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = CameraColors, typography = StudioType, content = content)
