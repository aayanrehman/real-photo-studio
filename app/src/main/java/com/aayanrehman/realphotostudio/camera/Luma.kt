package com.aayanrehman.realphotostudio.camera

import java.nio.ByteBuffer

/** A rectangle in fractions (0 to 1) of an image. */
data class Region(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    companion object {
        val FULL = Region(0f, 0f, 1f, 1f)
    }
}

/**
 * Changes a region of the upright image to the same region in the sensor buffer.
 * [rotation] is the clockwise rotation, in degrees, that makes the buffer upright.
 */
fun Region.toBuffer(rotation: Int): Region = when (rotation) {
    90 -> Region(top, 1f - right, bottom, 1f - left)
    180 -> Region(1f - right, 1f - bottom, 1f - left, 1f - top)
    270 -> Region(1f - bottom, left, 1f - top, right)
    else -> this
}

/** Mean value (0 to 255) of a region in one plane of a frame. It reads a grid of samples, not each pixel. */
fun meanLuma(y: ByteBuffer, width: Int, height: Int, rowStride: Int, region: Region, pixelStride: Int = 1): Float {
    val x0 = (region.left.coerceIn(0f, 1f) * (width - 1)).toInt()
    val x1 = (region.right.coerceIn(0f, 1f) * (width - 1)).toInt()
    val y0 = (region.top.coerceIn(0f, 1f) * (height - 1)).toInt()
    val y1 = (region.bottom.coerceIn(0f, 1f) * (height - 1)).toInt()
    val stepX = ((x1 - x0) / GRID).coerceAtLeast(1)
    val stepY = ((y1 - y0) / GRID).coerceAtLeast(1)

    var sum = 0L
    var count = 0
    for (row in y0..y1 step stepY) {
        for (col in x0..x1 step stepX) {
            sum += y.get(row * rowStride + col * pixelStride).toInt() and 0xFF
            count++
        }
    }
    return if (count == 0) 0f else sum.toFloat() / count
}

private const val GRID = 32
