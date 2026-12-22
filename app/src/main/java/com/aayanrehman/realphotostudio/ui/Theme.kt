package com.aayanrehman.realphotostudio.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.aayanrehman.realphotostudio.R

/** "Warm Brass and Contact Sheet": a dark camera body and a light paper gallery. */
val Ready = Color(0xFF6FBF8B)

private val CameraColors = darkColorScheme(
    primary = Color(0xFFD4A853),
    onPrimary = Color(0xFF121210),
    background = Color(0xFF121210),
    onBackground = Color(0xFFF3EFE7),
    surface = Color(0xFF1C1B18),
    onSurface = Color(0xFFF3EFE7),
    onSurfaceVariant = Color(0xFFABA599),
    outline = Color(0xFF35322C),
)

private val GalleryColors = lightColorScheme(
    primary = Color(0xFF1A1916),
    onPrimary = Color(0xFFF6F2EA),
    secondary = Color(0xFF7A5B1F),
    background = Color(0xFFF6F2EA),
    onBackground = Color(0xFF1A1916),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1916),
    onSurfaceVariant = Color(0xFF5E584E),
    outline = Color(0xFFDDD6C9),
)

private val Tiro = FontFamily(Font(R.font.tiro_regular))
private val Mukta = FontFamily(
    Font(R.font.mukta_regular),
    Font(R.font.mukta_semibold, FontWeight.SemiBold),
)

// The line heights leave space for Hindi vowel signs.
private val StudioType = Typography(
    displaySmall = TextStyle(fontFamily = Tiro, fontSize = 34.sp, lineHeight = 44.sp),
    headlineSmall = TextStyle(fontFamily = Tiro, fontSize = 26.sp, lineHeight = 36.sp),
    titleMedium = TextStyle(fontFamily = Tiro, fontSize = 20.sp, lineHeight = 28.sp),
    bodyMedium = TextStyle(fontFamily = Mukta, fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = Mukta, fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = Mukta, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp),
    labelMedium = TextStyle(fontFamily = Mukta, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
)

@Composable
fun GalleryTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = GalleryColors, typography = StudioType, content = content)

@Composable
fun CameraTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = CameraColors, typography = StudioType, content = content)
