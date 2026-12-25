package com.aayanrehman.realphotostudio.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.aayanrehman.realphotostudio.R
import com.aayanrehman.realphotostudio.director.Language
import java.io.File
import java.io.IOException
import androidx.compose.runtime.LaunchedEffect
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
fun Photo(file: File, description: String?, sampleSize: Int, scale: ContentScale, modifier: Modifier = Modifier, onReady: () -> Unit = {}) {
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
    bitmap?.let {
        LaunchedEffect(it) { onReady() }
        Image(it, description, modifier, contentScale = scale)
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
