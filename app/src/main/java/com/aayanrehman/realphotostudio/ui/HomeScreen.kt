package com.aayanrehman.realphotostudio.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.R
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.shoot.PhotoStore
import com.aayanrehman.realphotostudio.shoot.SHOTS
import com.aayanrehman.realphotostudio.shoot.Shot
import com.composables.icons.lucide.R as Lucide
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Export { IDLE, BUSY, DONE, FAILED }

@Composable
fun HomeScreen(store: PhotoStore, language: Language, onLanguage: (Language) -> Unit, onShot: (Shot) -> Unit) {
    val photos = remember { SHOTS.mapNotNull { shot -> store.kept(shot.id)?.let { shot.id to it } }.toMap() }
    var export by remember { mutableStateOf(Export.IDLE) }
    val scope = rememberCoroutineScope()

    HomeContent(
        photos = photos,
        language = language,
        export = export,
        canExport = store.canExport,
        onLanguage = onLanguage,
        onShot = onShot,
        onExport = {
            export = Export.BUSY
            scope.launch {
                export = try {
                    withContext(Dispatchers.IO) { photos.values.forEach(store::export) }
                    Export.DONE
                } catch (_: IOException) {
                    Export.FAILED
                }
            }
        },
    )
}

@Composable
fun HomeContent(
    photos: Map<String, File>,
    language: Language,
    export: Export,
    canExport: Boolean,
    onLanguage: (Language) -> Unit,
    onShot: (Shot) -> Unit,
    onExport: () -> Unit,
) {
    val glass = rememberHazeState()
    val next = SHOTS.firstOrNull { it.id !in photos }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize().hazeSource(glass).verticalScroll(rememberScrollState())) {
            Hero(photos.size, language)
            Column(Modifier.padding(horizontal = 16.dp).padding(top = 18.dp), Arrangement.spacedBy(12.dp)) {
                SHOTS.chunked(2).forEach { row ->
                    Row(Modifier.height(IntrinsicSize.Max), Arrangement.spacedBy(12.dp)) {
                        row.forEach { shot ->
                            ShotCard(shot, photos[shot.id], shot == next, language, Modifier.weight(1f).fillMaxHeight()) { onShot(shot) }
                        }
                    }
                }
            }
            // Lets the last cards scroll above the glass bar.
            Box(Modifier.navigationBarsPadding().height(124.dp))
        }

        Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp)) {
            LanguageSwitch(language, glass, onLanguage)
        }
        ActionBar(
            started = photos.isNotEmpty(),
            finished = next == null,
            language = language,
            export = export,
            canExport = canExport,
            onNext = { next?.let(onShot) },
            onExport = onExport,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(12.dp).glass(glass),
        )
    }
}

@Composable
private fun Hero(done: Int, language: Language) {
    val glass = rememberHazeState()
    Box(Modifier.fillMaxWidth().aspectRatio(0.92f)) {
        Image(
            painterResource(R.drawable.home_hero),
            null,
            Modifier.fillMaxSize().hazeSource(glass),
            contentScale = ContentScale.Crop,
        )
        Column(
            Modifier.align(Alignment.BottomCenter).padding(16.dp).fillMaxWidth().glass(glass).padding(20.dp),
        ) {
            Text(
                language.pick("Your real photos,\nwell directed.", "आपकी असली तस्वीरें,\nसही निर्देशन में।"),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                when (done) {
                    0 -> language.pick("Four photos. A voice guides you.", "चार तस्वीरें। आवाज़ राह दिखाएगी।")
                    SHOTS.size -> language.pick("Your set is ready.", "आपका सेट तैयार है।")
                    else -> language.pick("$done of ${SHOTS.size} photos done", "${SHOTS.size} में से $done तस्वीरें पूरी")
                },
                Modifier.padding(top = 6.dp, bottom = 14.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
            )
            StepProgress(done, SHOTS.size)
        }
    }
}

@Composable
private fun ActionBar(
    started: Boolean,
    finished: Boolean,
    language: Language,
    export: Export,
    canExport: Boolean,
    onNext: () -> Unit,
    onExport: () -> Unit,
    modifier: Modifier,
) {
    Column(modifier.padding(10.dp)) {
        val status = when (export) {
            Export.DONE -> language.pick("Saved to your gallery.", "गैलरी में सेव हो गया।")
            Export.FAILED -> language.pick("The photos did not save. Try again.", "सेव नहीं हुआ। फिर कोशिश कीजिए।")
            else -> null
        }
        status?.let {
            Text(
                it,
                Modifier.padding(start = 8.dp, end = 8.dp, bottom = 10.dp, top = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val canSave = export != Export.BUSY && export != Export.DONE
            val save = language.pick("Save photos", "सेव करें")
            if (started && canExport && !finished) {
                SecondaryButton(save, Modifier.weight(1f), Lucide.drawable.lucide_ic_download, canSave, onExport)
            }
            if (!finished) {
                val text = if (started) language.pick("Continue", "आगे बढ़ें") else language.pick("Start the shoot", "शूट शुरू करें")
                PrimaryButton(text, Modifier.weight(1f), Lucide.drawable.lucide_ic_camera, onClick = onNext)
            } else if (canExport) {
                PrimaryButton(save, Modifier.weight(1f), Lucide.drawable.lucide_ic_download, canSave, onExport)
            }
        }
    }
}

/** A print on the contact sheet. An empty print shows the framing of that photo. */
@Composable
private fun ShotCard(shot: Shot, photo: File?, isNext: Boolean, language: Language, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(if (isNext) 1.5.dp else 1.dp, if (isNext) colors.secondary else colors.outline),
    ) {
        Column(Modifier.padding(8.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(0.9f).clip(RoundedCornerShape(12.dp)).background(colors.background)) {
                if (photo != null) {
                    Photo(photo, shot.title(language), 8, ContentScale.Crop, Modifier.fillMaxSize())
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp).background(colors.primary, CircleShape),
                        Alignment.Center,
                    ) {
                        Icon(painterResource(Lucide.drawable.lucide_ic_check), null, Modifier.size(14.dp), colors.onPrimary)
                    }
                } else {
                    Silhouette(
                        shot.spec,
                        colors.secondary.copy(alpha = 0.55f),
                        Modifier.fillMaxSize(),
                        fill = colors.outline.copy(alpha = 0.55f),
                    )
                }
            }
            Text(
                shot.title(language),
                Modifier.padding(start = 6.dp, top = 10.dp),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
            )
            Text(
                shot.tip(language),
                Modifier.padding(start = 6.dp, end = 4.dp, bottom = 6.dp),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}
