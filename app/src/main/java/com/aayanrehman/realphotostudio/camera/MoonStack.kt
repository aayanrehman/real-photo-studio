package com.aayanrehman.realphotostudio.camera

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import java.io.File
import java.io.IOException
import kotlin.math.hypot

/** A square cut from a photo, as separate red, green and blue values. */
class Patch(val size: Int, val channels: Array<ByteArray>) {
    fun value(channel: Int, index: Int) = channels[channel][index].toInt() and 0xFF
    fun luma(x: Int, y: Int) = value(1, y * size + x)

    /** The strength of fine detail. A blurred photo has a low value. */
    fun sharpness(): Double {
        var sum = 0.0
        for (y in 1 until size - 1) for (x in 1 until size - 1) {
            val edge = 4 * luma(x, y) - luma(x - 1, y) - luma(x + 1, y) - luma(x, y - 1) - luma(x, y + 1)
            sum += edge * edge
        }
        return sum / (size * size)
    }
}

/** Finds the small move, in pixels, that puts [patch] on top of [base]. */
fun align(base: Patch, patch: Patch, reach: Int = 5): Pair<Int, Int> {
    var best = 0 to 0
    var least = Double.MAX_VALUE
    val step = (base.size / 160).coerceAtLeast(1)
    for (dy in -reach..reach) for (dx in -reach..reach) {
        var sum = 0.0
        for (y in reach until base.size - reach step step) for (x in reach until base.size - reach step step) {
            val gap = base.luma(x, y) - patch.luma(x + dx, y + dy)
            sum += gap * gap
        }
        if (sum < least) { least = sum; best = dx to dy }
    }
    return best
}

/** Puts the pictures on top of the first one and takes the mean. This removes grain. */
fun stack(patches: List<Patch>): Patch {
    val base = patches.first()
    val size = base.size
    val sums = Array(3) { IntArray(size * size) }
    for (patch in patches) {
        val (dx, dy) = if (patch === base) 0 to 0 else align(base, patch)
        for (y in 0 until size) for (x in 0 until size) {
            val from = (y + dy).coerceIn(0, size - 1) * size + (x + dx).coerceIn(0, size - 1)
            for (c in 0..2) sums[c][y * size + x] += patch.value(c, from)
        }
    }
    return Patch(size, Array(3) { c -> ByteArray(size * size) { (sums[c][it] / patches.size).toByte() } })
}

/** Makes the edges that are in the picture clearer. It does not add detail that the camera did not see. */
fun sharpen(patch: Patch, amount: Float = 0.7f): Patch {
    val size = patch.size
    return Patch(size, Array(3) { c ->
        ByteArray(size * size) { i ->
            val x = i % size
            val y = i / size
            var sum = 0
            for (oy in -1..1) for (ox in -1..1) sum += patch.value(c, (y + oy).coerceIn(0, size - 1) * size + (x + ox).coerceIn(0, size - 1))
            val old = patch.value(c, i)
            (old + (old - sum / 9f) * amount).toInt().coerceIn(0, 255).toByte()
        }
    })
}

/**
 * Joins the photos of a burst into one moon photo. It keeps only the sharpest 40 percent, because the air
 * and the hand blur the others. Returns the first photo when it cannot find the moon.
 */
fun joinMoon(files: List<File>): Bitmap {
    val keep = (files.size * 2 / 5).coerceAtLeast(1)
    var chosen: Bitmap? = null
    var left = 0
    var top = 0
    var size = 0
    val best = mutableListOf<Pair<Double, Patch>>()
    for (file in files) {
        val photo = ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, _, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = true
        }
        val moon = findMoon(LumaGrid.from(photo, 480))
        if (moon == null) {
            if (chosen == null) chosen = photo else photo.recycle()
            continue
        }
        if (size == 0) size = (moon.size * photo.height * 1.4f).toInt().coerceIn(64, minOf(1_400, photo.width, photo.height))
        val x = (moon.centerX * photo.width - size / 2).toInt().coerceIn(0, photo.width - size)
        val y = (moon.centerY * photo.height - size / 2).toInt().coerceIn(0, photo.height - size)
        val patch = photo.patch(x, y, size)
        val sharpness = patch.sharpness()
        if (best.isEmpty() || sharpness > best.first().first) {
            chosen?.recycle()
            chosen = photo
            left = x
            top = y
        } else {
            photo.recycle()
        }
        best += sharpness to patch
        best.sortByDescending { it.first }
        if (best.size > keep) best.removeAt(best.lastIndex)
    }
    val result = chosen ?: throw IOException("No photo in the burst")
    if (best.size > 1) result.blend(sharpen(stack(best.map { it.second })), left, top, size)
    return result
}

internal fun Bitmap.patch(left: Int, top: Int, size: Int): Patch {
    val pixels = IntArray(size * size)
    getPixels(pixels, 0, size, left, top, size, size)
    return Patch(size, Array(3) { c -> ByteArray(pixels.size) { (pixels[it] shr (16 - 8 * c)).toByte() } })
}

/** Writes the patch into the photo. The edge is soft, so that no line is visible. */
private fun Bitmap.blend(patch: Patch, left: Int, top: Int, size: Int) {
    val pixels = IntArray(size * size)
    getPixels(pixels, 0, size, left, top, size, size)
    val half = size / 2f
    for (i in pixels.indices) {
        val far = hypot(i % size - half, i / size - half) / half
        val part = ((1f - far) / 0.15f).coerceIn(0f, 1f)
        var color = 0xFF
        for (c in 0..2) {
            val old = pixels[i] shr (16 - 8 * c) and 0xFF
            color = color shl 8 or (old + (patch.value(c, i) - old) * part).toInt()
        }
        pixels[i] = color
    }
    setPixels(pixels, 0, size, left, top, size, size)
}
