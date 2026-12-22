package com.aayanrehman.realphotostudio.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.shoot.IDEAS
import com.aayanrehman.realphotostudio.shoot.Idea
import com.aayanrehman.realphotostudio.shoot.IdeaKind
import com.composables.icons.lucide.R as Lucide

val IdeaKind.icon: Int
    get() = when (this) {
        IdeaKind.POSE -> Lucide.drawable.lucide_ic_person_standing
        IdeaKind.OUTFIT -> Lucide.drawable.lucide_ic_shirt
        IdeaKind.LIGHT -> Lucide.drawable.lucide_ic_sun
        IdeaKind.PLACE -> Lucide.drawable.lucide_ic_map_pin
        IdeaKind.EXPRESSION -> Lucide.drawable.lucide_ic_smile
    }

@Composable
fun IdeasScreen(language: Language, onIdea: (Idea) -> Unit) {
    var kind by rememberSaveable { mutableStateOf<IdeaKind?>(null) }
    val full: androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }

    LazyVerticalGrid(
        GridCells.Fixed(2),
        Modifier.fillMaxSize().statusBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        item(span = full) {
            Column {
                ScreenTitle(
                    language.pick("Ideas", "आइडिया"),
                    language.pick("Tap one. The camera guides you to it.", "एक चुनिए। कैमरा आपको राह दिखाएगा।"),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { Chip(language.pick("All", "सभी"), kind == null) { kind = null } }
                    items(IdeaKind.entries) { item -> Chip(item.title.of(language), kind == item, icon = item.icon) { kind = item } }
                }
            }
        }
        items(IDEAS.filter { kind == null || it.kind == kind }, key = { it.id }) { idea ->
            PictureCard(
                idea.example, idea.title.of(language), Modifier.fillMaxWidth().aspectRatio(0.76f),
                topLabel = idea.kind.title.of(language), icon = idea.kind.icon,
            ) { onIdea(idea) }
        }
        item(span = full) { Box(Modifier.navigationBarsPadding().height(BarSpace)) }
    }
}

@Composable
fun IdeaScreen(idea: Idea, language: Language, onBack: () -> Unit, onTry: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(colors.background)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().aspectRatio(if (idea.example != null) 0.92f else 1.5f).background(NoPicture)) {
                Icon(painterResource(idea.kind.icon), null, Modifier.align(Alignment.Center).size(72.dp), Color.White)
                idea.example?.let { Image(painterResource(it), null, Modifier.fillMaxSize(), FaceCrop, ContentScale.Crop) }
                ToolButton(
                    Lucide.drawable.lucide_ic_arrow_left, language.pick("Back", "वापस"),
                    Modifier.statusBarsPadding().padding(12.dp), background = colors.background.copy(alpha = 0.92f), onClick = onBack,
                )
            }
            Column(Modifier.padding(horizontal = ScreenEdge, vertical = 20.dp)) {
                Text(idea.kind.title.of(language), style = MaterialTheme.typography.labelMedium, color = colors.secondary)
                Text(idea.title.of(language), Modifier.padding(bottom = 14.dp), style = MaterialTheme.typography.headlineMedium, color = colors.onBackground)
                idea.steps.forEachIndexed { index, step ->
                    Row(Modifier.padding(vertical = 8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                        Box(Modifier.size(32.dp).background(colors.surfaceVariant, CircleShape), Alignment.Center) {
                            Text("${index + 1}", style = MaterialTheme.typography.labelMedium, color = colors.onSurface)
                        }
                        Text(step.of(language), style = MaterialTheme.typography.bodyLarge, color = colors.onBackground)
                    }
                }
                if (idea.example != null) {
                    Text(
                        language.pick("Example picture made with AI. Your photo is always real.", "उदाहरण तस्वीर AI से बनी है। आपकी फ़ोटो हमेशा असली होती है।"),
                        Modifier.padding(top = 12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
        PrimaryButton(
            language.pick("Try it now", "अभी आज़माएँ"),
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            Lucide.drawable.lucide_ic_camera,
            onClick = onTry,
        )
    }
}
