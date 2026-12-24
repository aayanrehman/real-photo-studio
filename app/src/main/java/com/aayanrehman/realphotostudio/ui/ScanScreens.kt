package com.aayanrehman.realphotostudio.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.director.PlanItem
import com.aayanrehman.realphotostudio.director.PlanKind
import com.aayanrehman.realphotostudio.director.RoomFound
import com.aayanrehman.realphotostudio.director.RoomPlan
import com.aayanrehman.realphotostudio.director.Suggestion
import com.aayanrehman.realphotostudio.director.suggest
import com.aayanrehman.realphotostudio.shoot.Occasion
import com.aayanrehman.realphotostudio.shoot.Txt
import com.aayanrehman.realphotostudio.shoot.posesFor
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.composables.icons.lucide.R as Lucide
import dev.chrisbanes.haze.HazeState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** The three steps of a scan: look around, read the plan, turn to the best direction. */
sealed interface ScanView {
    /** [seen] has one value for each direction. [here] is the direction of the phone, or null when the phone is not upright. */
    data class Looking(val seen: List<Boolean>, val here: Int?, val sees: Txt?, val found: RoomFound = RoomFound()) : ScanView
    data class Ready(val plan: RoomPlan) : ScanView
    /** The turn that is left, in degrees. A positive value is to the right. Null when the phone is not upright. */
    data class Turning(val degrees: Int?, val there: Boolean) : ScanView
}

enum class ScanAction { START, FINISH, TURN, CLOSE }

private const val GAP = 5f

/** Draws one part of the ring. [turn] is in parts, clockwise from the top. */
private fun DrawScope.part(turn: Int, count: Int, color: Color, width: Float) {
    val each = 360f / count
    val inset = width / 2
    drawArc(
        color, -90f - each / 2 + turn * each + GAP / 2, each - GAP, false, Offset(inset, inset), Size(size.width - width, size.height - width),
        style = Stroke(width, cap = StrokeCap.Butt),
    )
}

@Composable
internal fun LookPanel(view: ScanView.Looking, language: Language, glass: HazeState, onScan: (ScanAction) -> Unit) {
    val done = view.seen.count { it }
    val accent = MaterialTheme.colorScheme.primary
    val found = view.found
    val facets = listOf(
        language.pick("Light", "रोशनी") to found.light,
        language.pick("Background", "बैकग्राउंड") to found.background,
        (if (found.things == 1) language.pick("1 thing", "1 चीज़") else if (found.things > 1) language.pick("${found.things} things", "${found.things} चीज़ें") else language.pick("Things", "चीज़ें")) to (found.things > 0),
        (if (found.poses == 1) language.pick("1 pose", "1 पोज़") else if (found.poses > 1) language.pick("${found.poses} poses", "${found.poses} पोज़") else language.pick("Poses", "पोज़")) to (found.poses > 0),
    )
    Column(Modifier.fillMaxWidth().glass(glass, dark = true).padding(16.dp), Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(76.dp), Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    view.seen.forEachIndexed { index, seen ->
                        val color = if (index == view.here) Color.White else if (seen) accent else Color.White.copy(alpha = 0.22f)
                        part(index, view.seen.size, color, 9.dp.toPx())
                    }
                }
                AgentArcs(Modifier.size(54.dp), accent = accent, showDot = false)
                Text("${done * 100 / view.seen.size}%", style = MaterialTheme.typography.labelLarge, color = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    if (view.here == null) language.pick("Hold the phone upright", "फ़ोन सीधा पकड़िए") else language.pick("Turn around slowly", "धीरे-धीरे पूरा घूमिए"),
                    style = MaterialTheme.typography.titleMedium, color = Color.White,
                )
                Text(
                    view.sees?.of(language) ?: language.pick("Looking at the light and the things here.", "रोशनी और चीज़ें देख रहे हैं।"),
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f), minLines = 2, maxLines = 2,
                )
            }
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            facets.forEach { (label, checked) ->
                Row(
                    Modifier.background(if (checked) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f), CircleShape)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painterResource(if (checked) Lucide.drawable.lucide_ic_circle_check else Lucide.drawable.lucide_ic_circle),
                        null,
                        Modifier.size(12.dp),
                        if (checked) accent else Color.White.copy(alpha = 0.45f),
                    )
                    Text(label, style = MaterialTheme.typography.labelSmall, color = if (checked) Color.White else Color.White.copy(alpha = 0.6f))
                }
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            TextButton({ onScan(ScanAction.CLOSE) }) { Text(language.pick("Skip", "छोड़ें"), style = MaterialTheme.typography.labelLarge, color = Color.White) }
            if (done >= 4) TextButton({ onScan(ScanAction.FINISH) }) { Text(language.pick("Show the plan now", "अभी प्लान दिखाएँ"), style = MaterialTheme.typography.labelLarge) }
        }
    }
}

@Composable
internal fun TurnPanel(view: ScanView.Turning, language: Language, glass: HazeState, onScan: (ScanAction) -> Unit) {
    val right = (view.degrees ?: 0) > 0
    val icon = when {
        view.there -> Lucide.drawable.lucide_ic_check
        right -> Lucide.drawable.lucide_ic_arrow_right
        else -> Lucide.drawable.lucide_ic_arrow_left
    }
    Row(
        Modifier.fillMaxWidth().glass(glass, dark = true).padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        Box(Modifier.size(56.dp).background(if (view.there) Ready else MaterialTheme.colorScheme.primary, CircleShape), Alignment.Center) {
            Icon(painterResource(icon), null, Modifier.size(28.dp), Color.Black)
        }
        Column(Modifier.weight(1f)) {
            Text(
                when {
                    view.there -> language.pick("Stop. This is the place", "रुकिए। यही जगह है")
                    view.degrees == null -> language.pick("Hold the phone upright", "फ़ोन सीधा पकड़िए")
                    right -> language.pick("Turn right", "दाईं तरफ़ घूमिए")
                    else -> language.pick("Turn left", "बाईं तरफ़ घूमिए")
                },
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleLarge, color = Color.White,
            )
            if (!view.there && view.degrees != null) {
                Text(language.pick("${abs(view.degrees)}° more", "${abs(view.degrees)}° और"), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
            }
        }
        if (!view.there) ToolButton(Lucide.drawable.lucide_ic_x, language.pick("Stop the search", "खोज बंद करें")) { onScan(ScanAction.CLOSE) }
    }
}

/** The map of the place and the things to do. It is on top of the camera. */
@Composable
internal fun PlanScreen(plan: RoomPlan, language: Language, canPose: Boolean, occasion: Occasion?, onPose: (Suggestion) -> Unit, onScan: (ScanAction) -> Unit) {
    var reason by rememberSaveable { mutableStateOf(occasion) }
    var people by rememberSaveable { mutableStateOf<Int?>(null) }
    val poses = remember(plan, reason, people) { suggest(posesFor(reason, people).ifEmpty { posesFor(people = people) }, plan, plan.late).take(8) }
    // The empty pointer input stops touches, so that they do not reach the camera below.
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).pointerInput(Unit) {}) {
        Row(Modifier.fillMaxWidth().padding(start = ScreenEdge, end = 6.dp, top = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(
                language.pick("Your plan for this place", "इस जगह का प्लान"), Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground,
            )
            ToolButton(Lucide.drawable.lucide_ic_x, language.pick("Close the plan", "प्लान बंद करें")) { onScan(ScanAction.CLOSE) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            if (canPose) {
                Label(Lucide.drawable.lucide_ic_person_standing, language.pick("Choose a pose. I show you where", "पोज़ चुनिए। जगह ऐप दिखाएगा"), Modifier.fillMaxWidth().padding(horizontal = ScreenEdge, vertical = 8.dp))
                OccasionChips(reason, language, PaddingValues(horizontal = ScreenEdge)) { reason = if (reason == it) null else it }
                PeopleChips(people, language, PaddingValues(horizontal = ScreenEdge)) { people = it }
                LazyRow(Modifier.padding(top = 8.dp, bottom = 14.dp), contentPadding = PaddingValues(horizontal = ScreenEdge), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(poses, key = { it.guide.id }) {
                        PictureCard(it.guide.example, it.guide.title.of(language), Modifier.size(172.dp, 230.dp), it.reason.of(language), it.guide.scene.title.of(language)) { onPose(it) }
                    }
                }
            }
            Label(Lucide.drawable.lucide_ic_camera, language.pick("Point the camera here", "कैमरा इधर कीजिए"), Modifier.padding(top = 8.dp, bottom = 10.dp))
            PlaceMap(plan, 172.dp, language)
            Column(Modifier.fillMaxWidth().padding(start = ScreenEdge, end = ScreenEdge, top = 16.dp, bottom = 12.dp)) {
                // The pictures above already show poses.
                plan.items.filter { !canPose || it.kind != PlanKind.POSE }.forEach { Item(it, language) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = ScreenEdge, vertical = 12.dp), Arrangement.spacedBy(12.dp)) {
            SecondaryButton(language.pick("Scan again", "फिर स्कैन करें"), Modifier.weight(1f)) { onScan(ScanAction.START) }
            PrimaryButton(language.pick("Show me", "दिखाइए"), Modifier.weight(1f), Lucide.drawable.lucide_ic_navigation) { onScan(ScanAction.TURN) }
        }
    }
}

@Composable
private fun Label(@DrawableRes icon: Int, text: String, modifier: Modifier = Modifier) {
    Row(modifier, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Icon(painterResource(icon), null, Modifier.size(18.dp), MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground)
    }
}

/** The best direction is at the top. A brighter part is a better direction. The sun shows where the light is. */
@Composable
private fun PlaceMap(plan: RoomPlan, side: Dp, language: Language) {
    val accent = MaterialTheme.colorScheme.primary
    val empty = MaterialTheme.colorScheme.surfaceVariant
    Box(Modifier.size(side + 56.dp, side + 44.dp), Alignment.Center) {
        Canvas(Modifier.size(side)) {
            plan.scores.forEachIndexed { index, score ->
                val turn = Math.floorMod(index - plan.best, plan.scores.size)
                val strength = ((score ?: 0) / 100f).let { it * it }
                part(turn, plan.scores.size, if (score == null) empty else if (turn == 0) accent else lerp(empty, accent, strength * 0.7f), (if (turn == 0) 20 else 14).dp.toPx())
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${plan.score}", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onBackground)
            Text(language.pick("of 100", "100 में से"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        plan.light?.let {
            val angle = Math.floorMod(it - plan.best, plan.scores.size) * 2 * PI / plan.scores.size
            val far = side.value / 2 + 14
            Box(
                Modifier.offset((sin(angle) * far).dp, (-cos(angle) * far).dp).size(32.dp).background(Color.White, CircleShape), Alignment.Center,
            ) { Icon(painterResource(Lucide.drawable.lucide_ic_sun), language.pick("The strongest light", "सबसे तेज़ रोशनी"), Modifier.size(20.dp), Color.Black) }
        }
    }
}

@Composable
private fun Item(item: PlanItem, language: Language) {
    val icon = when (item.kind) {
        PlanKind.LIGHT -> Lucide.drawable.lucide_ic_sun
        PlanKind.BACKGROUND -> Lucide.drawable.lucide_ic_wallpaper
        PlanKind.CLOTHES -> Lucide.drawable.lucide_ic_shirt
        PlanKind.POSE -> Lucide.drawable.lucide_ic_armchair
        PlanKind.CAMERA -> Lucide.drawable.lucide_ic_moon
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), Arrangement.spacedBy(16.dp)) {
        Icon(painterResource(icon), null, Modifier.padding(top = 2.dp).size(24.dp), MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(item.title.of(language), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            Text(item.detail.of(language), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
