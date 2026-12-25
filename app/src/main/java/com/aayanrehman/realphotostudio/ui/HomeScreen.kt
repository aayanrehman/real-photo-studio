package com.aayanrehman.realphotostudio.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.R
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.director.Subject
import com.aayanrehman.realphotostudio.shoot.GUIDES
import com.aayanrehman.realphotostudio.shoot.Idea
import com.aayanrehman.realphotostudio.shoot.MyPose
import com.aayanrehman.realphotostudio.shoot.Occasion
import com.aayanrehman.realphotostudio.shoot.Pack
import com.aayanrehman.realphotostudio.shoot.PhotoItem
import com.aayanrehman.realphotostudio.shoot.PoseGuide
import com.aayanrehman.realphotostudio.shoot.quickIdeas
import com.composables.icons.lucide.R as Lucide
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    photos: List<PhotoItem>,
    hour: Int,
    language: Language,
    suggestions: Boolean,
    onLanguage: (Language) -> Unit,
    onSettings: () -> Unit,
    onCamera: () -> Unit,
    onVideo: () -> Unit,
    onPack: (Pack) -> Unit,
    onIdea: (Idea) -> Unit,
    onAllIdeas: () -> Unit,
    onAddPose: () -> Unit,
    onMoon: () -> Unit,
    onPro: () -> Unit,
    onPhoto: (PhotoItem) -> Unit,
    onAllPhotos: () -> Unit,
    onSubject: (Subject) -> Unit = {},
    onEditAny: () -> Unit = {},
    onScan: () -> Unit = {},
    onOccasion: (Occasion) -> Unit = {},
    onPose: (PoseGuide) -> Unit = {},
    /** The poses that the user added. */
    poses: List<MyPose> = emptyList(),
    onMyPose: (MyPose) -> Unit = {},
) {
    val done = remember(photos) { photos.mapTo(HashSet()) { it.shotId } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = ScreenEdge, end = 8.dp, top = 10.dp, bottom = 12.dp),
            Arrangement.SpaceBetween,
            Alignment.CenterVertically,
        ) {
            Text("Real Photo Studio", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onBackground)
            Row {
                val other = if (language == Language.HINDI) Language.ENGLISH else Language.HINDI
                ToolButton(Lucide.drawable.lucide_ic_languages, language.pick("हिन्दी में बदलें", "Change to English")) { onLanguage(other) }
                ToolButton(Lucide.drawable.lucide_ic_settings, language.pick("Settings", "सेटिंग्स"), onClick = onSettings)
            }
        }
        Hero(language, suggestions) { if (suggestions) onOccasion(Occasion.entries.first()) else onCamera() }

        if (suggestions) {
            PoseProgress(done, language, onPose)
            SectionTitle(language.pick("Your poses", "आपके पोज़"), Modifier.padding(top = 14.dp))
            MyPoseRow(poses, done, language, PaddingValues(horizontal = ScreenEdge), onAddPose, onMyPose)
            SectionTitle(language.pick("What is the occasion?", "क्या मौक़ा है?"), Modifier.padding(top = 14.dp))
            CardRow(Occasion.entries) { occasion ->
                val poses = GUIDES.filter { occasion in it.occasions }
                val count = poses.size
                val have = poses.count { it.id in done }
                PictureCard(occasion.cover, occasion.title.of(language), Modifier.size(140.dp, 186.dp), if (have > 0) language.pick("$have of $count done", "$count में से $have पूरे") else language.pick(if (count == 1) "1 pose" else "$count poses", "$count पोज़"), progress = have / count.toFloat()) { onOccasion(occasion) }
            }
            SectionTitle(language.pick("What is in the photo?", "फ़ोटो में क्या है?"), Modifier.padding(top = 14.dp))
            CardRow(Subject.entries) { SubjectButton(it, language) { onSubject(it) } }
            SectionTitle(language.pick("Good for right now", "अभी के लिए सही"), Modifier.padding(top = 14.dp), language.pick("All ideas", "सभी आइडिया"), onAllIdeas)
            CardRow(quickIdeas(hour, count = 6)) { idea ->
                PictureCard(idea.example, idea.title.of(language), Modifier.size(156.dp, 204.dp), topLabel = idea.kind.title.of(language), icon = idea.kind.icon) { onIdea(idea) }
            }
        }

        SectionTitle(language.pick("Guided shoots", "निर्देशित शूट"), Modifier.padding(top = 14.dp))
        CardRow(Pack.entries) { pack ->
            val done = pack.shots.count { shot -> photos.any { it.shotId == shot.id } }
            val count = when {
                done > 0 -> language.pick("$done of ${pack.shots.size} done", "${pack.shots.size} में से $done पूरी")
                pack.shots.size == 1 -> language.pick("1 photo", "1 फ़ोटो")
                else -> language.pick("${pack.shots.size} photos", "${pack.shots.size} फ़ोटो")
            }
            PictureCard(pack.cover, pack.title.of(language), Modifier.size(248.dp, 190.dp), pack.detail.of(language), count, progress = done / pack.shots.size.toFloat()) { onPack(pack) }
        }

        SectionTitle(language.pick("Tools", "टूल"), Modifier.padding(top = 14.dp))
        Row(Modifier.padding(horizontal = ScreenEdge).height(IntrinsicSize.Max), Arrangement.spacedBy(10.dp)) {
            val tile = Modifier.weight(1f).fillMaxHeight()
            Tool(Lucide.drawable.lucide_ic_image_plus, language.pick("Add a pose", "पोज़ जोड़ें"), language.pick("From any picture", "किसी भी तस्वीर से"), tile, onAddPose)
            Tool(Lucide.drawable.lucide_ic_video, language.pick("Video", "वीडियो"), language.pick("Flip while you record", "रिकॉर्डिंग में कैमरा बदलें"), tile, onVideo)
        }
        Row(Modifier.padding(horizontal = ScreenEdge).padding(top = 10.dp).height(IntrinsicSize.Max), Arrangement.spacedBy(10.dp)) {
            val tile = Modifier.weight(1f).fillMaxHeight()
            Tool(Lucide.drawable.lucide_ic_moon, language.pick("Moon", "चाँद"), language.pick("Clear, not a white dot", "साफ़ चाँद"), tile, onMoon)
            Tool(Lucide.drawable.lucide_ic_aperture, language.pick("Pro camera", "प्रो कैमरा"), language.pick("ISO, shutter, focus", "ISO, शटर, फ़ोकस"), tile, onPro)
        }

        Row(Modifier.padding(horizontal = ScreenEdge).padding(top = 10.dp).height(IntrinsicSize.Max), Arrangement.spacedBy(10.dp)) {
            val tile = Modifier.weight(1f).fillMaxHeight()
            Tool(Lucide.drawable.lucide_ic_image_up, language.pick("New background", "नया बैकग्राउंड"), language.pick("For any photo", "किसी भी फ़ोटो का"), tile, onEditAny)
            Tool(Lucide.drawable.lucide_ic_scan_text, language.pick("Scan a paper", "कागज़ स्कैन करें"), language.pick("Photo or PDF", "फ़ोटो या PDF"), tile, onScan)
        }

        if (photos.isNotEmpty()) {
            SectionTitle(language.pick("Your photos", "आपकी तस्वीरें"), Modifier.padding(top = 14.dp), language.pick("See all", "सभी देखें"), onAllPhotos)
            CardRow(photos.take(10)) { photo ->
                Photo(
                    photo.file, photo.title(language), 8, ContentScale.Crop,
                    Modifier.size(104.dp, 138.dp).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button) { onPhoto(photo) },
                )
            }
        }
        Box(Modifier.navigationBarsPadding().height(BarSpace))
    }
}

private val Subject.icon: Int
    get() = when (this) {
        Subject.PERSON -> Lucide.drawable.lucide_ic_user
        Subject.COUPLE -> Lucide.drawable.lucide_ic_heart
        Subject.GROUP -> Lucide.drawable.lucide_ic_users
        Subject.CHILD -> Lucide.drawable.lucide_ic_baby
        Subject.PET -> Lucide.drawable.lucide_ic_paw_print
        Subject.FOOD -> Lucide.drawable.lucide_ic_utensils
        Subject.THING -> Lucide.drawable.lucide_ic_shopping_bag
        Subject.PLACE -> Lucide.drawable.lucide_ic_mountain
    }

@Composable
private fun SubjectButton(subject: Subject, language: Language, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.width(76.dp).clip(CardShape).clickable(role = Role.Button, onClick = onClick).padding(vertical = 4.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(64.dp).background(colors.surfaceVariant, CircleShape), Alignment.Center) {
            Icon(painterResource(subject.icon), null, Modifier.size(26.dp), colors.onSurface)
        }
        Text(subject.title.of(language), style = MaterialTheme.typography.labelMedium, color = colors.onBackground, maxLines = 1)
    }
}

private val HeroArt = listOf(R.drawable.s_hero, R.drawable.s_shades, R.drawable.s_lapels, R.drawable.s_friends)

/** The pictures change slowly, to show how different the photos can be. */
@Composable
private fun HeroPictures(modifier: Modifier) {
    var index by remember { mutableIntStateOf(0) }
    if (motionOn()) LaunchedEffect(Unit) {
        while (true) {
            delay(4_500)
            index = (index + 1) % HeroArt.size
        }
    }
    Crossfade(index, modifier, tween(900), label = "hero") { Image(painterResource(HeroArt[it]), null, Modifier.fillMaxSize(), Alignment.TopCenter, ContentScale.Crop) }
}

/** How many poses the user has, and the next one to try. */
@Composable
private fun PoseProgress(done: Set<String>, language: Language, onPose: (PoseGuide) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val have = GUIDES.count { it.id in done }
    val next = GUIDES.firstOrNull { it.id !in done } ?: return
    val part = remember { Animatable(if (motionOn()) 0f else have / GUIDES.size.toFloat()) }
    LaunchedEffect(have) { part.animateTo(have / GUIDES.size.toFloat(), tween(900)) }
    val touch = remember { MutableInteractionSource() }
    Row(
        Modifier.padding(horizontal = 16.dp).padding(top = 12.dp).fillMaxWidth().gives(touch, 0.98f).clip(PanelShape).background(Ink)
            .clickable(touch, LocalIndication.current, role = Role.Button) { onPose(next) }.padding(14.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        Box(Modifier.size(58.dp), Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val line = Stroke(6.dp.toPx(), cap = StrokeCap.Round)
                val edge = 3.dp.toPx()
                val area = Size(size.width - edge * 2, size.height - edge * 2)
                drawArc(Color.White.copy(alpha = 0.18f), 0f, 360f, false, Offset(edge, edge), area, style = line)
                if (part.value > 0f) drawArc(Marigold, -90f, 360f * part.value, false, Offset(edge, edge), area, style = line)
            }
            Text("$have", style = MaterialTheme.typography.titleLarge, color = Color.White)
        }
        Column(Modifier.weight(1f)) {
            Text(
                if (have == 0) language.pick("Get your first pose", "पहला पोज़ लीजिए") else language.pick("$have of ${GUIDES.size} poses", "${GUIDES.size} में से $have पोज़"),
                style = MaterialTheme.typography.titleMedium, color = Color.White,
            )
            Text(language.pick("Next: ", "अगला: ") + next.title.of(language), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Image(painterResource(next.example), null, Modifier.size(52.dp, 66.dp).clip(RoundedCornerShape(12.dp)), FaceCrop, ContentScale.Crop)
    }
}

@Composable
private fun Hero(language: Language, suggestions: Boolean, onStart: () -> Unit) {
    val glass = rememberHazeState()
    Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(0.86f).clip(RoundedCornerShape(28.dp))) {
        HeroPictures(Modifier.fillMaxSize().hazeSource(glass))
        Column(Modifier.align(Alignment.BottomCenter).padding(12.dp).fillMaxWidth().glass(glass).padding(16.dp)) {
            Text(
                language.pick("You, on your best day.", "आप, अपने सबसे अच्छे दिन पर।"),
                Modifier.padding(bottom = 12.dp),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )

            PrimaryButton(
                if (suggestions) language.pick("Find my pose", "मेरा पोज़ ढूँढिए") else language.pick("Open the camera", "कैमरा खोलें"),
                Modifier.fillMaxWidth(),
                if (suggestions) Lucide.drawable.lucide_ic_scan_face else Lucide.drawable.lucide_ic_camera,
                bright = true,
                onClick = onStart,
            )
        }
    }
}

@Composable
private fun <T> CardRow(list: List<T>, card: @Composable (T) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = ScreenEdge), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(list) { card(it) }
    }
}

@Composable
private fun Tool(@DrawableRes icon: Int, title: String, detail: String, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.clip(CardShape).background(colors.surfaceVariant).clickable(role = Role.Button, onClick = onClick).padding(14.dp)) {
        Icon(painterResource(icon), null, Modifier.size(24.dp), colors.onSurface)
        Text(title, Modifier.padding(top = 16.dp), style = MaterialTheme.typography.labelLarge, color = colors.onSurface)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}
