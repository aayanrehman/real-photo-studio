package com.aayanrehman.realphotostudio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.shoot.Pack
import com.aayanrehman.realphotostudio.shoot.Shot
import com.composables.icons.lucide.R as Lucide
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.io.File

/** The photo is sharp in the middle. The same photo, behind glass, fills the screen. [best] is the photo that the app prefers. */
@Composable
fun ReviewScreen(photos: List<File>, best: Int, shot: Shot, pack: Pack?, language: Language, onRetake: () -> Unit, onKeep: (File) -> Unit) {
    val glass = rememberHazeState()
    var selected by remember(photos) { mutableIntStateOf(best.coerceIn(photos.indices)) }
    val photo = photos[selected]
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Photo(photo, null, 8, ContentScale.Crop, Modifier.fillMaxSize().hazeSource(glass))
        Column(Modifier.fillMaxSize().glass(glass, RectangleShape, dark = true, edge = false).safeDrawingPadding().padding(16.dp)) {
            Text(
                language.pick("Happy with this one?", "यह तस्वीर पसंद आई?"),
                Modifier.padding(start = 4.dp, top = 8.dp),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            val place = pack?.let { " · ${it.shots.indexOf(shot) + 1}/${it.shots.size}" }.orEmpty()
            Text(
                shot.title.of(language) + place + if (photos.size > 1) language.pick(" · We chose the best of ${photos.size}", " · ${photos.size} में से सबसे अच्छी") else "",
                Modifier.padding(start = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
            )
            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 16.dp), Alignment.Center) {
                Photo(photo, shot.title.of(language), 2, ContentScale.Crop, Modifier.aspectRatio(3f / 4f).clip(PanelShape))
            }
            if (photos.size > 1) {
                Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
                    photos.forEachIndexed { index, file -> Choice(file, index, index == selected, index == best, language) { selected = index } }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SecondaryButton(language.pick("Retake", "फिर से लें"), Modifier.weight(1f), Lucide.drawable.lucide_ic_rotate_ccw, onClick = onRetake)
                PrimaryButton(language.pick("Keep", "रखें"), Modifier.weight(1f), Lucide.drawable.lucide_ic_check, onClick = { onKeep(photo) })
            }
        }
    }
}

@Composable
private fun Choice(file: File, index: Int, selected: Boolean, best: Boolean, language: Language, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val name = language.pick("Photo ${index + 1}", "फ़ोटो ${index + 1}") + if (best) language.pick(", the best", ", सबसे अच्छी") else ""
    Box(
        Modifier.size(54.dp, 72.dp).clip(shape).selectable(selected, role = Role.RadioButton, onClick = onClick)
            .border(if (selected) 2.5.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.4f), shape),
    ) {
        Photo(file, name, 8, ContentScale.Crop, Modifier.fillMaxSize())
        if (best) {
            Box(Modifier.align(Alignment.BottomEnd).padding(5.dp).size(20.dp).background(MaterialTheme.colorScheme.primary, CircleShape), Alignment.Center) {
                Icon(painterResource(Lucide.drawable.lucide_ic_star), null, Modifier.size(12.dp), MaterialTheme.colorScheme.onPrimary)
            }
        }
    }
}
