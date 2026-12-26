package com.aayanrehman.realphotostudio.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.shoot.Pack
import com.aayanrehman.realphotostudio.shoot.SEAL_EDGE
import com.aayanrehman.realphotostudio.shoot.SEAL_SIZE
import com.aayanrehman.realphotostudio.shoot.Shot
import com.aayanrehman.realphotostudio.shoot.Txt
import com.aayanrehman.realphotostudio.shoot.isRound
import com.composables.icons.lucide.R as Lucide
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.io.File
import kotlinx.coroutines.launch

/** The photo is sharp in the middle. The same photo, behind glass, fills the screen. [best] is the photo that the app prefers. [real] is the number of this real photo. 0 shows no seal. */
@Composable
fun ReviewScreen(photos: List<File>, best: Int, shot: Shot, pack: Pack?, language: Language, onRetake: () -> Unit, onKeep: (File) -> Unit, done: Set<String> = emptySet(), real: Int = 0) {
    val glass = rememberHazeState()
    var selected by remember(photos) { mutableIntStateOf(best.coerceIn(photos.indices)) }
    val photo = photos[selected]
    // This photo is the last one of the set.
    val completes = pack != null && pack.shots.size > 1 && pack.shots.all { it == shot || it.id in done }
    var ready by remember(photos) { mutableStateOf(false) }
    val arrive = remember(photos) { Animatable(if (motionOn()) 0f else 1f) }
    val flash = remember(photos) { Animatable(if (motionOn()) 0.85f else 0f) }
    var hit by remember(photos) { mutableStateOf(false) }
    val shake = remember(photos) { Animatable(0f) }
    LaunchedEffect(hit) { if (hit && motionOn()) { shake.snapTo(1f); shake.animateTo(0f, spring(0.3f, Spring.StiffnessMedium)) } }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(ready) {
        if (!ready) return@LaunchedEffect
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        launch { flash.animateTo(0f, tween(420)) }
        arrive.animateTo(1f, spring(0.58f, Spring.StiffnessLow))
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Photo(photo, null, 8, ContentScale.Crop, Modifier.fillMaxSize().hazeSource(glass))
        Column(Modifier.fillMaxSize().glass(glass, RectangleShape, dark = true, edge = false).safeDrawingPadding().padding(16.dp)) {
            Text(
                if (completes) language.pick("That is the full set!", "पूरा सेट तैयार!") else praise(photos.first()).of(language),
                Modifier.padding(start = 4.dp, top = 8.dp),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                shot.title.of(language) + if (photos.size > 1) language.pick(" · We chose the best of ${photos.size}", " · ${photos.size} में से सबसे अच्छी") else "",
                Modifier.padding(start = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
            )
            if (pack != null && pack.shots.size > 1) SetBar(pack, shot, done, arrive.value, language)
            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 16.dp), Alignment.Center) {
                val moving = Modifier.aspectRatio(3f / 4f).graphicsLayer {
                    scaleX = 0.8f + 0.2f * arrive.value
                    scaleY = scaleX
                    rotationZ = -5f * (1f - arrive.value) + 0.6f * shake.value
                    translationY = 5.dp.toPx() * shake.value
                }
                Box(moving.clip(PanelShape)) {
                    Photo(photo, shot.title.of(language), 2, ContentScale.Crop, Modifier.fillMaxSize()) { ready = true }
                    if (ready && flash.value > 0f) Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = flash.value)))
                }
                if (real > 0) {
                    BoxWithConstraints(moving) {
                        Seal(ready, photo.lastModified(), Modifier.align(Alignment.BottomEnd).padding(maxWidth * SEAL_EDGE).size(maxWidth * SEAL_SIZE)) { hit = true }
                    }
                }
                Sparks(if (real > 0) hit else ready, Modifier.fillMaxSize(), big = completes || isRound(real))
            }
            if (real > 0) {
                Text(
                    language.pick("Real photo #$real", "असली फ़ोटो #$real"),
                    Modifier.align(Alignment.CenterHorizontally).padding(bottom = 14.dp).pops(hit),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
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

private val Praise = listOf(
    Txt("That's the one", "यही है वो तस्वीर"), Txt("Look at you", "क्या बात है"), Txt("Frame this", "इसे फ़्रेम कीजिए"),
    Txt("Effortless", "एकदम सहज"), Txt("Oh, this is good", "वाह, बढ़िया है"), Txt("New profile photo?", "नई प्रोफ़ाइल फ़ोटो?"),
)

/** Different words for each photo. The same photo keeps its words. */
private fun praise(photo: File) = Praise[((photo.lastModified() / 1000) % Praise.size).toInt()]

/** One part for each photo of the set. The part of the new photo fills now. */
@Composable
private fun SetBar(pack: Pack, shot: Shot, done: Set<String>, arrive: Float, language: Language) {
    val have = pack.shots.count { it == shot || it.id in done }
    val name = language.pick("$have of ${pack.shots.size} photos", "${pack.shots.size} में से $have फ़ोटो")
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 12.dp).semantics { contentDescription = name }, Arrangement.spacedBy(6.dp)) {
        pack.shots.forEach { item ->
            val full = if (item == shot) arrive.coerceIn(0f, 1f) else if (item.id in done) 1f else 0f
            Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f))) {
                Box(Modifier.fillMaxWidth(full).height(6.dp).background(MaterialTheme.colorScheme.primary))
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
