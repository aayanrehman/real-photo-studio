package com.aayanrehman.realphotostudio.camera

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.aayanrehman.realphotostudio.director.FaceReading
import com.aayanrehman.realphotostudio.shoot.Mask
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/*
 * Makes the 3D shape of a pose from any picture: a white edge, and soft light and shade inside.
 * The shapes of the built-in poses come from a depth model on a computer. This one needs no new model on the phone.
 */

const val OUTLINE_WIDTH = 540
const val OUTLINE_HEIGHT = 720

/** The part of a picture that has the shape of the camera picture, in pixels. It can be larger than the picture. */
data class PoseFrame(val left: Float, val top: Float, val width: Float, val height: Float)

/**
 * The guide expects the person in the middle of a 3:4 picture. A screenshot is taller, and a film picture is wider.
 * [top] and [bottom] are the limits of the people. The frame never cuts them when the picture has them.
 */
fun poseFrame(width: Int, height: Int, middle: Float, top: Float, bottom: Float): PoseFrame {
    val cut = width / 0.75f
    if (cut < height && bottom - top <= cut * 0.94f) {
        return PoseFrame(middle - width / 2f, ((top + bottom - cut) / 2).coerceIn(0f, height - cut), width.toFloat(), cut)
    }
    return PoseFrame(middle - height * 0.375f, 0f, height * 0.75f, height.toFloat())
}

/** The first and the last row with a person, as fractions. */
internal fun Mask.rows(): ClosedFloatingPointRange<Float>? {
    val full = (0 until height).filter { y -> (0 until width).count { values[y * width + it] > 0.5f } > width / 100 }
    return if (full.isEmpty()) null else full.first() / height.toFloat()..(full.last() + 1) / height.toFloat()
}

internal fun Bitmap.inside(frame: PoseFrame): Bitmap {
    val high = min(frame.height.toInt(), 1_280)
    val scale = high / frame.height
    return Bitmap.createBitmap((high * 0.75f).toInt(), high, Bitmap.Config.ARGB_8888).also {
        Canvas(it).apply {
            drawColor(Color.GRAY)
            scale(scale, scale)
            drawBitmap(this@inside, -frame.left, -frame.top, Paint(Paint.FILTER_BITMAP_FLAG))
        }
    }
}

/** The same part, without the empty space outside the picture. */
internal fun Bitmap.shown(frame: PoseFrame): Bitmap {
    val left = frame.left.toInt().coerceIn(0, width - 1)
    val top = frame.top.toInt().coerceIn(0, height - 1)
    val right = (frame.left + frame.width).toInt().coerceIn(left + 1, width)
    val bottom = (frame.top + frame.height).toInt().coerceIn(top + 1, height)
    return Bitmap.createBitmap(this, left, top, right - left, bottom - top)
}

internal fun Bitmap.brightness(wide: Int, high: Int): FloatArray {
    val small = Bitmap.createScaledBitmap(this, wide, high, true)
    val pixels = IntArray(wide * high).also { small.getPixels(it, 0, wide, 0, 0, wide, high) }
    return FloatArray(pixels.size) { (Color.red(pixels[it]) * 0.3f + Color.green(pixels[it]) * 0.59f + Color.blue(pixels[it]) * 0.11f) / 255f }
}

/** The mask of a picture of [photoWidth] by [photoHeight], in the frame, at a new size. Outside the picture there is nobody. */
internal fun Mask.inside(frame: PoseFrame, photoWidth: Int, photoHeight: Int, wide: Int, high: Int): FloatArray {
    fun value(x: Int, y: Int) = if (x < 0 || y < 0 || x >= width || y >= height) 0f else values[y * width + x]
    return FloatArray(wide * high) { index ->
        val x = (frame.left + (index % wide + 0.5f) / wide * frame.width) / photoWidth * width - 0.5f
        val y = (frame.top + (index / wide + 0.5f) / high * frame.height) / photoHeight * height - 0.5f
        val left = kotlin.math.floor(x).toInt()
        val top = kotlin.math.floor(y).toInt()
        val a = x - left
        val b = y - top
        (value(left, top) * (1 - a) + value(left + 1, top) * a) * (1 - b) + (value(left, top + 1) * (1 - a) + value(left + 1, top + 1) * a) * b
    }
}

/** ARGB pixels: a white edge with a dark line around it, and the light and the folds of the body inside. */
fun drawOutline(mask: FloatArray, light: FloatArray, wide: Int, high: Int, faces: List<FaceReading> = emptyList()): IntArray {
    val smooth = blur(blur(mask, wide, high, 3), wide, high, 3)
    val people = largeParts(BooleanArray(smooth.size) { smooth[it] > 0.5f }, wide, high) { it / 10 }
    // A small hole is a mistake of the mask. The space between an arm and the body is larger.
    val space = largeParts(BooleanArray(people.size) { !people[it] }, wide, high) { wide * high / 200 }
    val body = BooleanArray(people.size) { !space[it] }
    val within = distance(body, wide, high, true)
    val around = distance(body, wide, high, false)
    // A round body: high in the middle, low at the edge. The light comes from the top left.
    val round = blur(blur(FloatArray(body.size) { if (body[it]) sqrt(min(within[it], DEEP) / DEEP) else 0f }, wide, high, 5), wide, high, 5)
    // Large folds only. The face of the other person must not show on the face of the user.
    val fine = blur(blur(light, wide, high, 6), wide, high, 6)
    val broad = blur(blur(light, wide, high, 24), wide, high, 24)
    return IntArray(body.size) { index ->
        val x = index % wide
        val y = index / wide
        if (!body[index]) {
            val dark = (1f - (around[index] - 0.5f) / 5f).coerceIn(0f, 1f) * 0.55f
            return@IntArray (dark * 255).toInt() shl 24
        }
        // The edge of the picture is not an edge of the body.
        val cut = x < 5 || x >= wide - 5 || y >= high - 5 || y < 5
        val edge = if (cut) 0f else (1f - (within[index] - EDGE)).coerceIn(0f, 1f)
        fun at(px: Int, py: Int) = round[py.coerceIn(0, high - 1) * wide + px.coerceIn(0, wide - 1)]
        val slope = (at(x + 3, y) - at(x - 3, y)) * 1.1f + (at(x, y + 3) - at(x, y - 3)) * 0.8f
        // No folds on a face, so that the face of the other person does not lie on the face of the user.
        val clear = faces.minOfOrNull { hypot((x / wide.toFloat() - it.centerX) / it.width, (y / high.toFloat() - it.centerY) / it.height) } ?: 9f
        val fold = ((fine[index] - broad[index]) * 0.9f).coerceIn(-0.16f, 0.16f) * ((clear - 0.75f) / 0.35f).coerceIn(0f, 1f)
        val shade = (0.14f + slope * 1.9f + fold).coerceIn(-0.38f, 0.42f)
        val alpha = max(edge, kotlin.math.abs(shade))
        val white = if (shade >= 0f) 255 else (255 * edge).toInt()
        Color.argb((alpha * 255).toInt(), white, white, white)
    }
}

private const val EDGE = 4f
private const val DEEP = 46f

/** The mean of a square, one direction at a time. */
private fun blur(source: FloatArray, wide: Int, high: Int, reach: Int): FloatArray {
    fun pass(from: FloatArray, count: Int, length: Int, step: Int, next: Int): FloatArray {
        val to = FloatArray(from.size)
        for (line in 0 until count) {
            val start = line * next
            var sum = 0f
            for (i in -reach..reach) sum += from[start + i.coerceIn(0, length - 1) * step]
            for (i in 0 until length) {
                to[start + i * step] = sum / (2 * reach + 1)
                sum += from[start + (i + reach + 1).coerceAtMost(length - 1) * step] - from[start + (i - reach).coerceAtLeast(0) * step]
            }
        }
        return to
    }
    return pass(pass(source, high, wide, 1, wide), wide, high, wide, 1)
}

/** The distance from each pixel to the nearest pixel of the other kind. [inside] measures in the body. */
private fun distance(body: BooleanArray, wide: Int, high: Int, inside: Boolean): FloatArray {
    val far = FloatArray(body.size) { if (body[it] == inside) 1e6f else 0f }
    fun near(index: Int, x: Int, y: Int, dx: Int, dy: Int, cost: Float) {
        if (x + dx in 0 until wide && y + dy in 0 until high) far[index] = min(far[index], far[index + dy * wide + dx] + cost)
    }
    for (y in 0 until high) for (x in 0 until wide) {
        val i = y * wide + x
        near(i, x, y, -1, 0, 1f); near(i, x, y, 0, -1, 1f); near(i, x, y, -1, -1, 1.414f); near(i, x, y, 1, -1, 1.414f)
    }
    for (y in high - 1 downTo 0) for (x in wide - 1 downTo 0) {
        val i = y * wide + x
        near(i, x, y, 1, 0, 1f); near(i, x, y, 0, 1, 1f); near(i, x, y, 1, 1, 1.414f); near(i, x, y, -1, 1, 1.414f)
    }
    return far
}

/** Removes the small parts. [least] gets the size of the largest part, and gives the smallest size to keep. */
private fun largeParts(body: BooleanArray, wide: Int, high: Int, least: (Int) -> Int): BooleanArray {
    val part = IntArray(body.size)
    val sizes = mutableListOf(0)
    val open = IntArray(body.size)
    for (start in body.indices) {
        if (!body[start] || part[start] != 0) continue
        val name = sizes.size
        var count = 0
        var next = 0
        open[count++] = start
        part[start] = name
        while (next < count) {
            val i = open[next++]
            val x = i % wide
            fun visit(j: Int) { if (body[j] && part[j] == 0) { part[j] = name; open[count++] = j } }
            if (x > 0) visit(i - 1)
            if (x < wide - 1) visit(i + 1)
            if (i >= wide) visit(i - wide)
            if (i < wide * (high - 1)) visit(i + wide)
        }
        sizes += count
    }
    val limit = least(sizes.max())
    return BooleanArray(body.size) { body[it] && sizes[part[it]] >= limit }
}
