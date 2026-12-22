package com.aayanrehman.realphotostudio.ui

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.shoot.Crop
import com.aayanrehman.realphotostudio.shoot.Edits
import com.aayanrehman.realphotostudio.shoot.Txt
import com.aayanrehman.realphotostudio.shoot.reshape
import com.composables.icons.lucide.R as Lucide
import kotlin.math.roundToInt

private enum class EditTool(val title: Txt, @DrawableRes val icon: Int, val get: (Edits) -> Float, val set: (Edits, Float) -> Edits) {
    LIGHT(Txt("Light", "रोशनी"), Lucide.drawable.lucide_ic_sun_medium, { it.brightness }, { e, v -> e.copy(brightness = v) }),
    CONTRAST(Txt("Contrast", "कंट्रास्ट"), Lucide.drawable.lucide_ic_contrast, { it.contrast }, { e, v -> e.copy(contrast = v) }),
    WARMTH(Txt("Warmth", "गर्माहट"), Lucide.drawable.lucide_ic_thermometer, { it.warmth }, { e, v -> e.copy(warmth = v) }),
    COLOR(Txt("Color", "रंग"), Lucide.drawable.lucide_ic_droplet, { it.color }, { e, v -> e.copy(color = v) }),
    CROP(Txt("Crop", "क्रॉप"), Lucide.drawable.lucide_ic_crop, { 0f }, { e, _ -> e }),
}

/** [preview] is a small copy of the photo. The save uses the full photo. */
@Composable
fun EditScreen(preview: Bitmap?, saving: Boolean, language: Language, onCancel: () -> Unit, onSave: (Edits) -> Unit, first: Edits = Edits()) {
    var edits by remember { mutableStateOf(first) }
    var tool by remember { mutableStateOf(EditTool.LIGHT) }
    val colors = MaterialTheme.colorScheme

    Column(Modifier.fillMaxSize().background(colors.background).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            ToolButton(Lucide.drawable.lucide_ic_x, language.pick("Close without a save", "बिना सेव बंद करें"), onClick = onCancel)
            TextButton({ edits = Edits() }, enabled = edits != Edits() && !saving) {
                Text(language.pick("Reset", "रीसेट"), style = MaterialTheme.typography.labelLarge)
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp), Alignment.Center) {
            if (preview != null) {
                val shaped = remember(preview, edits.quarterTurns, edits.crop) { preview.reshape(edits).asImageBitmap() }
                Image(
                    shaped, language.pick("Preview", "प्रीव्यू"), Modifier.fillMaxSize(), contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.colorMatrix(ColorMatrix(edits.matrix())),
                )
            }
        }
        Box(Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(horizontal = 16.dp), Alignment.Center) {
            if (tool == EditTool.CROP) {
                Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    ToolButton(
                        Lucide.drawable.lucide_ic_rotate_cw, language.pick("Rotate", "घुमाएँ"), background = colors.surfaceVariant,
                    ) { edits = edits.copy(quarterTurns = (edits.quarterTurns + 1) % 4) }
                    Crop.entries.forEach { crop -> Chip(crop.title.of(language), edits.crop == crop) { edits = edits.copy(crop = crop) } }
                }
            } else {
                val value = tool.get(edits)
                val name = tool.title.of(language)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$name ${(value * 100).roundToInt()}", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                    StudioSlider(value, name, -1f..1f) { edits = tool.set(edits, it) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            EditTool.entries.forEach { item ->
                LabeledAction(item.icon, item.title.of(language), Modifier.weight(1f), active = item == tool) { tool = item }
            }
        }
        PrimaryButton(
            if (saving) language.pick("Saving", "सेव हो रही है") else language.pick("Save a copy", "कॉपी सेव करें"),
            Modifier.fillMaxWidth().padding(16.dp), Lucide.drawable.lucide_ic_check, enabled = preview != null && !saving && edits != Edits(),
        ) { onSave(edits) }
    }
}
