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
import kotlin.math.pow
import kotlin.math.sqrt

/*
 * Makes the 3D shape of a pose from any picture: a white edge, and soft light and shade inside.
 * The depth model (`camera/Depth.kt`) gives the 3D shape. The built-in poses use the same model.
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

/** The same values at a new size. */
internal fun Mask.stretched(wide: Int, high: Int): FloatArray = FloatArray(wide * high) { index ->
    val x = ((index % wide + 0.5f) / wide * width - 0.5f).coerceIn(0f, width - 1.001f)
    val y = ((index / wide + 0.5f) / high * height - 0.5f).coerceIn(0f, height - 1.001f)
    val at = y.toInt() * width + x.toInt()
    val a = x - x.toInt()
    val b = y - y.toInt()
    (values[at] * (1 - a) + values[at + 1] * a) * (1 - b) + (values[at + width] * (1 - a) + values[at + width + 1] * a) * b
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

/**
 * Makes the mask exact. The mask of the model has only 256 points on a side, so its edge is soft and wavy.
 * The edge moves to the nearest real edge in [guide] (guided filter, He et al. 2010).
 */
internal fun sharpen(mask: FloatArray, guide: FloatArray, wide: Int, high: Int, reach: Int, smooth: Float): FloatArray {
    fun mean(values: FloatArray) = box(values, wide, high, reach)
    val guideMean = mean(guide)
    val maskMean = mean(mask)
    val both = mean(FloatArray(mask.size) { guide[it] * mask[it] })
    val square = mean(FloatArray(mask.size) { guide[it] * guide[it] })
    val slope = FloatArray(mask.size) { (both[it] - guideMean[it] * maskMean[it]) / (square[it] - guideMean[it] * guideMean[it] + smooth) }
    val start = FloatArray(mask.size) { maskMean[it] - slope[it] * guideMean[it] }
    val slopes = mean(slope)
    val starts = mean(start)
    return FloatArray(mask.size) { (slopes[it] * guide[it] + starts[it]).coerceIn(0f, 1f) }
}

/**
 * ARGB pixels: a white edge, and the 3D shape of the body inside. This is the same method as for the built-in poses (`design/outlines`).
 * [depth] is the depth model's picture: a larger number is nearer. Without it, the inside stays plain. It never guesses folds.
 */
fun drawOutline(mask: FloatArray, light: FloatArray, wide: Int, high: Int, faces: List<FaceReading> = emptyList(), depth: FloatArray? = null): IntArray {
    val sharp = if (depth == null) sharpen(mask, light, wide, high, 9, 0.002f) else {
        val near = depth.min()
        val range = (depth.max() - near).coerceAtLeast(1e-6f)
        val byDepth = sharpen(mask, FloatArray(depth.size) { (depth[it] - near) / range }, wide, high, 12, 0.0004f)
        val byLight = sharpen(mask, light, wide, high, 9, 0.002f)
        FloatArray(mask.size) { byDepth[it] * 0.65f + byLight[it] * 0.35f }
    }
    val even = blur(sharp, wide, high, 2)
    val people = largeParts(BooleanArray(even.size) { even[it] > 0.5f }, wide, high) { it / 10 }
    // A small hole is a mistake of the mask. The space between an arm and the body is larger.
    val space = largeParts(BooleanArray(people.size) { !people[it] }, wide, high) { wide * high / 400 }
    val body = BooleanArray(people.size) { !space[it] }
    val soft = blur(FloatArray(body.size) { if (body[it]) 1f else 0f }, wide, high, 2)

    val shape = FloatArray(body.size)
    if (depth != null) {
        var low = Float.MAX_VALUE
        var top = -Float.MAX_VALUE
        for (i in body.indices) if (soft[i] > 0.95f) { low = min(low, depth[i]); top = max(top, depth[i]) }
        val range = (top - low).coerceAtLeast(1e-6f)
        for (i in body.indices) shape[i] = (depth[i] - low) / range
    }
    val fine = blur(shape, wide, high, 1)
    val broad = blur(shape, wide, high, 4)
    // The lines where one part is in front of another part: an arm, a jacket, a second person.
    val lines = FloatArray(body.size)
    val edges = FloatArray(body.size)
    for (y in 2 until high - 2) for (x in 2 until wide - 2) {
        val i = y * wide + x
        if (soft[i] > 0.5f) lines[i] = step(0.045f, 0.12f, hypot(fine[i + 2] - fine[i - 2], fine[i + 2 * wide] - fine[i - 2 * wide]))
        edges[i] = step(0.1f, 0.3f, hypot(soft[i + 1] - soft[i - 1], soft[i + wide] - soft[i - wide]))
    }
    keepLong(lines, wide, high, 300)
    val skin = FloatArray(body.size) { index ->
        // The face of the other person must not lie on the face of the user.
        val near = faces.minOfOrNull { hypot((index % wide / wide.toFloat() - it.centerX) / it.width, (index / wide / high.toFloat() - it.centerY) / it.height) } ?: 9f
        1f - step(0.95f, 0.6f, near)
    }
    val bright = FloatArray(body.size)
    val dark = FloatArray(body.size)
    for (y in 2 until high - 2) for (x in 2 until wide - 2) {
        val i = y * wide + x
        if (soft[i] < 0.03f) continue
        val across = (broad[i + 2] - broad[i - 2]) * 55f
        val down = (broad[i + 2 * wide] - broad[i - 2 * wide]) * 55f
        val flat = 1f / sqrt(1f + across * across + down * down)
        val lit = (across * 0.55f + down * 0.6f + 0.58f) * flat
        val rim = 0.62f * (1f - flat).pow(1.1f) + 0.38f * step(0.45f, 1f, lit)
        val inside = step(0.4f, 0.7f, soft[i])
        val calm = 0.35f + 0.65f * skin[i]
        bright[i] = inside * min(1f, calm * (0.03f + 0.5f * rim) + 0.75f * lines[i] * (0.5f + 0.5f * skin[i]))
        dark[i] = inside * calm * 0.3f * step(0.42f, -0.1f, lit)
    }
    val halo = blur(FloatArray(body.size) { max(edges[it], if (bright[it] > 0.5f) bright[it] else 0f) }, wide, high, 3)
    return IntArray(body.size) { i ->
        val white = max(bright[i], edges[i])
        val black = max(dark[i], halo[i] * 0.75f).coerceAtMost(0.5f)
        val alpha = white + black * (1f - white)
        val tone = if (alpha > 0f) (255f * white / alpha).toInt() else 0
        Color.argb((alpha * 255f).toInt(), tone, tone, tone)
    }
}

/** A soft step from 0 at [from] to 1 at [to]. */
private fun step(from: Float, to: Float, value: Float): Float {
    val t = ((value - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Removes the short pieces of line. They do not help the user. */
private fun keepLong(lines: FloatArray, wide: Int, high: Int, least: Int) {
    val long = largeParts(BooleanArray(lines.size) { lines[it] >= 0.22f }, wide, high) { least }
    for (i in lines.indices) if (lines[i] >= 0.22f && !long[i]) lines[i] = 0f
}

/** The mean of a square, two times. This is close to a round blur. */
private fun blur(source: FloatArray, wide: Int, high: Int, reach: Int): FloatArray = box(box(source, wide, high, reach), wide, high, reach)

/** The mean of a square, one direction at a time. */
private fun box(source: FloatArray, wide: Int, high: Int, reach: Int): FloatArray {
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
