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
 * Things that move stay sharp: a pixel that is very different from the [base] photo does not count.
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
    val counts = ByteArray(width * height) { 1 }
    val old = IntArray(width)
    val new = IntArray(width)

    for (y in 0 until height) {
        result.getPixels(old, 0, width, 0, y, width, 1)
        for (x in 0 until width) for (c in 0..2) sums[c][y * width + x] = (old[x] shr (16 - 8 * c) and 0xFF).toShort()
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
            for (y in maxOf(0, -dy) until minOf(height, height - dy)) {
                result.getPixels(old, 0, width, 0, y, width, 1)
                photo.getPixels(new, 0, width, 0, y + dy, width, 1)
                for (x in maxOf(0, -dx) until minOf(width, width - dx)) {
                    val a = old[x]
                    val b = new[x + dx]
                    if (difference(a, b) > MOVED) continue
                    val i = y * width + x
                    counts[i]++
                    for (c in 0..2) sums[c][i] = (sums[c][i] + (b shr (16 - 8 * c) and 0xFF)).toShort()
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
private const val NIGHT_BRIGHTNESS = 72f
