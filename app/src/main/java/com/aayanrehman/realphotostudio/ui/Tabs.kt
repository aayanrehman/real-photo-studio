package com.aayanrehman.realphotostudio.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.shoot.Txt
import com.composables.icons.lucide.R as Lucide
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

enum class Tab(val title: Txt, @DrawableRes val icon: Int) {
    HOME(Txt("Home", "होम"), Lucide.drawable.lucide_ic_house),
    IDEAS(Txt("Ideas", "आइडिया"), Lucide.drawable.lucide_ic_lightbulb),
    PHOTOS(Txt("Photos", "फ़ोटो"), Lucide.drawable.lucide_ic_images),
}

/** Space at the end of each list, so that the last item can scroll above the bar. */
val BarSpace = 108.dp

/** The glass bar at the bottom of the main screens. The camera is always one tap away. */
@Composable
fun TabFrame(tab: Tab, language: Language, onTab: (Tab) -> Unit, onCamera: () -> Unit, content: @Composable () -> Unit) {
    val glass = rememberHazeState()
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(Modifier.fillMaxSize().hazeSource(glass)) { content() }
        Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            Arrangement.spacedBy(12.dp),
            Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f).background(Color.Black.copy(alpha = 0.06f), CircleShape).padding(1.dp)
                    .glass(glass, CircleShape).padding(6.dp),
            ) {
                Tab.entries.forEach { item -> TabItem(item, item == tab, language, Modifier.weight(1f)) { onTab(item) } }
            }
            Box(
                Modifier.size(66.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)
                    .clickable(role = Role.Button, onClick = onCamera),
                Alignment.Center,
            ) {
                Icon(
                    painterResource(Lucide.drawable.lucide_ic_camera),
                    language.pick("Open the camera", "कैमरा खोलें"),
                    Modifier.size(28.dp),
                    MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}

@Composable
private fun TabItem(tab: Tab, selected: Boolean, language: Language, modifier: Modifier, onClick: () -> Unit) {
    val color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier.heightIn(min = 52.dp).clip(CircleShape)
            .background(if (selected) Color.Black.copy(alpha = 0.08f) else Color.Transparent)
            .selectable(selected, role = Role.Tab, onClick = onClick),
        Arrangement.Center,
        Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(tab.icon), null, Modifier.size(22.dp), color)
        Text(tab.title.of(language), style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
    }
}

/** The large title at the top of a main screen. */
@Composable
fun ScreenTitle(text: String, detail: String? = null) {
    Column(Modifier.fillMaxWidth().padding(horizontal = ScreenEdge).padding(top = 20.dp, bottom = 8.dp)) {
        Text(text, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onBackground)
        if (detail != null) {
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
