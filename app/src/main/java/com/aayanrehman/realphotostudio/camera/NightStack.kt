package com.aayanrehman.realphotostudio.camera

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import com.aayanrehman.realphotostudio.director.DARK_ROOM
import java.io.File
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow

/** Decides when the place is dark. The two limits are different, so that night mode does not go on and off again and again. */
class NightSensor {
    var dark = false
        private set
    private var count = 0

    fun update(ev: Float?): Boolean {
        val now = if (ev == null) dark else if (dark) ev < DARK_ROOM + 1f else ev < DARK_ROOM
        count = if (now == dark) 0 else count + 1
        // A hand in front of the camera for a moment is not a night.
        if (count >= 3) { dark = now; count = 0 }
        return dark
    }
}

/**
 * Joins the photos of a burst. The mean of many photos has less grain, and then the dark parts can become brighter.
 * Things that move stay sharp. The app compares small blocks, because in the dark a face that moves changes each pixel
 * less than the grain does. A block that moved comes from the [base] photo only. It keeps its grain, but also its shape.
 */
fun joinNight(files: List<File>, base: Int): Bitmap {
    val result = loadNight(files[base])
    val width = result.width
    val height = result.height
    val small = LumaGrid.from(result, SMALL)
    val side = minOf(512, width, height)
    val left = (width - side) / 2
    val top = (height - side) / 2
    val middle = result.patch(left, top, side)
    val sums = Array(3) { ShortArray(width * height) }
    val counts = ByteArray(width * height) { FULL.toByte() }
    val baseBlocks = blocks(result, 0, 0, width, height)
    val old = IntArray(width)
    val new = IntArray(width)

    for (y in 0 until height) {
        result.getPixels(old, 0, width, 0, y, width, 1)
        for (x in 0 until width) for (c in 0..2) sums[c][y * width + x] = ((old[x] shr (16 - 8 * c) and 0xFF) * FULL).toShort()
    }
    files.forEachIndexed { index, file ->
        if (index == base) return@forEachIndexed
        val photo = loadNight(file)
        if (photo.width == width && photo.height == height) {
            // First the large move of the hand, on a small copy. Then the exact move, on the full photo.
            val (sx, sy) = shift(small, LumaGrid.from(photo, SMALL))
            val cx = sx * width / small.width
            val cy = sy * height / small.height
            val fine = if (left + cx in 0..width - side && top + cy in 0..height - side) align(middle, photo.patch(left + cx, top + cy, side)) else 0 to 0
            val dx = cx + fine.first
            val dy = cy + fine.second
            val still = stillness(baseBlocks, blocks(photo, dx, dy, width, height), width / BLOCK, height / BLOCK)
            for (y in maxOf(0, -dy) until minOf(height, height - dy)) {
                result.getPixels(old, 0, width, 0, y, width, 1)
                photo.getPixels(new, 0, width, 0, y + dy, width, 1)
                for (x in maxOf(0, -dx) until minOf(width, width - dx)) {
                    val a = old[x]
                    val b = new[x + dx]
                    if (difference(a, b) > MOVED) continue
                    val part = still.at(x, y)
                    if (part == 0) continue
                    val i = y * width + x
                    counts[i] = (counts[i] + part).toByte()
                    for (c in 0..2) sums[c][i] = (sums[c][i] + (b shr (16 - 8 * c) and 0xFF) * part).toShort()
                }
            }
        }
        photo.recycle()
    }

    val curve = liftCurve(small.mean())
    for (y in 0 until height) {
        for (x in 0 until width) {
            val i = y * width + x
            var color = 0xFF
            for (c in 0..2) color = color shl 8 or curve[(sums[c][i] + counts[i] / 2) / counts[i]]
            old[x] = color
        }
        result.setPixels(old, 0, width, 0, y, width, 1)
    }
    return result
}

/** The mean light of each block. A mean has almost no grain. Blocks outside the photo are null (-1). */
private fun blocks(photo: Bitmap, dx: Int, dy: Int, width: Int, height: Int): FloatArray {
    val across = width / BLOCK
    val down = height / BLOCK
    val sums = FloatArray(across * down)
    val row = IntArray(photo.width)
    for (y in 0 until down * BLOCK) {
        if (y + dy !in 0 until photo.height) continue
        photo.getPixels(row, 0, photo.width, 0, y + dy, photo.width, 1)
        for (x in maxOf(0, -dx) until minOf(across * BLOCK, photo.width - dx)) {
            val color = row[x + dx]
            sums[y / BLOCK * across + x / BLOCK] += ((color shr 16 and 0xFF) + 2 * (color shr 8 and 0xFF) + (color and 0xFF)) / 4f
        }
    }
    for (by in 0 until down) for (bx in 0 until across) {
        val inside = bx * BLOCK + dx >= 0 && (bx + 1) * BLOCK + dx <= photo.width && by * BLOCK + dy >= 0 && (by + 1) * BLOCK + dy <= photo.height
        sums[by * across + bx] = if (inside) sums[by * across + bx] / (BLOCK * BLOCK) else -1f
    }
    return sums
}

/** How much each block of a photo counts: 0 when something moved there, 1 when it is the same. */
private class Stillness(val parts: FloatArray, val across: Int, val down: Int) {
    /** 0 to [FULL]. The value changes slowly between blocks, so that the blocks have no visible edges. */
    fun at(x: Int, y: Int): Int {
        val bx = ((x + 0.5f) / BLOCK - 0.5f).coerceIn(0f, across - 1f)
        val by = ((y + 0.5f) / BLOCK - 0.5f).coerceIn(0f, down - 1f)
        val left = bx.toInt()
        val top = by.toInt()
        val right = minOf(left + 1, across - 1)
        val bottom = minOf(top + 1, down - 1)
        val fx = bx - left
        val fy = by - top
        val high = parts[top * across + left] * (1 - fx) + parts[top * across + right] * fx
        val low = parts[bottom * across + left] * (1 - fx) + parts[bottom * across + right] * fx
        return ((high * (1 - fy) + low * fy) * FULL + 0.5f).toInt()
    }
}

private fun stillness(base: FloatArray, other: FloatArray, across: Int, down: Int): Stillness {
    val known = base.indices.filter { other[it] >= 0f }
    if (known.isEmpty()) return Stillness(FloatArray(base.size), across, down)
    // The camera can change its light a little between two photos. That is not a move.
    val light = known.map { other[it] - base[it] }.sorted()[known.size / 2]
    val grain = known.map { abs(other[it] - base[it] - light) }.sorted()[known.size / 2]
    val limit = (grain * 4f).coerceIn(1.5f, 5f)
    val moved = BooleanArray(base.size) { other[it] < 0f || abs(other[it] - base[it] - light) > limit }
    // The plain parts of a face look the same after a move, so the blocks around a move do not count too.
    val parts = FloatArray(base.size) { i ->
        val x = i % across
        val y = i / across
        val near = (-REACH..REACH).any { dy -> (-REACH..REACH).any { dx -> x + dx in 0 until across && y + dy in 0 until down && moved[(y + dy) * across + x + dx] } }
        if (near) 0f else 1f
    }
    return Stillness(parts, across, down)
}

/** Makes a dark photo brighter, but a night must still look like a night. White stays white. */
internal fun liftCurve(mean: Float): IntArray {
    val power = if (mean in 2f..NIGHT_BRIGHTNESS) (ln(NIGHT_BRIGHTNESS / 255f) / ln(mean / 255f)).coerceIn(0.7f, 1f) else 1f
    return IntArray(256) { (255f * (it / 255f).pow(power)).toInt().coerceIn(0, 255) }
}

private fun difference(a: Int, b: Int) =
    (abs((a shr 16 and 0xFF) - (b shr 16 and 0xFF)) + 2 * abs((a shr 8 and 0xFF) - (b shr 8 and 0xFF)) + abs((a and 0xFF) - (b and 0xFF))) / 4

/** The move of the full picture between two small copies. */
internal fun shift(base: LumaGrid, other: LumaGrid, reach: Int = 24): Pair<Int, Int> {
    if (base.width != other.width || base.height != other.height) return 0 to 0
    var best = 0 to 0
    var least = Long.MAX_VALUE
    for (dy in -reach..reach) for (dx in -reach..reach) {
        var sum = 0L
        for (y in reach until base.height - reach step 5) for (x in reach until base.width - reach step 5) sum += abs(base[x, y] - other[x + dx, y + dy])
        if (sum < least) { least = sum; best = dx to dy }
    }
    return best
}

/** Eight megapixels are enough for a night photo, and they fit in the memory of a small phone. */
private fun loadNight(file: File): Bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    decoder.isMutableRequired = true
    val scale = LONG_SIDE.toFloat() / maxOf(info.size.width, info.size.height)
    if (scale < 1f) decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
}

private const val LONG_SIDE = 3_264
private const val SMALL = 480
private const val MOVED = 24
private const val BLOCK = 8
private const val REACH = 2
private const val FULL = 4
private const val NIGHT_BRIGHTNESS = 72f
