package com.aayanrehman.realphotostudio.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.shoot.MyPose
import com.aayanrehman.realphotostudio.shoot.peopleText
import com.composables.icons.lucide.R as Lucide

/** The poses that the user added. The first card adds one more. */
@Composable
fun MyPoseRow(poses: List<MyPose>, done: Set<String>, language: Language, edge: PaddingValues, onAdd: () -> Unit, onPose: (MyPose) -> Unit) {
    val card = Modifier.size(120.dp, 160.dp)
    LazyRow(contentPadding = edge, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(
                card.clip(CardShape).background(MaterialTheme.colorScheme.surfaceVariant).clickable(role = Role.Button, onClick = onAdd).padding(12.dp),
                Arrangement.spacedBy(10.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(48.dp).background(Marigold, CircleShape), Alignment.Center) { Icon(painterResource(Lucide.drawable.lucide_ic_plus), null, Modifier.size(26.dp), Ink) }
                Text(language.pick("Add a pose", "पोज़ जोड़ें"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
            }
        }
        items(poses, key = { it.id }) { pose ->
            Box(card.clip(CardShape).background(Color(0xFF2A2A2D)).clickable(role = Role.Button) { onPose(pose) }) {
                Photo(pose.picture, null, 4, ContentScale.Crop, Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.8f))))
                if (pose.id in done) {
                    Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(26.dp).background(Marigold, CircleShape), Alignment.Center) {
                        Icon(painterResource(Lucide.drawable.lucide_ic_check), language.pick("You have this pose", "यह पोज़ हो गया"), Modifier.size(16.dp), Ink)
                    }
                }
                Text(pose.name, Modifier.align(Alignment.BottomStart).padding(12.dp), style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Where the picture of the pose comes from. */
@Composable
fun AddPoseDialog(language: Language, onCamera: () -> Unit, onLibrary: () -> Unit, onClose: () -> Unit) = AlertDialog(
    onDismissRequest = onClose,
    title = { Text(language.pick("Add a pose you like", "पसंद का पोज़ जोड़ें"), style = MaterialTheme.typography.titleLarge) },
    text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(language.pick("Use any picture with a clear face. The app keeps the pose for next time.", "कोई भी तस्वीर जिसमें चेहरा साफ़ हो। ऐप पोज़ को अगली बार के लिए रखेगा।"), style = MaterialTheme.typography.bodyMedium)
            PrimaryButton(language.pick("From your library", "गैलरी से"), Modifier.fillMaxWidth(), Lucide.drawable.lucide_ic_images, bright = true, onClick = onLibrary)
            SecondaryButton(language.pick("With the camera", "कैमरे से"), Modifier.fillMaxWidth(), Lucide.drawable.lucide_ic_camera, onClick = onCamera)
            Text(language.pick("In other apps, share a picture to Real Photo Studio.", "दूसरे ऐप से तस्वीर Real Photo Studio पर शेयर भी कर सकते हैं।"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    },
    confirmButton = {},
    dismissButton = { TextButton(onClose) { Text(language.pick("Not now", "अभी नहीं"), style = MaterialTheme.typography.labelLarge) } },
)

/** The app reads the picture. This takes a few seconds on a slow phone. */
@Composable
fun ReadingPose(language: Language, download: Float? = null) = Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).clickable(null, null) {}, Alignment.Center) {
    Column(Modifier.clip(PanelShape).background(Ink).padding(28.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
        if (download == null) CircularProgressIndicator(color = Marigold) else CircularProgressIndicator({ download }, color = Marigold, trackColor = Color.White.copy(alpha = 0.2f))
        Text(if (download == null) language.pick("Making the 3D outline", "3D आकृति बन रही है") else language.pick("Getting the 3D tool", "3D टूल आ रहा है"), style = MaterialTheme.typography.titleMedium, color = Color.White)
        if (download != null) Text(language.pick("Only the first time", "सिर्फ़ पहली बार"), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
    }
}

/** The outline of the new pose, before the user keeps it. */
@Composable
fun NewPoseScreen(outline: Bitmap, people: Int, usualName: String, language: Language, onBack: () -> Unit, onSave: (name: String, start: Boolean) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val colors = MaterialTheme.colorScheme
    val chosen = { name.trim().ifEmpty { usualName } }
    Column(Modifier.fillMaxSize().background(colors.background).safeDrawingPadding().imePadding().padding(16.dp), Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ToolButton(Lucide.drawable.lucide_ic_x, language.pick("Close", "बंद करें"), onClick = onBack)
            Text(language.pick("We got the pose", "पोज़ मिल गया"), Modifier.padding(start = 4.dp), style = MaterialTheme.typography.headlineSmall, color = colors.onBackground)
        }
        Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            Box(Modifier.aspectRatio(0.75f).clip(PanelShape).background(Brush.verticalGradient(listOf(Color(0xFF4A4A4F), Color(0xFF242427))))) {
                Image(outline.asImageBitmap(), language.pick("The outline of the pose", "पोज़ की आकृति"), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Text(
                    peopleText(people).of(language), Modifier.padding(12.dp).background(Color.Black.copy(alpha = 0.55f), CircleShape).padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium, color = Color.White,
                )
            }
        }
        OutlinedTextField(
            name, { name = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(16.dp), textStyle = MaterialTheme.typography.bodyLarge,
            label = { Text(language.pick("Name", "नाम"), style = MaterialTheme.typography.bodySmall) }, placeholder = { Text(usualName, style = MaterialTheme.typography.bodyLarge) },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SecondaryButton(language.pick("Save", "सेव करें"), Modifier.weight(1f), Lucide.drawable.lucide_ic_bookmark_plus) { onSave(chosen(), false) }
            PrimaryButton(language.pick("Save and try", "सेव करके देखें"), Modifier.weight(1.3f), Lucide.drawable.lucide_ic_camera, bright = true) { onSave(chosen(), true) }
        }
    }
}

/** One pose of the user. */
@Composable
fun MyPoseScreen(pose: MyPose, language: Language, onBack: () -> Unit, onTry: () -> Unit, onRename: (String) -> Unit, onDelete: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var asking by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(colors.background).safeDrawingPadding().padding(16.dp), Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ToolButton(Lucide.drawable.lucide_ic_arrow_left, language.pick("Back", "वापस"), onClick = onBack)
            Text(pose.name, Modifier.weight(1f).padding(horizontal = 4.dp), style = MaterialTheme.typography.headlineSmall, color = colors.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
            ToolButton(Lucide.drawable.lucide_ic_pencil, language.pick("Change the name", "नाम बदलें")) { naming = true }
            ToolButton(Lucide.drawable.lucide_ic_trash_2, language.pick("Delete", "हटाएँ")) { asking = true }
        }
        Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            Photo(pose.picture, pose.name, 1, ContentScale.Fit, Modifier.clip(PanelShape).border(1.dp, colors.outlineVariant, PanelShape))
        }
        PrimaryButton(language.pick("Guide me", "मुझे राह दिखाइए"), Modifier.fillMaxWidth(), Lucide.drawable.lucide_ic_camera, bright = true, onClick = onTry)
    }
    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text(language.pick("Delete this pose?", "यह पोज़ हटाएँ?"), style = MaterialTheme.typography.titleLarge) },
        text = { Text(language.pick("The photos that you took with it stay.", "इससे ली गई तस्वीरें रहेंगी।"), style = MaterialTheme.typography.bodyMedium) },
        confirmButton = { TextButton({ asking = false; onDelete() }) { Text(language.pick("Delete", "हटाएँ"), style = MaterialTheme.typography.labelLarge, color = colors.error) } },
        dismissButton = { TextButton({ asking = false }) { Text(language.pick("Keep", "रखें"), style = MaterialTheme.typography.labelLarge) } },
    )
    if (naming) {
        var name by remember { mutableStateOf(pose.name) }
        AlertDialog(
            onDismissRequest = { naming = false },
            title = { Text(language.pick("Name", "नाम"), style = MaterialTheme.typography.titleLarge) },
            text = { OutlinedTextField(name, { name = it.take(40) }, singleLine = true, shape = RoundedCornerShape(16.dp)) },
            confirmButton = { TextButton({ naming = false; onRename(name.trim()) }, enabled = name.isNotBlank()) { Text(language.pick("Save", "सेव करें"), style = MaterialTheme.typography.labelLarge) } },
            dismissButton = { TextButton({ naming = false }) { Text(language.pick("Not now", "अभी नहीं"), style = MaterialTheme.typography.labelLarge) } },
        )
    }
}
