package com.aayanrehman.realphotostudio.ui

import android.widget.VideoView
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.aayanrehman.realphotostudio.R
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.shoot.COPY_SHOT_ID
import com.aayanrehman.realphotostudio.shoot.MY_POSE
import com.aayanrehman.realphotostudio.shoot.PhotoItem
import com.aayanrehman.realphotostudio.shoot.ShareTarget
import com.aayanrehman.realphotostudio.shoot.Shots
import com.aayanrehman.realphotostudio.shoot.SocialApp
import com.composables.icons.lucide.R as Lucide
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The file name part of a scanned paper. */
const val DOCUMENT_ID = "document"

fun PhotoItem.title(language: Language): String = Shots.byId(shotId)?.title?.of(language) ?: when (shotId) {
    DOCUMENT_ID -> language.pick("Paper", "कागज़")
    COPY_SHOT_ID -> language.pick("Copied pose", "फ़ोटो जैसा पोज़")
    CameraMode.MOON.photoId -> language.pick("Moon", "चाँद")
    CameraMode.VIDEO.photoId -> language.pick("Video", "वीडियो")
    else -> if (shotId.startsWith(MY_POSE)) language.pick("My pose", "मेरा पोज़") else language.pick("Photo", "फ़ोटो")
}

@Composable
fun PhotosScreen(photos: List<PhotoItem>, language: Language, onPhoto: (PhotoItem) -> Unit, onCamera: () -> Unit) {
    if (photos.isEmpty()) return NoPhotos(language, onCamera)
    LazyVerticalGrid(
        GridCells.Fixed(3),
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            ScreenTitle(
                language.pick("Photos", "फ़ोटो"),
                language.pick("Your photos and videos. They stay on this phone.", "आपकी तस्वीरें और वीडियो। ये इसी फ़ोन में रहते हैं।"),
            )
        }
        items(photos, key = { it.file.name }) { photo ->
            Box(
                Modifier.fillMaxWidth().aspectRatio(0.8f).clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant).clickable(role = Role.Button) { onPhoto(photo) },
            ) {
                Photo(photo.file, photo.title(language), 8, ContentScale.Crop, Modifier.fillMaxSize())
                if (photo.isVideo) {
                    Box(Modifier.align(Alignment.BottomStart).padding(8.dp).size(28.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape), Alignment.Center) {
                        Icon(painterResource(Lucide.drawable.lucide_ic_play), null, Modifier.size(14.dp), Color.White)
                    }
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { Box(Modifier.navigationBarsPadding().height(BarSpace)) }
    }
}

@Composable
private fun NoPhotos(language: Language, onCamera: () -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 32.dp).padding(bottom = BarSpace),
        Arrangement.Center,
        Alignment.CenterHorizontally,
    ) {
        Image(painterResource(R.drawable.s_shades), null, Modifier.size(190.dp, 240.dp).clip(CardShape), FaceCrop, ContentScale.Crop)
        Text(
            language.pick("Your first photo goes here", "आपकी पहली फ़ोटो यहाँ दिखेगी"),
            Modifier.padding(top = 24.dp),
            style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center,
        )
        Text(
            language.pick("Take one with the guide, or use the usual camera.", "गाइड के साथ लीजिए, या सामान्य कैमरे से।"),
            Modifier.padding(top = 6.dp, bottom = 20.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
        PrimaryButton(language.pick("Open the camera", "कैमरा खोलें"), icon = Lucide.drawable.lucide_ic_camera, onClick = onCamera)
    }
}

/** One photo on a dark screen. Swipe to see the next one. */
@Composable
fun ViewerScreen(
    photos: List<PhotoItem>,
    start: PhotoItem,
    canExport: Boolean,
    targets: List<ShareTarget>,
    language: Language,
    onBack: () -> Unit,
    /** Null opens the full share list of Android. */
    onShare: (PhotoItem, SocialApp?) -> Unit,
    onEdit: (PhotoItem) -> Unit,
    onSave: (PhotoItem) -> Unit,
    onDelete: (PhotoItem) -> Unit,
    /** Changes when the app signs a photo. The badge then appears. */
    signed: Int = 0,
    /** True when this app took and signed the photo. It runs off the main thread. */
    isReal: (File) -> Boolean = { false },
    onShareProof: (PhotoItem) -> Unit = {},
    onCheckProof: () -> Unit = {},
    /** Keeps the pose of this photo for the next time. */
    onPose: (PhotoItem) -> Unit = {},
    /** The photos that go to other apps have the visible seal. */
    seal: Boolean = false,
    onSeal: (Boolean) -> Unit = {},
) {
    val pager = rememberPagerState(photos.indexOf(start).coerceAtLeast(0)) { photos.size }
    var confirm by remember { mutableStateOf<PhotoItem?>(null) }
    val photo = photos.getOrNull(pager.currentPage) ?: return
    val real by produceState(false, photo, signed) { value = withContext(Dispatchers.IO) { !photo.isVideo && photo.file.exists() && isReal(photo.file) } }
    var explaining by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme

    Column(Modifier.fillMaxSize().background(colors.background).safeDrawingPadding()) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ToolButton(Lucide.drawable.lucide_ic_arrow_left, language.pick("Back", "वापस"), onClick = onBack)
            Column(Modifier.weight(1f).padding(start = 6.dp)) {
                Text(photo.title(language), style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
                val locale = if (language == Language.HINDI) Locale.forLanguageTag("hi-IN") else Locale.forLanguageTag("en-IN")
                Text(
                    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(Date(photo.takenAt)),
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                )
            }
            if (real) {
                Row(
                    Modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button) { explaining = true }.padding(horizontal = 12.dp),
                    Arrangement.spacedBy(6.dp),
                    Alignment.CenterVertically,
                ) {
                    Icon(painterResource(Lucide.drawable.lucide_ic_badge_check), null, Modifier.size(20.dp), colors.primary)
                    Text("Captured Real", style = MaterialTheme.typography.labelMedium, color = colors.onBackground)
                }
            }
        }
        HorizontalPager(pager, Modifier.weight(1f), key = { photos[it].file.name }) { page ->
            val item = photos[page]
            if (item.isVideo && page == pager.currentPage) {
                VideoPlayer(item.file, language, Modifier.fillMaxSize())
            } else {
                Photo(item.file, item.title(language), 2, ContentScale.Fit, Modifier.fillMaxSize())
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp)) {
            if (real) SealSwitch(seal, photo.takenAt, language) { onSeal(!seal) }
            targets.forEach { ShareButton(it) { onShare(photo, it.app) } }
            LabeledAction(Lucide.drawable.lucide_ic_share_2, language.pick("More", "और"), Modifier.width(76.dp)) { onShare(photo, null) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp)) {
            val item = Modifier.weight(1f)
            if (!photo.isVideo) LabeledAction(Lucide.drawable.lucide_ic_wand_sparkles, language.pick("Edit", "एडिट"), item) { onEdit(photo) }
            if (!photo.isVideo) LabeledAction(Lucide.drawable.lucide_ic_bookmark_plus, language.pick("Add pose", "पोज़ जोड़ें"), item) { onPose(photo) }
            if (canExport) LabeledAction(Lucide.drawable.lucide_ic_download, language.pick("Save", "सेव"), item) { onSave(photo) }
            LabeledAction(Lucide.drawable.lucide_ic_trash_2, language.pick("Delete", "हटाएँ"), item) { confirm = photo }
        }
    }

    if (explaining) ProofDialog(language, { explaining = false; onShareProof(photo) }, { explaining = false; onCheckProof() }) { explaining = false }

    confirm?.let { target ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(language.pick("Delete this?", "इसे हटाएँ?"), style = MaterialTheme.typography.titleLarge) },
            text = { Text(language.pick("You cannot get it back from this app.", "यह इस ऐप में वापस नहीं आएगी।"), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton({ confirm = null; onDelete(target) }) {
                    Text(language.pick("Delete", "हटाएँ"), style = MaterialTheme.typography.labelLarge, color = colors.error)
                }
            },
            dismissButton = {
                TextButton({ confirm = null }) { Text(language.pick("Keep", "रखें"), style = MaterialTheme.typography.labelLarge) }
            },
        )
    }
}

/** Turns the visible seal of the shared copy on or off. */
@Composable
private fun SealSwitch(on: Boolean, time: Long, language: Language, onClick: () -> Unit) {
    Column(
        Modifier.width(76.dp).heightIn(min = 68.dp).clip(RoundedCornerShape(16.dp)).toggleable(on, role = Role.Switch) { onClick() },
        Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        SealMark(time, Modifier.size(42.dp).pops(on).alpha(if (on) 1f else 0.35f))
        Text(if (on) language.pick("Seal on", "सील चालू") else language.pick("Seal off", "सील बंद"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onBackground, maxLines = 1)
    }
}

/** Opens the other app with the photo. The icon comes from that app. */
@Composable
private fun ShareButton(target: ShareTarget, onClick: () -> Unit) {
    Column(
        Modifier.width(76.dp).heightIn(min = 68.dp).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onClick),
        Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        if (target.icon != null) {
            Image(target.icon, null, Modifier.size(42.dp))
        } else {
            Box(Modifier.size(42.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape), Alignment.Center) {
                Text(target.app.title.take(1), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
        Text(target.app.title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onBackground, maxLines = 1)
    }
}

/** Plays the video again and again. A tap stops and starts it. */
@Composable
private fun VideoPlayer(file: File, language: Language, modifier: Modifier) {
    var playing by remember(file) { mutableStateOf(true) }
    val label = if (playing) language.pick("Pause the video", "वीडियो रोकें") else language.pick("Play the video", "वीडियो चलाएँ")
    Box(modifier.clickable(onClickLabel = label) { playing = !playing }, Alignment.Center) {
        AndroidView(
            factory = { context ->
                VideoView(context).apply {
                    setOnPreparedListener { it.isLooping = true }
                    setVideoPath(file.path)
                }
            },
            update = { if (playing) it.start() else it.pause() },
            onRelease = { it.stopPlayback() },
        )
        if (!playing) {
            Box(Modifier.size(72.dp).background(Color.Black.copy(alpha = 0.55f), CircleShape), Alignment.Center) {
                Icon(painterResource(Lucide.drawable.lucide_ic_play), null, Modifier.size(32.dp), Color.White)
            }
        }
    }
}

@Composable
fun LabeledAction(
    @DrawableRes icon: Int,
    text: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
    Column(
        modifier.heightIn(min = 56.dp).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = onClick),
        Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(icon), null, Modifier.size(23.dp), color)
        Text(text, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
    }
}
