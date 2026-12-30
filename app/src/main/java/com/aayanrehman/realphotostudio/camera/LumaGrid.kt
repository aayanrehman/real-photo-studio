package com.aayanrehman.realphotostudio.camera

import android.graphics.Bitmap
import com.aayanrehman.realphotostudio.director.BrightSpot
import java.nio.ByteBuffer
import kotlin.math.abs

/** A small upright copy of the brightness of a frame. All measures of the scene use it. */
class LumaGrid(val width: Int, val height: Int, private val values: IntArray) {
    operator fun get(x: Int, y: Int): Int = values[y * width + x]

    private inline fun each(region: Region, block: (x: Int, y: Int) -> Unit) {
        val x0 = (region.left.coerceIn(0f, 1f) * (width - 1)).toInt()
        val x1 = (region.right.coerceIn(0f, 1f) * (width - 1)).toInt()
        val y0 = (region.top.coerceIn(0f, 1f) * (height - 1)).toInt()
        val y1 = (region.bottom.coerceIn(0f, 1f) * (height - 1)).toInt()
        for (y in y0..y1) for (x in x0..x1) block(x, y)
    }

    fun mean(region: Region = Region.FULL): Float {
        var sum = 0L
        var count = 0
        each(region) { x, y -> sum += this[x, y]; count++ }
        return if (count == 0) 0f else sum.toFloat() / count
    }

    /** How many points have each level of light, from dark to bright. The longest bar is 1. */
    fun bars(count: Int = 9): List<Float> {
        val hits = IntArray(count)
        for (value in values) hits[value * count / 256]++
        val most = hits.max().coerceAtLeast(1)
        return hits.map { it.toFloat() / most }
    }

    /** The part of a region that is pure white. The camera kept no detail there. */
    fun blown(region: Region, without: Region? = null) = share(region, without) { x, y -> this[x, y] >= 250 }

    /** The part of a region with a strong edge. A plain wall has almost none. */
    fun edges(region: Region, without: Region? = null) = share(region, without) { x, y ->
        x + 1 < width && y + 1 < height && maxOf(abs(this[x, y] - this[x + 1, y]), abs(this[x, y] - this[x, y + 1])) > 18
    }

    private inline fun share(region: Region, without: Region?, test: (Int, Int) -> Boolean): Float {
        var hits = 0
        var count = 0
        each(region) { x, y ->
            val fx = x.toFloat() / width
            val fy = y.toFloat() / height
            if (without == null || fx !in without.left..without.right || fy !in without.top..without.bottom) {
                count++
                if (test(x, y)) hits++
            }
        }
        return if (count == 0) 0f else hits.toFloat() / count
    }

    /** The largest group of pure white points outside [without], such as a lamp or a window. */
    fun brightSpot(without: Region?): BrightSpot? {
        val free = BooleanArray(width * height) { i ->
            val fx = (i % width).toFloat() / width
            val fy = (i / width).toFloat() / height
            values[i] >= 245 && (without == null || fx !in without.left..without.right || fy !in without.top..without.bottom)
        }
        val queue = IntArray(width * height)
        var most = 0
        var best: BrightSpot? = null
        for (start in free.indices) {
            if (!free[start]) continue
            var end = 0
            var sumX = 0L
            var sumY = 0L
            queue[end++] = start
            free[start] = false
            var next = 0
            while (next < end) {
                val i = queue[next++]
                val x = i % width
                val y = i / width
                sumX += x
                sumY += y
                if (x > 0 && free[i - 1]) { free[i - 1] = false; queue[end++] = i - 1 }
                if (x < width - 1 && free[i + 1]) { free[i + 1] = false; queue[end++] = i + 1 }
                if (y > 0 && free[i - width]) { free[i - width] = false; queue[end++] = i - width }
                if (y < height - 1 && free[i + width]) { free[i + width] = false; queue[end++] = i + width }
            }
            if (end > most) {
                most = end
                best = BrightSpot((sumX.toFloat() / end + 0.5f) / width, (sumY.toFloat() / end + 0.5f) / height, end.toFloat() / (width * height))
            }
        }
        return best
    }

    /** -1 to 1: which half of the face has more light. It compares a face with itself, so skin color has no effect. */
    fun side(face: Region): Float {
        val middle = (face.left + face.right) / 2
        // The sides of the face box contain hair and background.
        val inset = (face.right - face.left) * 0.18f
        val left = mean(face.copy(left = face.left + inset, right = middle))
        val right = mean(face.copy(left = middle, right = face.right - inset))
        return if (left + right < 1f) 0f else (right - left) / ((right + left) / 2)
    }

    companion object {
        /** The same small copy, made from a photo. */
        fun from(photo: Bitmap, rows: Int): LumaGrid {
            val small = Bitmap.createScaledBitmap(photo, (rows * photo.width / photo.height).coerceAtLeast(1), rows, true)
            val pixels = IntArray(small.width * small.height)
            small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
            return LumaGrid(small.width, small.height, IntArray(pixels.size) { pixels[it] shr 8 and 0xFF })
        }

        /** Reads the Y plane. [rotation] is the clockwise rotation, in degrees, that makes the frame upright. */
        fun from(y: ByteBuffer, bufferWidth: Int, bufferHeight: Int, rowStride: Int, rotation: Int, rows: Int = 128): LumaGrid {
            val sideways = rotation % 180 != 0
            val uprightWidth = if (sideways) bufferHeight else bufferWidth
            val uprightHeight = if (sideways) bufferWidth else bufferHeight
            val height = minOf(rows, uprightHeight)
            val width = (height * uprightWidth / uprightHeight).coerceAtLeast(1)
            val values = IntArray(width * height)
            for (row in 0 until height) for (col in 0 until width) {
                val u = col * uprightWidth / width
                val v = row * uprightHeight / height
                val (bx, by) = when (rotation) {
                    90 -> v to bufferHeight - 1 - u
                    180 -> bufferWidth - 1 - u to bufferHeight - 1 - v
                    270 -> bufferWidth - 1 - v to u
                    else -> u to v
                }
                values[row * width + col] = y.get(by * rowStride + bx).toInt() and 0xFF
            }
            return LumaGrid(width, height, values)
        }
    }
}
