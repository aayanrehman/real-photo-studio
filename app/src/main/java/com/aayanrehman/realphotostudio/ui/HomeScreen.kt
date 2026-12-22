package com.aayanrehman.realphotostudio.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.shoot.PhotoStore
import com.aayanrehman.realphotostudio.shoot.SHOTS
import com.aayanrehman.realphotostudio.shoot.Shot
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Export { IDLE, BUSY, DONE, FAILED }

@Composable
fun HomeScreen(store: PhotoStore, language: Language, onLanguage: (Language) -> Unit, onShot: (Shot) -> Unit) {
    val kept = remember { SHOTS.associateWith { store.kept(it.id) } }
    val next = SHOTS.firstOrNull { kept[it] == null }
    val photos = kept.values.filterNotNull()
    var export by remember { mutableStateOf(Export.IDLE) }
    val scope = rememberCoroutineScope()

    fun exportAll() {
        export = Export.BUSY
        scope.launch {
            export = try {
                withContext(Dispatchers.IO) { photos.forEach(store::export) }
                Export.DONE
            } catch (_: IOException) {
                Export.FAILED
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(horizontal = 20.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(
                "Real Photo Studio",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            // The button shows the language that a tap selects.
            TextButton(onClick = { onLanguage(language.pickOther()) }) {
                Text(
                    language.pick("हिन्दी", "English"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Text(
                language.pick("Your real photos,\nwell directed.", "आपकी असली तस्वीरें,\nसही निर्देशन में।"),
                Modifier.padding(top = 20.dp, bottom = 24.dp),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            SHOTS.chunked(2).forEach { row ->
                Row(Modifier.padding(bottom = 14.dp), Arrangement.spacedBy(14.dp)) {
                    row.forEach { shot ->
                        ShotCard(shot, kept[shot], language, Modifier.weight(1f)) { onShot(shot) }
                    }
                }
            }
        }

        val status = when (export) {
            Export.DONE -> language.pick("Saved to your gallery.", "गैलरी में सेव हो गया।")
            Export.FAILED -> language.pick("The photos did not save. Try again.", "सेव नहीं हुआ। फिर कोशिश कीजिए।")
            else -> null
        }
        status?.let {
            Text(it, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), Arrangement.spacedBy(12.dp)) {
            if (next != null) {
                PrimaryButton(
                    if (photos.isEmpty()) language.pick("Start the shoot", "शूट शुरू करें")
                    else language.pick("Continue", "आगे बढ़ें"),
                    Modifier.weight(1f),
                ) { onShot(next) }
            }
            if (photos.isNotEmpty() && store.canExport) {
                val text = language.pick("Save photos", "फ़ोटो सेव करें")
                val enabled = export != Export.BUSY && export != Export.DONE
                if (next == null) {
                    PrimaryButton(text, Modifier.weight(1f), enabled, ::exportAll)
                } else {
                    SecondaryButton(text, Modifier.weight(1f), enabled, ::exportAll)
                }
            }
        }
    }
}

private fun Language.pickOther() = if (this == Language.HINDI) Language.ENGLISH else Language.HINDI

/** A print on the contact sheet. An empty print shows the tip for that photo. */
@Composable
private fun ShotCard(shot: Shot, photo: File?, language: Language, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(4.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.padding(8.dp)) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(0.82f).background(MaterialTheme.colorScheme.background),
                Alignment.BottomStart,
            ) {
                if (photo != null) {
                    Photo(photo, shot.title(language), 8, ContentScale.Crop, Modifier.fillMaxSize())
                } else {
                    Text(
                        shot.tip(language),
                        Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                shot.title(language),
                Modifier.padding(start = 4.dp, top = 10.dp, bottom = 4.dp),
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}
