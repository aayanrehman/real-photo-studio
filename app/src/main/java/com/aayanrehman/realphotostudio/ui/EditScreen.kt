package com.aayanrehman.realphotostudio.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aayanrehman.realphotostudio.R
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.proof.honest
import com.aayanrehman.realphotostudio.shoot.Backdrop
import com.aayanrehman.realphotostudio.shoot.Crop
import com.aayanrehman.realphotostudio.shoot.Edits
import com.aayanrehman.realphotostudio.shoot.Look
import com.aayanrehman.realphotostudio.shoot.Mask
import com.aayanrehman.realphotostudio.shoot.Style
import com.aayanrehman.realphotostudio.shoot.autoEdits
import com.aayanrehman.realphotostudio.shoot.drawVignette
import com.aayanrehman.realphotostudio.shoot.repaint
import com.aayanrehman.realphotostudio.shoot.StrokeLayer
import com.aayanrehman.realphotostudio.shoot.TextLayer
import com.aayanrehman.realphotostudio.shoot.Txt
import com.aayanrehman.realphotostudio.shoot.drawLayers
import com.aayanrehman.realphotostudio.shoot.reshape
import com.aayanrehman.realphotostudio.shoot.textAt
import com.composables.icons.lucide.R as Lucide
import java.io.IOException
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class EditTool(val title: Txt, @DrawableRes val icon: Int) {
    LOOK(Txt("Looks", "लुक"), Lucide.drawable.lucide_ic_wand_sparkles),
    BACKGROUND(Txt("Behind", "बैकग्राउंड"), Lucide.drawable.lucide_ic_image),
    STYLE(Txt("Styles", "स्टाइल"), Lucide.drawable.lucide_ic_palette),
    TEXT(Txt("Text", "टेक्स्ट"), Lucide.drawable.lucide_ic_type),
    STICKER(Txt("Stickers", "स्टिकर"), Lucide.drawable.lucide_ic_smile),
    DRAW(Txt("Draw", "ड्रॉ"), Lucide.drawable.lucide_ic_pencil),
    CROP(Txt("Crop", "क्रॉप"), Lucide.drawable.lucide_ic_crop),
    LIGHT(Txt("Light", "रोशनी"), Lucide.drawable.lucide_ic_sun_medium),
    CONTRAST(Txt("Contrast", "कंट्रास्ट"), Lucide.drawable.lucide_ic_contrast),
    WARMTH(Txt("Warmth", "गर्माहट"), Lucide.drawable.lucide_ic_thermometer),
    COLOR(Txt("Color", "रंग"), Lucide.drawable.lucide_ic_droplet),
    SHARP(Txt("Sharp", "बारीकी"), Lucide.drawable.lucide_ic_triangle),
    CORNERS(Txt("Corners", "कोने"), Lucide.drawable.lucide_ic_aperture),
}

private data class InkColor(val name: Txt, val color: Color)

private val Inks = listOf(
    InkColor(Txt("White", "सफ़ेद"), Color.White), InkColor(Txt("Black", "काला"), Color(0xFF141414)),
    InkColor(Txt("Yellow", "पीला"), Color(0xFFFFC93C)), InkColor(Txt("Red", "लाल"), Color(0xFFF0443E)),
    InkColor(Txt("Pink", "गुलाबी"), Color(0xFFFF6FAE)), InkColor(Txt("Green", "हरा"), Color(0xFF3DBE74)),
    InkColor(Txt("Blue", "नीला"), Color(0xFF3B8CFF)),
)

private val Stickers = listOf("❤️", "😂", "😍", "🔥", "✨", "🎉", "😎", "🙏", "👍", "🥳", "🌸", "🌙", "⭐", "☕", "🎂", "💯", "📍", "🇮🇳")

/** [preview] is a small copy of the photo. The save uses the full photo. */
@Composable
fun EditScreen(
    preview: Bitmap?,
    saving: Boolean,
    language: Language,
    onCancel: () -> Unit,
    onSave: (Edits) -> Unit,
    first: Edits = Edits(),
    firstTool: EditTool = EditTool.LOOK,
    /** True when the photo has the Captured Real badge. */
    real: Boolean = false,
    /** Finds the subject of the photo. Null when there is none. */
    onMask: suspend (Bitmap) -> Mask? = { null },
) {
    val context = LocalContext.current
    var edits by remember { mutableStateOf(first) }
    var tool by remember { mutableStateOf(firstTool) }
    var ink by remember { mutableStateOf(Inks.first()) }
    var selected by remember { mutableStateOf(first.layers.indexOfLast { it is TextLayer }.takeIf { it >= 0 }) }
    var typing by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    var mask by remember(preview) { mutableStateOf<Mask?>(null) }
    var search by remember(preview) { mutableStateOf(Search.NONE) }
    if (preview != null && (tool == EditTool.BACKGROUND || first.backdrop != null) && search != Search.DONE && search != Search.NOTHING) {
        LaunchedEffect(preview) {
            search = Search.WORKING
            mask = onMask(preview)
            search = if (mask == null) Search.NOTHING else Search.DONE
        }
    }
    /** The photo with the slow changes. The old picture stays until the new one is ready. */
    var painted by remember(preview) { mutableStateOf(preview) }
    LaunchedEffect(preview, mask, edits.backdrop, edits.style, edits.sharpness) {
        painted = if (preview == null || !edits.slow) preview else withContext(Dispatchers.Default) { preview.repaint(edits, mask) { loadScene(context, it, 1_280) } }
    }
    val ownPicture = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) loadPicture(context, uri)?.let { edits = edits.copy(backdrop = Backdrop.Own(it)) }
    }

    /** Changes the text or sticker that the user selected. */
    fun changeText(change: (TextLayer) -> TextLayer) {
        val index = selected ?: return
        val layer = edits.layers.getOrNull(index) as? TextLayer ?: return
        edits = edits.copy(layers = edits.layers.toMutableList().also { it[index] = change(layer) })
    }

    fun addText(text: String, color: Color, size: Float) {
        // Each new item goes a little lower, so that it does not hide the last one.
        val place = 0.3f + 0.12f * (edits.layers.count { it is TextLayer } % 5)
        edits = edits.copy(layers = edits.layers + TextLayer(text, color.toArgb(), y = place, size = size))
        selected = edits.layers.lastIndex
    }

    Column(Modifier.fillMaxSize().background(colors.background).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ToolButton(Lucide.drawable.lucide_ic_x, language.pick("Close without a save", "बिना सेव बंद करें"), onClick = onCancel)
            Box(Modifier.weight(1f))
            if (edits.layers.isNotEmpty()) {
                ToolButton(Lucide.drawable.lucide_ic_undo_2, language.pick("Remove the last item", "पिछली चीज़ हटाएँ")) {
                    edits = edits.copy(layers = edits.layers.dropLast(1))
                    selected = null
                }
            }
            if (preview != null) {
                TextButton({ autoEdits(preview).let { edits = edits.copy(brightness = it.brightness, contrast = it.contrast, warmth = it.warmth, color = it.color) } }, enabled = !saving) {
                    Text(language.pick("Auto fix", "ऑटो ठीक करें"), style = MaterialTheme.typography.labelLarge)
                }
            }
            TextButton({ edits = Edits(); selected = null }, enabled = edits != Edits() && !saving) {
                Text(language.pick("Reset", "रीसेट"), style = MaterialTheme.typography.labelLarge)
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp), Alignment.Center) {
            if (preview != null) {
                Picture(painted ?: preview, edits, tool, ink.color, language, { edits = it }, { selected = it }, ::changeText)
            }
        }
        Box(Modifier.fillMaxWidth().height(96.dp), Alignment.Center) {
            when (tool) {
                EditTool.LOOK -> LookRow(preview, edits, language) { edits = edits.with(it) }
                EditTool.BACKGROUND -> when (search) {
                    Search.DONE -> BackdropRow(edits.backdrop, language, { ownPicture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { edits = edits.copy(backdrop = it) }
                    Search.NOTHING -> Hint(language.pick("The app did not find a person, an animal or an object. For an animal or an object, try again with the internet on.", "ऐप को कोई व्यक्ति, जानवर या चीज़ नहीं मिली। जानवर या चीज़ के लिए इंटरनेट चालू करके फिर कोशिश कीजिए।"))
                    else -> Hint(language.pick("Finding the person…", "व्यक्ति को ढूँढ रहे हैं…"))
                }
                EditTool.STYLE -> ToolRow {
                    Style.entries.forEach { style -> Chip(style.title.of(language), edits.style == style) { edits = edits.copy(style = style) } }
                }
                EditTool.TEXT -> ToolRow {
                    Chip(language.pick("Add text", "टेक्स्ट जोड़ें"), true, icon = Lucide.drawable.lucide_ic_plus) { typing = true }
                    TextTools(selected != null, language, ::changeText)
                    InkRow(ink, language) { new ->
                        ink = new
                        changeText { it.copy(color = new.color.toArgb()) }
                    }
                }
                EditTool.STICKER -> ToolRow {
                    TextTools(selected != null, language, ::changeText)
                    Stickers.forEach { emoji ->
                        Box(Modifier.size(52.dp).clip(CircleShape).clickable(role = Role.Button) { addText(emoji, Color.White, 0.2f) }, Alignment.Center) {
                            Text(emoji, fontSize = 30.sp)
                        }
                    }
                }
                EditTool.DRAW -> ToolRow { InkRow(ink, language) { ink = it } }
                EditTool.CROP -> ToolRow {
                    ToolButton(Lucide.drawable.lucide_ic_rotate_cw, language.pick("Rotate", "घुमाएँ"), background = colors.surfaceVariant) {
                        edits = edits.copy(quarterTurns = (edits.quarterTurns + 1) % 4)
                    }
                    ToolButton(Lucide.drawable.lucide_ic_flip_horizontal_2, language.pick("Mirror", "शीशे जैसा"), active = edits.mirror, background = colors.surfaceVariant) {
                        edits = edits.copy(mirror = !edits.mirror)
                    }
                    Text(language.pick("Tilt", "झुकाव"), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                    StudioSlider(edits.straighten, language.pick("Straighten the photo", "फ़ोटो सीधी करें"), -15f..15f, Modifier.width(150.dp)) {
                        // The slider stops at zero, so that it is easy to go back.
                        edits = edits.copy(straighten = if (abs(it) < 0.6f) 0f else it)
                    }
                    Crop.entries.forEach { crop -> Chip(crop.title.of(language), edits.crop == crop) { edits = edits.copy(crop = crop) } }
                }
                EditTool.LIGHT -> ValueSlider(tool, edits.brightness, language) { edits = edits.copy(brightness = it) }
                EditTool.CONTRAST -> ValueSlider(tool, edits.contrast, language) { edits = edits.copy(contrast = it) }
                EditTool.WARMTH -> ValueSlider(tool, edits.warmth, language) { edits = edits.copy(warmth = it) }
                EditTool.COLOR -> ValueSlider(tool, edits.color, language) { edits = edits.copy(color = it) }
                EditTool.SHARP -> ValueSlider(tool, edits.sharpness, language, 0f..1f) { edits = edits.copy(sharpness = it) }
                EditTool.CORNERS -> ValueSlider(tool, edits.vignette, language, 0f..1f) { edits = edits.copy(vignette = it) }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
            EditTool.entries.forEach { item ->
                LabeledAction(item.icon, item.title.of(language), Modifier.width(72.dp), active = item == tool) { tool = item }
            }
        }
        if (real) {
            Text(
                if (edits.honest) language.pick("The Captured Real badge stays.", "Captured Real बैज रहेगा।") else language.pick("This edit removes the Captured Real badge from the copy.", "इस एडिट से कॉपी का Captured Real बैज हट जाएगा।"),
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall, color = if (edits.honest) colors.onSurfaceVariant else colors.primary,
            )
        }
        PrimaryButton(
            if (saving) language.pick("Saving", "सेव हो रही है") else language.pick("Save a copy", "कॉपी सेव करें"),
            Modifier.fillMaxWidth().padding(16.dp), Lucide.drawable.lucide_ic_check, enabled = preview != null && !saving && edits != Edits(),
        ) { onSave(edits) }
    }

    if (typing) {
        TextDialog(language, onClose = { typing = false }) {
            typing = false
            addText(it, ink.color, 0.1f)
        }
    }
}

@Composable
private fun Picture(
    preview: Bitmap,
    edits: Edits,
    tool: EditTool,
    ink: Color,
    language: Language,
    onEdits: (Edits) -> Unit,
    onSelect: (Int?) -> Unit,
    onText: ((TextLayer) -> TextLayer) -> Unit,
) {
    val shaped = remember(preview, edits.quarterTurns, edits.crop, edits.straighten, edits.mirror) { preview.reshape(edits).asImageBitmap() }
    val font = rememberTitleFont()
    val current by rememberUpdatedState(edits)
    val change by rememberUpdatedState(onEdits)
    val text by rememberUpdatedState(onText)

    val touch = when (tool) {
        EditTool.DRAW -> Modifier.pointerInput(ink) {
            fun point(x: Float, y: Float) = (x / size.width).coerceIn(0f, 1f) to (y / size.height).coerceIn(0f, 1f)
            detectDragGestures(
                onDragStart = { change(current.copy(layers = current.layers + StrokeLayer(listOf(point(it.x, it.y)), ink.toArgb()))) },
            ) { event, _ ->
                val line = current.layers.lastOrNull() as? StrokeLayer ?: return@detectDragGestures
                val longer = line.copy(points = line.points + point(event.position.x, event.position.y))
                change(current.copy(layers = current.layers.dropLast(1) + longer))
            }
        }
        // Drag to move. Pinch to change the size. Turn two fingers to rotate.
        EditTool.TEXT, EditTool.STICKER -> Modifier
            .pointerInput(Unit) { detectTapGestures { onSelect(current.layers.textAt(it.x / size.width, it.y / size.height)) } }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, turn ->
                    text {
                        it.copy(
                            x = (it.x + pan.x / size.width).coerceIn(0f, 1f),
                            y = (it.y + pan.y / size.height).coerceIn(0f, 1f),
                            size = (it.size * zoom).coerceIn(TextSizes),
                            rotation = it.rotation + turn,
                        )
                    }
                }
            }
        else -> Modifier
    }
    Box(Modifier.aspectRatio(shaped.width.toFloat() / shaped.height).clip(RoundedCornerShape(12.dp)).clipToBounds().then(touch)) {
        Image(
            shaped, language.pick("Preview", "प्रीव्यू"), Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds,
            colorFilter = ColorFilter.colorMatrix(ColorMatrix(edits.matrix())),
        )
        Canvas(Modifier.fillMaxSize()) {
            drawContext.canvas.nativeCanvas.drawVignette(edits.vignette, size.width, size.height)
            drawContext.canvas.nativeCanvas.drawLayers(edits.layers, size.width, size.height, font)
        }
    }
}

private val TextSizes = 0.04f..0.6f

/** Buttons for the item that the user selected. They do the same as the gestures. */
@Composable
private fun TextTools(visible: Boolean, language: Language, onText: ((TextLayer) -> TextLayer) -> Unit) {
    if (!visible) return
    ToolButton(Lucide.drawable.lucide_ic_minus, language.pick("Smaller", "छोटा")) { onText { it.copy(size = (it.size / 1.2f).coerceIn(TextSizes)) } }
    ToolButton(Lucide.drawable.lucide_ic_plus, language.pick("Larger", "बड़ा")) { onText { it.copy(size = (it.size * 1.2f).coerceIn(TextSizes)) } }
}

@Composable
private fun ToolRow(content: @Composable () -> Unit) = Row(
    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
    Arrangement.spacedBy(8.dp),
    Alignment.CenterVertically,
) { content() }

private enum class Search { NONE, WORKING, DONE, NOTHING }

@Composable
private fun Hint(text: String) = Text(
    text, Modifier.padding(horizontal = 24.dp), textAlign = TextAlign.Center,
    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
)

private data class BackdropChoice(val title: Txt, val backdrop: Backdrop?)

private val Backdrops = listOf(
    BackdropChoice(Txt("Real", "असली"), null),
    BackdropChoice(Txt("Soft blur", "हल्का ब्लर"), Backdrop.Blur(0.25f)),
    BackdropChoice(Txt("Blur", "ज़्यादा ब्लर"), Backdrop.Blur(1f)),
    BackdropChoice(Txt("Studio", "स्टूडियो"), Backdrop.Scene(R.drawable.bg_studio)),
    BackdropChoice(Txt("Garden", "बगीचा"), Backdrop.Scene(R.drawable.bg_garden)),
    BackdropChoice(Txt("Festive", "त्योहार"), Backdrop.Scene(R.drawable.bg_festive)),
    BackdropChoice(Txt("City", "शहर"), Backdrop.Scene(R.drawable.bg_city)),
    BackdropChoice(Txt("Sunset", "शाम"), Backdrop.Scene(R.drawable.bg_sunset)),
    BackdropChoice(Txt("White", "सफ़ेद"), Backdrop.Plain(0xFFFFFFFF.toInt())),
    BackdropChoice(Txt("Light blue", "हल्का नीला"), Backdrop.Plain(0xFFB9D7EE.toInt())),
    BackdropChoice(Txt("Gray", "स्लेटी"), Backdrop.Plain(0xFF8D9096.toInt())),
)

@Composable
private fun BackdropRow(selected: Backdrop?, language: Language, onOwn: () -> Unit, onBackdrop: (Backdrop?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    @Composable
    fun Item(title: String, active: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) = Column(
        Modifier.width(66.dp).clip(RoundedCornerShape(12.dp)).selectable(active, role = Role.RadioButton, onClick = onClick),
        Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally,
    ) {
        val shape = RoundedCornerShape(12.dp)
        Box(Modifier.size(64.dp).border(2.dp, if (active) colors.primary else Color.Transparent, shape).padding(3.dp).clip(RoundedCornerShape(9.dp)).background(colors.surfaceVariant), Alignment.Center) { content() }
        Text(title, style = MaterialTheme.typography.labelSmall, maxLines = 1, color = if (active) colors.primary else colors.onSurfaceVariant)
    }
    ToolRow {
        Item(language.pick("Your photo", "आपकी फ़ोटो"), selected is Backdrop.Own, onOwn) { Icon(painterResource(Lucide.drawable.lucide_ic_image_plus), null, Modifier.size(24.dp), colors.onSurface) }
        Backdrops.forEach { choice ->
            Item(choice.title.of(language), selected == choice.backdrop, { onBackdrop(choice.backdrop) }) {
                when (val backdrop = choice.backdrop) {
                    is Backdrop.Scene -> Image(painterResource(backdrop.picture), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    is Backdrop.Plain -> Box(Modifier.fillMaxSize().background(Color(backdrop.color)))
                    is Backdrop.Blur -> Icon(painterResource(Lucide.drawable.lucide_ic_droplets), null, Modifier.size(24.dp), colors.onSurface)
                    else -> Icon(painterResource(Lucide.drawable.lucide_ic_ban), null, Modifier.size(24.dp), colors.onSurface)
                }
            }
        }
    }
}

/** A background picture of the app. */
fun loadScene(context: Context, picture: Int, longSide: Int): Bitmap {
    val scene = BitmapFactory.decodeResource(context.resources, picture, BitmapFactory.Options().apply { inScaled = false })
    val scale = longSide.toFloat() / maxOf(scene.width, scene.height)
    return if (scale >= 1f) scene else Bitmap.createScaledBitmap(scene, (scene.width * scale).toInt(), (scene.height * scale).toInt(), true)
}

private fun loadPicture(context: Context, uri: Uri): Bitmap? = try {
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val scale = 2_048f / maxOf(info.size.width, info.size.height)
        if (scale < 1f) decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
    }
} catch (_: IOException) {
    null
} catch (_: SecurityException) {
    null
}

@Composable
private fun InkRow(selected: InkColor, language: Language, onInk: (InkColor) -> Unit) {
    Inks.forEach { ink ->
        val name = ink.name.of(language)
        Box(
            Modifier.size(48.dp).selectable(ink == selected, role = Role.RadioButton) { onInk(ink) }.semantics { contentDescription = name },
            Alignment.Center,
        ) {
            Box(
                Modifier.size(if (ink == selected) 38.dp else 30.dp).background(ink.color, CircleShape)
                    .border(if (ink == selected) 3.dp else 1.dp, if (ink == selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.5f), CircleShape),
            )
        }
    }
}

@Composable
private fun LookRow(preview: Bitmap?, edits: Edits, language: Language, onLook: (Look) -> Unit) {
    val small = remember(preview) { preview?.let { Bitmap.createScaledBitmap(it, 120, 120 * it.height / it.width, true).asImageBitmap() } }
    ToolRow {
        Look.entries.forEach { look ->
            val selected = edits.has(look)
            Column(
                Modifier.width(66.dp).clip(RoundedCornerShape(12.dp)).selectable(selected, role = Role.RadioButton) { onLook(look) },
                Arrangement.spacedBy(4.dp),
                Alignment.CenterHorizontally,
            ) {
                val shape = RoundedCornerShape(12.dp)
                Box(Modifier.size(64.dp).clip(shape).border(2.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, shape)) {
                    if (small != null) {
                        Image(
                            small, null, Modifier.fillMaxSize().padding(3.dp).clip(RoundedCornerShape(9.dp)), FaceCrop, ContentScale.Crop,
                            colorFilter = ColorFilter.colorMatrix(ColorMatrix(Edits().with(look).matrix())),
                        )
                    }
                }
                Text(
                    look.title.of(language), style = MaterialTheme.typography.labelSmall, maxLines = 1,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ValueSlider(tool: EditTool, value: Float, language: Language, range: ClosedFloatingPointRange<Float> = -1f..1f, onValue: (Float) -> Unit) {
    val name = tool.title.of(language)
    Column(Modifier.padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$name ${(value * 100).roundToInt()}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        StudioSlider(value, name, range, onValue = onValue)
    }
}

@Composable
private fun TextDialog(language: Language, onClose: () -> Unit, onDone: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val label = language.pick("Your text", "आपका टेक्स्ट")
    AlertDialog(
        onDismissRequest = onClose,
        text = { OutlinedTextField(text, { text = it.take(120) }, label = { Text(label) }, maxLines = 4) },
        confirmButton = {
            TextButton({ onDone(text.trim()) }, enabled = text.isNotBlank()) {
                Text(language.pick("Add", "जोड़ें"), style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = { TextButton(onClose) { Text(language.pick("Cancel", "रद्द करें"), style = MaterialTheme.typography.labelLarge) } },
    )
}

/** The bold font of the app, for text on photos. It has Latin and Hindi letters. */
@Composable
fun rememberTitleFont(): android.graphics.Typeface {
    val context = LocalContext.current
    return remember { titleFont(context) }
}
