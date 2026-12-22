package com.aayanrehman.realphotostudio.shoot

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.annotation.DrawableRes

/** Where the subject is: 1 is the subject, 0 is the background. The size can be smaller than the photo. */
class Mask(val width: Int, val height: Int, val values: FloatArray) {
    fun share(): Float = if (values.isEmpty()) 0f else values.count { it > 0.5f }.toFloat() / values.size

    /** The transparency of the subject. The curve removes the gray veil of a weak mask, but keeps soft hair. */
    fun toAlpha(): Bitmap {
        val pixels = IntArray(values.size) { (soft(values[it]) * 255f + 0.5f).toInt() shl 24 }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    companion object {
        fun soft(value: Float): Float {
            val t = ((value - 0.3f) / 0.5f).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }
    }
}

/** What goes behind the subject. */
sealed interface Backdrop {
    /** The real background, out of focus. [strength] goes from 0 to 1. */
    data class Blur(val strength: Float) : Backdrop
    data class Plain(val color: Int) : Backdrop
    data class Scene(@DrawableRes val picture: Int) : Backdrop
    /** A picture of the user. */
    data class Own(val picture: Bitmap) : Backdrop
}

/** Puts the subject of [photo] in front of [backdrop]. [scene] loads a picture of the app. */
fun changeBackground(photo: Bitmap, mask: Mask, backdrop: Backdrop, scene: (Int) -> Bitmap): Bitmap {
    val width = photo.width
    val height = photo.height
    val smooth = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(result)
    val alpha = mask.toAlpha()
    var light: Paint? = null
    when (backdrop) {
        is Backdrop.Plain -> canvas.drawColor(backdrop.color)
        is Backdrop.Blur -> canvas.stretch(blurBehind(photo, mask, backdrop.strength), width, height, smooth)
        is Backdrop.Scene, is Backdrop.Own -> {
            val picture = if (backdrop is Backdrop.Scene) scene(backdrop.picture) else (backdrop as Backdrop.Own).picture
            // Fill the photo, and keep the shape of the picture.
            val scale = maxOf(width.toFloat() / picture.width, height.toFloat() / picture.height)
            canvas.drawBitmap(picture, Matrix().apply {
                postScale(scale, scale)
                postTranslate((width - picture.width * scale) / 2, (height - picture.height * scale) / 2)
            }, smooth)
            light = Paint(smooth).apply { colorFilter = ColorMatrixColorFilter(lightOf(picture)) }
        }
    }
    // A layer, so that the mask cuts only the subject and not the new background.
    canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
    canvas.drawBitmap(photo, 0f, 0f, light)
    canvas.stretch(alpha, width, height, Paint(smooth).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
    canvas.restore()
    return result
}

private fun Canvas.stretch(picture: Bitmap, width: Int, height: Int, paint: Paint) =
    drawBitmap(picture, Matrix().apply { postScale(width.toFloat() / picture.width, height.toFloat() / picture.height) }, paint)

/** A small part of the color of the new place goes on the subject. Without it, the subject looks like a sticker. */
private fun lightOf(picture: Bitmap): ColorMatrix {
    val one = Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(picture, 16, 16, true), 1, 1, true).getPixel(0, 0)
    val r = (one shr 16 and 0xFF) + 1f
    val g = (one shr 8 and 0xFF) + 1f
    val b = (one and 0xFF) + 1f
    val mean = (r + g + b) / 3f
    // Only the color, and only a little. The brightness of the skin must not change.
    fun part(value: Float) = 1f + (value / mean - 1f).coerceIn(-0.6f, 0.6f) * 0.13f
    return ColorMatrix().apply { setScale(part(r), part(g), part(b), 1f) }
}

/**
 * Blurs only the background. A usual blur also spreads the color of the person into the background, and makes a glow around the head.
 * The result is small. A blurred picture has no detail, so nothing is lost.
 */
internal fun blurBehind(photo: Bitmap, mask: Mask, strength: Float): Bitmap {
    val scale = minOf(1f, 360f / maxOf(photo.width, photo.height))
    val w = (photo.width * scale).toInt().coerceAtLeast(1)
    val h = (photo.height * scale).toInt().coerceAtLeast(1)
    val pixels = IntArray(w * h)
    Bitmap.createScaledBitmap(photo, w, h, true).copy(Bitmap.Config.ARGB_8888, false).getPixels(pixels, 0, w, 0, 0, w, h)
    val weight = FloatArray(w * h) { i ->
        val value = mask.values[(i / w) * mask.height / h * mask.width + (i % w) * mask.width / w]
        // Also leave out the soft edge of the person.
        1f - Mask.soft((value * 1.6f).coerceAtMost(1f)) + 0.0005f
    }
    val channels = Array(3) { c -> FloatArray(w * h) { (pixels[it] shr (16 - 8 * c) and 0xFF) * weight[it] } }
    val radius = (2 + strength.coerceIn(0f, 1f) * 12).toInt()
    val total = smooth(weight, w, h, radius)
    val done = channels.map { smooth(it, w, h, radius) }
    for (i in pixels.indices) {
        fun value(c: Int) = (done[c][i] / total[i]).toInt().coerceIn(0, 255)
        pixels[i] = 0xFF shl 24 or (value(0) shl 16) or (value(1) shl 8) or value(2)
    }
    return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
}

/** Three box filters are almost the same as a soft lens blur. */
internal fun smooth(values: FloatArray, w: Int, h: Int, radius: Int): FloatArray {
    var from = values.copyOf()
    var to = FloatArray(values.size)
    fun pass(count: Int, length: Int, at: (Int, Int) -> Int) {
        for (line in 0 until count) {
            var sum = 0f
            for (k in -radius..radius) sum += from[at(line, k.coerceIn(0, length - 1))]
            for (k in 0 until length) {
                to[at(line, k)] = sum / (2 * radius + 1)
                sum += from[at(line, (k + radius + 1).coerceAtMost(length - 1))] - from[at(line, (k - radius).coerceAtLeast(0))]
            }
        }
        from = to.also { to = from }
    }
    repeat(3) {
        pass(h, w) { line, k -> line * w + k }
        pass(w, h) { line, k -> k * w + line }
    }
    return from
}
