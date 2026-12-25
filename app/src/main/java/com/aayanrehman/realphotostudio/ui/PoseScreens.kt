package com.aayanrehman.realphotostudio.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import com.aayanrehman.realphotostudio.director.GuideStep
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.director.isLate
import com.aayanrehman.realphotostudio.director.suggest
import com.aayanrehman.realphotostudio.shoot.MOST_PEOPLE
import com.aayanrehman.realphotostudio.shoot.MyPose
import com.aayanrehman.realphotostudio.shoot.Occasion
import com.aayanrehman.realphotostudio.shoot.PoseGuide
import com.aayanrehman.realphotostudio.shoot.PoseStyle
import com.aayanrehman.realphotostudio.shoot.peopleText
import com.aayanrehman.realphotostudio.shoot.posesFor
import com.composables.icons.lucide.R as Lucide

val GuideStep.icon: Int
    get() = when (this) {
        GuideStep.PLACE -> Lucide.drawable.lucide_ic_map_pin
        GuideStep.BODY -> Lucide.drawable.lucide_ic_person_standing
        GuideStep.HANDS -> Lucide.drawable.lucide_ic_hand
        GuideStep.FACE -> Lucide.drawable.lucide_ic_smile
    }

/** The reasons for a photo, in one row. */
@Composable
fun OccasionChips(selected: Occasion?, language: Language, edge: PaddingValues = PaddingValues(), onOccasion: (Occasion) -> Unit) {
    // The selected one is always visible at the start.
    val state = rememberLazyListState(Occasion.entries.indexOf(selected).coerceAtLeast(0))
    LazyRow(state = state, contentPadding = edge, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(Occasion.entries) { Chip(it.title.of(language), it == selected) { onOccasion(it) } }
    }
}

/** How many people there are. A second tap on the same one shows all poses again. */
@Composable
fun PeopleChips(selected: Int?, language: Language, edge: PaddingValues = PaddingValues(), onPeople: (Int?) -> Unit) = LazyRow(Modifier.fillMaxWidth(), contentPadding = edge, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    items((1..MOST_PEOPLE).toList()) { count ->
        val name = if (count == MOST_PEOPLE) language.pick("$count or more people", "$count या ज़्यादा लोग") else peopleText(count).of(language)
        Chip(if (count == MOST_PEOPLE) "$count+" else "$count", count == selected, Modifier.semantics { contentDescription = name }, if (count == 1) Lucide.drawable.lucide_ic_user else Lucide.drawable.lucide_ic_users) { onPeople(if (count == selected) null else count) }
    }
}

/** Only the styles that have a pose for this number of people. */
@Composable
private fun StyleChips(selected: PoseStyle?, people: Int?, language: Language, onStyle: (PoseStyle?) -> Unit) = LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    items(PoseStyle.entries.filter { posesFor(people = people, style = it).isNotEmpty() }) { Chip(it.title.of(language), it == selected) { onStyle(if (it == selected) null else it) } }
}

private fun PoseGuide.label(language: Language) = if (people == 1) scene.title.of(language) else "${peopleText(people).of(language)} · ${scene.title.of(language)}"

/** All poses for one occasion. The scan puts them in order for the real place. */
@Composable
fun PosesScreen(occasion: Occasion, hour: Int, language: Language, onOccasion: (Occasion) -> Unit, onGuide: (PoseGuide) -> Unit, onScan: () -> Unit, onBack: () -> Unit, done: Set<String> = emptySet(), mine: List<MyPose> = emptyList(), onAddPose: () -> Unit = {}, onMine: (MyPose) -> Unit = {}) {
    val have = language.pick("You have this pose", "यह पोज़ हो गया")
    val full: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
    var people by rememberSaveable { mutableStateOf<Int?>(null) }
    var style by rememberSaveable { mutableStateOf<PoseStyle?>(null) }
    fun sorted(poses: List<PoseGuide>) = suggest(poses, null, isLate(hour)).map { it.guide }
    val poses = remember(occasion, hour, people, style) { sorted(posesFor(occasion, people, style)) }
    // A choice must never give an empty page. Poses from the other occasions come below.
    val others = remember(occasion, hour, people, style) { if (people == null && style == null) emptyList() else sorted(posesFor(null, people, style) - poses.toSet()) }
    LazyVerticalGrid(
        GridCells.Fixed(2), Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        item(span = full) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ToolButton(Lucide.drawable.lucide_ic_arrow_left, language.pick("Back", "वापस"), Modifier.padding(top = 4.dp), onClick = onBack)
                Text(language.pick("Find your pose", "अपना पोज़ चुनिए"), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                OccasionChips(occasion, language, onOccasion = onOccasion)
                Text(language.pick("How many people?", "कितने लोग?"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                PeopleChips(people, language) {
                    people = it
                    if (style != null && posesFor(people = it, style = style).isEmpty()) style = null
                }
                StyleChips(style, people, language) { style = it }
                ScanCard(language, onScan)
                val own = mine.filter { people == null || minOf(it.people, MOST_PEOPLE) == people }
                if (own.isEmpty()) {
                    // An empty row would push the other poses off the screen.
                    SecondaryButton(language.pick("Add a pose you like", "पसंद का पोज़ जोड़ें"), Modifier.fillMaxWidth(), Lucide.drawable.lucide_ic_plus, onClick = onAddPose)
                } else {
                    Text(language.pick("Your poses", "आपके पोज़"), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                    MyPoseRow(own, done, language, PaddingValues(), onAddPose, onMine)
                    Text(language.pick("Poses to try", "ये पोज़ आज़माइए"), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                }
            }
        }
        items(poses, key = { it.id }) { guide ->
            PictureCard(guide.example, guide.title.of(language), Modifier.fillMaxWidth().aspectRatio(0.75f), topLabel = guide.label(language), done = have.takeIf { guide.id in done }) { onGuide(guide) }
        }
        if (others.isNotEmpty()) {
            item(span = full) { Text(language.pick("From other occasions", "दूसरे मौक़ों से"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground) }
            items(others, key = { it.id }) { guide ->
                PictureCard(guide.example, guide.title.of(language), Modifier.fillMaxWidth().aspectRatio(0.75f), topLabel = guide.label(language), done = have.takeIf { guide.id in done }) { onGuide(guide) }
            }
        }
        item(span = full) { Box(Modifier.navigationBarsPadding().height(16.dp)) }
    }
}

@Composable
private fun ScanCard(language: Language, onScan: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(CardShape).background(colors.primary).clickable(role = Role.Button, onClick = onScan).padding(16.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        Icon(painterResource(Lucide.drawable.lucide_ic_scan_eye), null, Modifier.size(30.dp), colors.onPrimary)
        Column(Modifier.weight(1f)) {
            Text(language.pick("Scan this place", "यह जगह स्कैन कीजिए"), style = MaterialTheme.typography.titleMedium, color = colors.onPrimary)
            Text(
                language.pick("Turn around once. Get the best spot and poses.", "एक बार घूमिए। सबसे अच्छी जगह और पोज़ पाइए।"),
                style = MaterialTheme.typography.bodyMedium, color = colors.onPrimary,
            )
        }
        Icon(painterResource(Lucide.drawable.lucide_ic_chevron_right), null, Modifier.size(22.dp), colors.onPrimary)
    }
}

/** One pose: the photo, the place for the phone, and the four steps. */
@Composable
fun PoseScreen(guide: PoseGuide, language: Language, onBack: () -> Unit, onTry: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(colors.background)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().aspectRatio(0.86f)) {
                Image(painterResource(guide.example), null, Modifier.fillMaxSize(), Alignment.TopCenter, ContentScale.Crop)
                ToolButton(
                    Lucide.drawable.lucide_ic_arrow_left, language.pick("Back", "वापस"),
                    Modifier.statusBarsPadding().padding(12.dp), background = colors.background.copy(alpha = 0.92f), onClick = onBack,
                )
            }
            Column(Modifier.padding(horizontal = ScreenEdge, vertical = 20.dp)) {
                Text(guide.title.of(language), Modifier.padding(bottom = 12.dp), style = MaterialTheme.typography.headlineMedium, color = colors.onBackground)
                Fact(Lucide.drawable.lucide_ic_smartphone, guide.framing.phone.of(language))
                guide.prop?.let { Fact(Lucide.drawable.lucide_ic_shopping_bag, it.of(language)) }
                Box(Modifier.height(12.dp))
                GuideStep.entries.forEach { step ->
                    Row(Modifier.padding(vertical = 9.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).background(colors.surfaceVariant, CircleShape), Alignment.Center) {
                            Icon(painterResource(step.icon), null, Modifier.size(20.dp), colors.onSurface)
                        }
                        Column {
                            Text(step.title.of(language), style = MaterialTheme.typography.labelMedium, color = colors.secondary)
                            Text(guide.words(step).of(language), style = MaterialTheme.typography.bodyLarge, color = colors.onBackground)
                        }
                    }
                }
                Text(
                    language.pick("Example picture made with AI. Your photo is always real.", "उदाहरण तस्वीर AI से बनी है। आपकी फ़ोटो हमेशा असली होती है।"),
                    Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                )
            }
        }
        PrimaryButton(
            language.pick("Guide me", "मुझे राह दिखाइए"), Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            Lucide.drawable.lucide_ic_camera, onClick = onTry,
        )
    }
}

@Composable
private fun Fact(@DrawableRes icon: Int, text: String) {
    Row(Modifier.padding(vertical = 4.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Icon(painterResource(icon), null, Modifier.size(18.dp), MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
