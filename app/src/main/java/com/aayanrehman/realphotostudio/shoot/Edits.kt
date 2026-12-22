package com.aayanrehman.realphotostudio.shoot

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint

/** Shapes for the crop. [ratio] is width divided by height. Null keeps the shape of the photo. */
enum class Crop(val title: Txt, val ratio: Float?) {
    ORIGINAL(Txt("Original", "पूरी"), null),
    SQUARE(Txt("Square", "चौकोर"), 1f),
    POST(Txt("4:5 post", "4:5 पोस्ट"), 4f / 5f),
    STORY(Txt("9:16 story", "9:16 स्टोरी"), 9f / 16f),
    PASSPORT(Txt("Passport", "पासपोर्ट"), 35f / 45f),
}

/**
 * Honest edits only: light, color, crop and rotation. No edit changes the face or the body.
 * Each value goes from -1 to 1. Zero means no change.
 */
data class Edits(
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val warmth: Float = 0f,
    val color: Float = 0f,
    val quarterTurns: Int = 0,
    val crop: Crop = Crop.ORIGINAL,
) {
    /** The 4 x 5 color matrix. The preview and the saved photo use the same one. */
    fun matrix(): FloatArray {
        val scale = 1f + contrast * 0.5f
        val offset = 128f * (1f - scale) + brightness * 80f
        val light = ColorMatrix(
            floatArrayOf(
                scale * (1f + warmth * 0.14f), 0f, 0f, 0f, offset,
                0f, scale, 0f, 0f, offset,
                0f, 0f, scale * (1f - warmth * 0.14f), 0f, offset,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        light.preConcat(ColorMatrix().apply { setSaturation(1f + color * 0.8f) })
        return light.array
    }
}

/** The largest centered part with the shape [ratio], as left, top, width and height. */
fun cropArea(width: Int, height: Int, ratio: Float?): IntArray {
    if (ratio == null) return intArrayOf(0, 0, width, height)
    val w = minOf(width, (height * ratio).toInt()).coerceAtLeast(1)
    val h = minOf(height, (width / ratio).toInt()).coerceAtLeast(1)
    return intArrayOf((width - w) / 2, (height - h) / 2, w, h)
}

/** Rotates, then crops. The colors do not change here. */
fun Bitmap.reshape(edits: Edits): Bitmap {
    val turn = Matrix().apply { postRotate(edits.quarterTurns * 90f) }
    val turned = Bitmap.createBitmap(this, 0, 0, width, height, turn, true)
    val (left, top, w, h) = cropArea(turned.width, turned.height, edits.crop.ratio)
    return Bitmap.createBitmap(turned, left, top, w, h)
}

fun Bitmap.applyEdits(edits: Edits): Bitmap {
    val shaped = reshape(edits)
    val result = Bitmap.createBitmap(shaped.width, shaped.height, Bitmap.Config.ARGB_8888)
    Canvas(result).drawBitmap(shaped, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(edits.matrix()) })
    return result
}
