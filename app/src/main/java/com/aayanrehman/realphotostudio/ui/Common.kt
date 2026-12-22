package com.aayanrehman.realphotostudio.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.aayanrehman.realphotostudio.R
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.director.ShotSpec
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun Language.pick(english: String, hindi: String) = if (this == Language.HINDI) hindi else english

private fun firstFrame(video: File): Bitmap? {
    val reader = MediaMetadataRetriever()
    return try {
        reader.setDataSource(video.path)
        reader.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 720, 720)
    } catch (_: RuntimeException) {
        null // The file is not a complete video.
    } finally {
        reader.release()
    }
}

/** The bold style of the app font, for text on photos. */
fun titleFont(context: Context): Typeface {
    // Android 9 cannot change the weight of this font.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return context.resources.getFont(R.font.anek)
    val font = android.graphics.fonts.Font.Builder(context.resources, R.font.anek).setFontVariationSettings("'wght' 700").build()
    return Typeface.CustomFallbackBuilder(android.graphics.fonts.FontFamily.Builder(font).build()).setSystemFallback("sans-serif").build()
}

/** Loads a photo, or the first picture of a video, off the main thread, at a size that is safe for memory. */
@Composable
fun Photo(file: File, description: String?, sampleSize: Int, scale: ContentScale, modifier: Modifier = Modifier) {
    val bitmap by produceState<ImageBitmap?>(null, file, file.lastModified()) {
        value = withContext(Dispatchers.IO) {
            try {
                if (file.extension == "mp4") return@withContext firstFrame(file)?.asImageBitmap()
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, _, _ ->
                    decoder.setTargetSampleSize(sampleSize)
                }.asImageBitmap()
            } catch (_: IOException) {
                null
            }
        }
    }
    bitmap?.let { Image(it, description, modifier, contentScale = scale) }
}

/**
 * Shows where the person must be in the photo. It uses the same targets as the director,
 * so the drawing is always correct.
 */
@Composable
fun Silhouette(spec: ShotSpec, color: Color, modifier: Modifier = Modifier, dashed: Boolean = false, fill: Color? = null) {
    Canvas(modifier) {
        val head = (spec.faceHeight.start + spec.faceHeight.endInclusive) / 2 * size.height
        val centerY = (spec.faceCenterY.start + spec.faceCenterY.endInclusive) / 2 * size.height
        val centerX = size.width / 2
        val headWidth = head * 0.76f
        val neck = head * 0.20f
        val shoulder = head * 0.98f
        val neckY = centerY + head * 0.44f
        val shoulderY = centerY + head * 0.92f
        val bottom = (centerY + head * 6.2f).coerceAtMost(size.height * 1.02f)

        val body = Path().apply {
            moveTo(centerX - neck, neckY)
            cubicTo(centerX - neck, shoulderY - head * 0.12f, centerX - shoulder, shoulderY - head * 0.12f, centerX - shoulder, shoulderY + head * 0.4f)
            lineTo(centerX - shoulder * 0.86f, bottom)
            lineTo(centerX + shoulder * 0.86f, bottom)
            lineTo(centerX + shoulder, shoulderY + head * 0.4f)
            cubicTo(centerX + shoulder, shoulderY - head * 0.12f, centerX + neck, shoulderY - head * 0.12f, centerX + neck, neckY)
        }
        val face = Rect(Offset(centerX - headWidth / 2, centerY - head / 2), Size(headWidth, head))
        if (fill != null) {
            drawPath(body, fill)
            drawOval(fill, face.topLeft, face.size)
        }
        val dash = if (dashed) PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 7.dp.toPx())) else null
        val stroke = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, pathEffect = dash)
        drawPath(body, color, style = stroke)
        drawOval(color, face.topLeft, face.size, style = stroke)
    }
}

/** Makes the status bar icons visible on a light or a dark screen. */
@Composable
fun SystemBars(lightBackground: Boolean) {
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    SideEffect {
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = lightBackground
            isAppearanceLightNavigationBars = lightBackground
        }
    }
}
