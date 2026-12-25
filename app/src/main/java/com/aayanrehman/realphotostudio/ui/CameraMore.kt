package com.aayanrehman.realphotostudio.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.camera.CameraLimits
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.director.Tilt
import com.aayanrehman.realphotostudio.shoot.AppSettings
import com.aayanrehman.realphotostudio.shoot.Look
import com.aayanrehman.realphotostudio.shoot.VideoSize
import com.composables.icons.lucide.R as Lucide
import dev.chrisbanes.haze.HazeState
import kotlin.math.abs

/** The settings that a user changes less often. They open above the controls, so the picture stays visible. */
@Composable
fun MorePanel(
    mode: CameraMode, settings: CameraSettings, limits: CameraLimits, app: AppSettings, language: Language, glass: HazeState,
    onSettings: (CameraSettings) -> Unit, onApp: (AppSettings) -> Unit, onFriend: () -> Unit, onIdea: (() -> Unit)?, onClose: () -> Unit,
) {
    val on = language.pick("On", "चालू")
    val off = language.pick("Off", "बंद")
    Column(Modifier.fillMaxWidth().glass(glass, dark = true).heightIn(max = 380.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 4.dp, end = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(language.pick("More settings", "और सेटिंग"), style = MaterialTheme.typography.titleMedium, color = Color.White)
            ToolButton(Lucide.drawable.lucide_ic_x, language.pick("Close the settings", "सेटिंग बंद करें"), onClick = onClose)
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 10.dp)) {
            if (mode == CameraMode.GUIDED) {
                Options(language.pick("Phone", "फ़ोन"), listOf(language.pick("You take it alone", "आप अकेले हैं"), language.pick("A friend holds it", "दोस्त के हाथ में")), if (app.friend) 1 else 0) {
                    if ((it == 1) != app.friend) onFriend()
                }
                val times = listOf(0, 3, 5, 10)
                Options(language.pick("Timer", "टाइमर"), times.map { if (it == 0) off else language.pick("$it s", "$it से") }, times.indexOf(settings.timer).coerceAtLeast(0)) { onSettings(settings.copy(timer = times[it])) }
            } else if (mode == CameraMode.PHOTO) {
                Options(language.pick("Filter", "फ़िल्टर"), Look.entries.map { it.title.of(language) }, settings.look.ordinal) {
                    onSettings(settings.copy(look = Look.entries[it]))
                }
                Options(language.pick("Hold button", "बटन दबाए रखें"), listOf(language.pick("Video", "वीडियो"), language.pick("Many photos", "कई फ़ोटो")), if (app.holdBurst) 1 else 0) {
                    onApp(app.copy(holdBurst = it == 1))
                }
            } else {
                // Show only what this phone can do.
                val sizes = VideoSize.entries.filter { it in limits.videoSizes }
                if (sizes.size > 1) Options(language.pick("Quality", "क्वालिटी"), sizes.map { it.title }, sizes.indexOf(app.videoSize).coerceAtLeast(0)) { onApp(app.copy(videoSize = sizes[it])) }
                if (limits.smooth60) Options(language.pick("Movement", "गति"), listOf(language.pick("Usual", "सामान्य"), "60 fps"), if (app.smooth60) 1 else 0) { onApp(app.copy(smooth60 = it == 1)) }
                if (limits.steadyVideo) Options(language.pick("Steady", "स्थिर"), listOf(off, on), if (app.steadyVideo) 1 else 0) { onApp(app.copy(steadyVideo = it == 1)) }
            }
            // Guided mode has an outline for the person in place of these lines.
            if (mode != CameraMode.GUIDED) {
                Options(language.pick("Grid", "ग्रिड"), listOf(off, on), if (settings.grid) 1 else 0) { onSettings(settings.copy(grid = it == 1)) }
                Options(language.pick("Level line", "सीधी रेखा"), listOf(off, on), if (app.level) 1 else 0) { onApp(app.copy(level = it == 1)) }
            }
            if (onIdea != null && mode != CameraMode.VIDEO) {
                TextButton({ onClose(); onIdea() }, Modifier.padding(horizontal = 4.dp)) { Text(language.pick("Give me an idea", "एक आइडिया दीजिए"), style = MaterialTheme.typography.labelLarge) }
            }
        }
    }
}

@Composable
private fun Options(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.width(92.dp), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(end = 12.dp), Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { index, option -> Chip(option, index == selected) { onSelect(index) } }
        }
    }
}

@Composable
fun LockChip(language: Language, glass: HazeState, modifier: Modifier) {
    Row(modifier.height(40.dp).glass(glass, CircleShape, dark = true).padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Icon(painterResource(Lucide.drawable.lucide_ic_lock), null, Modifier.size(16.dp), MaterialTheme.colorScheme.primary)
        Text(language.pick("Focus and light locked", "फ़ोकस और रोशनी लॉक"), style = MaterialTheme.typography.labelMedium, color = Color.White)
    }
}

/** The long line follows the horizon. It becomes green when the phone is level. */
@Composable
fun LevelLine(tilt: Tilt) {
    if (abs(tilt.down) > 60f) return
    val level = abs(tilt.roll) < 1f
    Canvas(Modifier.fillMaxSize()) {
        val color = if (level) Ready else Color.White
        val half = size.width * 0.17f
        val stroke = 2.dp.toPx()
        drawLine(Color.White.copy(alpha = 0.6f), Offset(center.x - half * 1.5f, center.y), Offset(center.x - half * 1.15f, center.y), stroke)
        drawLine(Color.White.copy(alpha = 0.6f), Offset(center.x + half * 1.15f, center.y), Offset(center.x + half * 1.5f, center.y), stroke)
        rotate(if (level) 0f else tilt.roll) { drawLine(color, Offset(center.x - half, center.y), Offset(center.x + half, center.y), stroke, StrokeCap.Round) }
    }
}
