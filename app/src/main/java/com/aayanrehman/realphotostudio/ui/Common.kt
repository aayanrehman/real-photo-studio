package com.aayanrehman.realphotostudio.ui

import android.graphics.ImageDecoder
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.aayanrehman.realphotostudio.director.Language
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun Language.pick(english: String, hindi: String) = if (this == Language.HINDI) hindi else english

private val ButtonShape = RoundedCornerShape(14.dp)
private val ButtonPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, modifier.heightIn(min = 56.dp), enabled, ButtonShape, contentPadding = ButtonPadding) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    OutlinedButton(
        onClick,
        modifier.heightIn(min = 56.dp),
        enabled,
        ButtonShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurfaceVariant),
        contentPadding = ButtonPadding,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
    }
}

/** Loads a photo off the main thread, at a size that is safe for memory. */
@Composable
fun Photo(file: File, description: String, sampleSize: Int, scale: ContentScale, modifier: Modifier = Modifier) {
    val bitmap by produceState<ImageBitmap?>(null, file, file.lastModified()) {
        value = withContext(Dispatchers.IO) {
            try {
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
