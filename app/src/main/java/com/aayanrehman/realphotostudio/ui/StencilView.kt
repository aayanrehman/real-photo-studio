package com.aayanrehman.realphotostudio.ui

import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.aayanrehman.realphotostudio.director.Mark
import com.aayanrehman.realphotostudio.director.Spot
import com.aayanrehman.realphotostudio.director.Stencil
import com.aayanrehman.realphotostudio.director.Tone
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private val Fix = Color(0xFFFFB938)
private val Shade = Color.Black.copy(alpha = 0.4f)

/** Draws the frame and the mark on the live picture. The rules are in director/Stencil.kt. */
@Composable
fun StencilView(stencil: Stencil, modifier: Modifier) {
    val color by animateColorAsState(if (stencil.ready) Ready else Color.White, tween(220), label = "guide")
    Canvas(modifier) { stencil.marks.forEach { draw(it, color) } }
}

/** The 3D shape of the example, at the same place as in the photo. The user moves into it. */
@Composable
fun PoseOutline(@DrawableRes outline: Int, mirror: Boolean, quiet: Boolean, ready: Boolean, modifier: Modifier) {
    val color by animateColorAsState(if (ready) Ready else Color.White, tween(220), label = "outline")
    // During a correction, the mark is more important than the outline.
    val strength by animateFloatAsState(if (quiet) 0.55f else 0.95f, tween(220), label = "strength")
    Image(
        painterResource(outline), null, modifier.graphicsLayer { scaleX = if (mirror) -1f else 1f; alpha = strength },
        contentScale = ContentScale.Crop, colorFilter = ColorFilter.tint(color, BlendMode.Modulate),
    )
}

/** The same for a pose that the user added. Its shape is a file. */
@Composable
fun PoseOutline(outline: File, mirror: Boolean, ready: Boolean, modifier: Modifier) {
    val color by animateColorAsState(if (ready) Ready else Color.White, tween(220), label = "outline")
    val shape by produceState<ImageBitmap?>(null, outline) { value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(outline.path)?.asImageBitmap() } }
    shape?.let {
        Image(it, null, modifier.graphicsLayer { scaleX = if (mirror) -1f else 1f; alpha = 0.95f }, contentScale = ContentScale.Crop, colorFilter = ColorFilter.tint(color, BlendMode.Modulate))
    }
}

/** A dark edge keeps each line visible on a white wall and on white clothes. */
private fun DrawScope.line(path: Path, color: Color, width: Float) {
    drawPath(path, Shade.copy(alpha = Shade.alpha * color.alpha), style = Stroke((width + 2.5f).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, color, style = Stroke(width.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.line(color: Color, width: Float, points: List<Offset>) = line(
    Path().apply { points.forEachIndexed { index, it -> if (index == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }, color, width,
)

private fun DrawScope.at(x: Float, y: Float) = Offset(x * size.height, y * size.height)
private fun DrawScope.at(spot: Spot) = at(spot.x, spot.y)

private fun DrawScope.draw(mark: Mark, guide: Color) {
    fun Tone.color() = when (this) {
        Tone.GUIDE -> guide.copy(alpha = 0.8f)
        Tone.GOOD -> Ready
        Tone.FIX -> Fix
    }
    val unit = size.height
    when (mark) {
        is Mark.Ring -> line(
            Path().apply { addOval(Rect(at(mark.x - mark.width / 2, mark.y - mark.height / 2), Size(mark.width * unit, mark.height * unit))) }, mark.tone.color(), 2.5f,
        )
        is Mark.Line -> {
            line(mark.tone.color(), if (mark.tone == Tone.FIX) 4f else 2f, mark.points.map { at(it) })
            if (mark.tone == Tone.FIX) mark.points.forEach { drawCircle(Fix, 5.dp.toPx(), at(it)) }
        }
        is Mark.Arrow -> arrow(at(mark.from), at(mark.to))
        is Mark.Resize -> {
            val long = 26.dp.toPx()
            for (sx in listOf(-1, 1)) for (sy in listOf(-1, 1)) {
                val near = Offset((mark.x + sx * mark.width / 2) * unit, (mark.y + sy * mark.height / 2) * unit)
                    .let { Offset(it.x.coerceIn(long, size.width - long), it.y.coerceIn(long, size.height * 0.76f)) }
                val far = Offset(near.x + sx * long * 0.75f, near.y + sy * long * 0.75f)
                if (mark.larger) arrow(near, far) else arrow(far, near)
            }
        }
        is Mark.Corners -> {
            val arm = minOf(30.dp.toPx(), mark.width * unit / 3, mark.height * unit / 3)
            for (sx in listOf(-1, 1)) for (sy in listOf(-1, 1)) {
                val corner = at(mark.x + sx * mark.width / 2, mark.y + sy * mark.height / 2)
                line(mark.tone.color(), 3f, listOf(Offset(corner.x - sx * arm, corner.y), corner, Offset(corner.x, corner.y - sy * arm)))
            }
        }
        is Mark.MovePhone -> {
            // A small phone with an arrow. It is at the side, away from the face.
            val center = Offset(size.width - 34.dp.toPx(), unit * 0.42f)
            val half = Size(11.dp.toPx(), 20.dp.toPx())
            line(Path().apply { addRect(Rect(center.x - half.width, center.y - half.height, center.x + half.width, center.y + half.height)) }, Color.White, 2.5f)
            val side = if (mark.up) -1 else 1
            arrow(Offset(center.x, center.y + side * (half.height + 8.dp.toPx())), Offset(center.x, center.y + side * (half.height + 40.dp.toPx())))
        }
        is Mark.Turn -> {
            val radius = mark.radius * unit
            for (side in if (mark.right == null) listOf(-1, 1) else listOf(if (mark.right) 1 else -1)) {
                // A flat curve above the head, from the front to the side, as a ring that turns.
                val top = (mark.y * unit - radius * 1.12f).coerceAtLeast(26.dp.toPx())
                val points = (0..8).map { step ->
                    val angle = (76f - step * 11f) * PI.toFloat() / 180f
                    Offset(mark.x * unit + side * radius * 0.95f * cos(angle), top + radius * 0.24f * sin(angle))
                }
                line(Fix, 3.5f, points)
                tip(points[points.size - 3], points.last())
            }
        }
        is Mark.Sun -> {
            val center = at(mark.x, mark.y)
            val radius = 8.dp.toPx()
            drawCircle(Shade, radius * 2.6f, center)
            drawCircle(Fix, radius, center)
            for (ray in 0 until 8) {
                val way = Offset(cos(ray * PI / 4).toFloat(), sin(ray * PI / 4).toFloat())
                drawLine(Fix, center + way * (radius * 1.5f), center + way * (radius * 2.1f), 2.5.dp.toPx(), StrokeCap.Round)
            }
        }
        is Mark.Smile -> {
            val a = at(mark.x - mark.width / 2, mark.y)
            val b = at(mark.x + mark.width / 2, mark.y)
            line(Path().apply { moveTo(a.x, a.y); quadraticTo((a.x + b.x) / 2, a.y + mark.width * unit * 0.55f, b.x, b.y) }, Fix, 3.5f)
        }
        is Mark.Angle -> angle(mark)
        is Mark.Horizon -> {
            val center = Offset(size.width / 2, unit * 0.42f)
            val turn = if (mark.tone == Tone.GOOD) 0f else mark.roll * PI.toFloat() / 180f
            val way = Offset(cos(turn), sin(turn)) * (size.width * 0.32f)
            if (mark.tone == Tone.FIX) line(Color.White.copy(alpha = 0.7f), 1.5f, listOf(Offset(size.width * 0.12f, center.y), Offset(size.width * 0.88f, center.y)))
            line(mark.tone.color(), 3f, listOf(center - way, center + way))
        }
        Mark.Thirds -> for (part in 1..2) {
            line(guide.copy(alpha = 0.45f), 1f, listOf(Offset(0f, unit * part / 3), Offset(size.width, unit * part / 3)))
            line(guide.copy(alpha = 0.45f), 1f, listOf(Offset(size.width * part / 3, 0f), Offset(size.width * part / 3, unit)))
        }
    }
}

/** A quarter circle: the top is a level phone, and the bottom is a phone that looks straight down. */
private fun DrawScope.angle(mark: Mark.Angle) {
    val radius = 58.dp.toPx()
    // The label of the focus lock is above it.
    val center = Offset(size.width - radius - 16.dp.toPx(), 60.dp.toPx())
    fun arc(from: Float, to: Float, color: Color, width: Float) = drawArc(
        color, from, to - from, false, Offset(center.x - radius, center.y - radius), Size(radius * 2, radius * 2), style = Stroke(width.dp.toPx(), cap = StrokeCap.Round),
    )
    arc(0f, 90f, Shade, 11f)
    arc(0f, 90f, Color.White.copy(alpha = 0.5f), 5f)
    mark.good.forEach { arc(it.start, it.endInclusive, Ready, 5f) }
    val turn = mark.down.coerceIn(0f, 90f) * PI.toFloat() / 180f
    val way = Offset(cos(turn), sin(turn))
    line(if (mark.good.any { mark.down in it }) Ready else Fix, 3f, listOf(center + way * (radius * 0.25f), center + way * (radius * 0.84f)))
    drawCircle(Color.White, 5.dp.toPx(), center + way * radius)
}

private fun DrawScope.arrow(from: Offset, to: Offset) {
    line(Fix, 3.5f, listOf(from, to))
    tip(from, to)
}

private fun DrawScope.tip(from: Offset, to: Offset) {
    val way = atan2(to.y - from.y, to.x - from.x)
    val long = 10.dp.toPx()
    fun side(turn: Float) = Offset(to.x - long * cos(way + turn), to.y - long * sin(way + turn))
    line(Fix, 3.5f, listOf(side(0.65f), to, side(-0.65f)))
}
