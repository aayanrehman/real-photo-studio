package com.aayanrehman.realphotostudio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.shoot.Shot
import com.composables.icons.lucide.R as Lucide
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.io.File

/** The photo is sharp in the middle. The same photo, behind glass, fills the screen. */
@Composable
fun ReviewScreen(photo: File, shot: Shot, language: Language, onRetake: () -> Unit, onKeep: () -> Unit) {
    val glass = rememberHazeState()
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Photo(photo, null, 8, ContentScale.Crop, Modifier.fillMaxSize().hazeSource(glass))
        Column(
            Modifier.fillMaxSize().glass(glass, RectangleShape, dark = true, edge = false).safeDrawingPadding().padding(16.dp),
        ) {
            Text(
                shot.title(language),
                Modifier.padding(start = 4.dp, top = 4.dp),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                language.pick("Do you like this one?", "क्या यह तस्वीर पसंद है?"),
                Modifier.padding(start = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 16.dp), Alignment.Center) {
                Photo(
                    photo,
                    shot.title(language),
                    2,
                    ContentScale.Crop,
                    Modifier.aspectRatio(3f / 4f).clip(PanelShape),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SecondaryButton(
                    language.pick("Retake", "फिर से लें"), Modifier.weight(1f), Lucide.drawable.lucide_ic_rotate_ccw, onClick = onRetake,
                )
                PrimaryButton(
                    language.pick("Keep", "रखें"), Modifier.weight(1f), Lucide.drawable.lucide_ic_check, onClick = onKeep,
                )
            }
        }
    }
}
