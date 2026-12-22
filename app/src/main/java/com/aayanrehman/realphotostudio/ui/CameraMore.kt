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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.camera.CameraLimits
import com.aayanrehman.realphotostudio.director.Language
import com.aayanrehman.realphotostudio.director.ShotSpec
import com.aayanrehman.realphotostudio.director.Subject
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
    onSettings: (CameraSettings) -> Unit, onApp: (AppSettings) -> Unit, onClose: () -> Unit,
) {
    val on = language.pick("On", "चालू")
    val off = language.pick("Off", "बंद")
    Column(Modifier.fillMaxWidth().glass(glass, dark = true).heightIn(max = 380.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 4.dp, end = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(language.pick("More settings", "और सेटिंग"), style = MaterialTheme.typography.titleMedium, color = Color.White)
            ToolButton(Lucide.drawable.lucide_ic_x, language.pick("Close the settings", "सेटिंग बंद करें"), onClick = onClose)
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 10.dp)) {
            if (mode == CameraMode.PHOTO) {
                Options(language.pick("Shape", "आकार"), listOf("4:3", "9:16", "1:1"), if (settings.square) 2 else if (settings.tall) 1 else 0) {
                    onSettings(settings.copy(tall = it == 1, square = it == 2))
                }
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
            Options(language.pick("Grid", "ग्रिड"), listOf(off, on), if (settings.grid) 1 else 0) { onSettings(settings.copy(grid = it == 1)) }
            Options(language.pick("Level line", "सीधी रेखा"), listOf(off, on), if (app.level) 1 else 0) { onApp(app.copy(level = it == 1)) }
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

/** Covers the parts that a square photo does not keep. */
@Composable
fun SquareMask() = Canvas(Modifier.fillMaxSize()) {
    val bar = (size.height - size.width) / 2
    if (bar > 0) {
        drawRect(Color.Black.copy(alpha = 0.88f), Offset.Zero, Size(size.width, bar))
        drawRect(Color.Black.copy(alpha = 0.88f), Offset(0f, size.height - bar), Size(size.width, bar))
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

/** Shows where the subject must be. */
@Composable
fun SubjectGuide(spec: ShotSpec, color: Color, modifier: Modifier, dashed: Boolean) {
    if (spec.subject == Subject.PERSON) return Silhouette(spec, color, modifier, dashed)
    Canvas(modifier) {
        val dash = if (dashed) PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 7.dp.toPx())) else null
        val stroke = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, pathEffect = dash)
        fun head(x: Float, y: Float, height: Float) {
            val h = height * size.height
            drawOval(color, Offset(x * size.width - h * 0.38f, y * size.height - h / 2), Size(h * 0.76f, h), style = stroke)
        }
        when (spec.subject) {
            Subject.COUPLE -> { head(0.36f, 0.35f, 0.22f); head(0.64f, 0.33f, 0.22f) }
            Subject.CHILD -> head(0.5f, 0.4f, 0.28f)
            Subject.PLACE -> for (part in 1..2) {
                val y = size.height * part / 3
                drawLine(color, Offset(size.width * 0.06f, y), Offset(size.width * 0.94f, y), stroke.width, pathEffect = dash)
            }
            // Four corners, as on a usual camera. A group stands in many ways, so it has no ovals.
            else -> {
                val left = size.width * 0.12f
                val top = size.height * 0.16f
                val right = size.width - left
                val bottom = size.height * 0.72f
                val arm = 34.dp.toPx()
                val line = 2.5.dp.toPx()
                for ((x, dx) in listOf(left to arm, right to -arm)) for ((y, dy) in listOf(top to arm, bottom to -arm)) {
                    drawLine(color, Offset(x, y), Offset(x + dx, y), line, StrokeCap.Round)
                    drawLine(color, Offset(x, y), Offset(x, y + dy), line, StrokeCap.Round)
                }
            }
        }
    }
}
