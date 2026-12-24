package com.aayanrehman.realphotostudio.shoot

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.hypot

/** Drawing styles. The phone calculates them; no server and no invented details. */
enum class Style(val title: Txt) {
    NONE(Txt("Photo", "फ़ोटो")),
    SKETCH(Txt("Sketch", "स्केच")),
    COMIC(Txt("Comic", "कॉमिक")),
    POSTER(Txt("Poster", "पोस्टर")),
}

private val Int.red get() = this shr 16 and 0xFF
private val Int.green get() = this shr 8 and 0xFF
private val Int.blue get() = this and 0xFF
private fun rgb(r: Int, g: Int, b: Int) = 0xFF shl 24 or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)
private fun luma(c: Int) = c.red * 0.299f + c.green * 0.587f + c.blue * 0.114f

fun Bitmap.withStyle(style: Style): Bitmap {
    if (style == Style.NONE) return this
    val w = width
    val h = height
    val pixels = IntArray(w * h)
    getPixels(pixels, 0, w, 0, 0, w, h)
    val gray = FloatArray(w * h) { luma(pixels[it]) }
    // The size of the lines follows the size of the photo. The preview and the saved photo then look the same.
    val line = (maxOf(w, h) / 420).coerceAtLeast(1)
    when (style) {
        Style.NONE -> Unit
        Style.SKETCH -> {
            // The photo divided by its own blur leaves only the lines, as a pencil does.
            // A very small blur first: pores and noise are not lines.
            val calm = smooth(gray, w, h, line)
            val soft = smooth(gray, w, h, line * 5)
            for (i in pixels.indices) {
                val value = ((calm[i] + 6f) / (soft[i] + 1f)).coerceAtMost(1f)
                val dark = (value * value * value * 255f * 0.82f + calm[i] * 0.18f).toInt()
                pixels[i] = rgb(dark, dark, (dark * 0.98f).toInt())
            }
        }
        Style.COMIC -> {
            val soft = List(3) { c -> smooth(FloatArray(w * h) { (pixels[it] shr (16 - 8 * c) and 0xFF).toFloat() }, w, h, line) }
            val calm = smooth(gray, w, h, line)
            for (y in 0 until h) for (x in 0 until w) {
                val i = y * w + x
                val dx = calm[y * w + (x + line).coerceAtMost(w - 1)] - calm[y * w + (x - line).coerceAtLeast(0)]
                val dy = calm[(y + line).coerceAtMost(h - 1) * w + x] - calm[(y - line).coerceAtLeast(0) * w + x]
                val ink = 1f - ((hypot(dx, dy) - 26f) / 30f).coerceIn(0f, 1f) * 0.85f
                // Six steps of brightness, with a short, soft change between them. The color itself has no steps, so a wall stays one color.
                val step = calm[i] / 42f
                val base = step.toInt()
                val bright = (base + ((step - base - 0.35f) / 0.3f).coerceIn(0f, 1f)) * 42f
                fun flat(c: Int) = ((bright + (soft[c][i] - calm[i]) * 1.45f) * ink * 1.06f).toInt()
                pixels[i] = rgb(flat(0), flat(1), flat(2))
            }
        }
        Style.POSTER -> {
            val calm = smooth(gray, w, h, line)
            for (i in pixels.indices) pixels[i] = PosterInks.zipWithNext().firstOrNull { (_, next) -> calm[i] < next.first }?.first?.second ?: PosterInks.last().second
        }
    }
    return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
}

/** The color for each brightness, from dark to light. */
private val PosterInks = listOf(0f to rgb(24, 26, 58), 52f to rgb(126, 34, 62), 96f to rgb(224, 86, 48), 146f to rgb(250, 176, 60), 198f to rgb(255, 236, 200))

/** Makes edges clear. [amount] goes from 0 to 1. */
fun Bitmap.sharpened(amount: Float): Bitmap {
    if (amount <= 0f) return this
    val w = width
    val h = height
    val from = IntArray(w * h)
    getPixels(from, 0, w, 0, 0, w, h)
    val step = (maxOf(w, h) / 1_280).coerceAtLeast(1)
    val to = IntArray(w * h)
    for (y in 0 until h) for (x in 0 until w) {
        val i = y * w + x
        val a = from[y * w + (x - step).coerceAtLeast(0)]
        val b = from[y * w + (x + step).coerceAtMost(w - 1)]
        val c = from[(y - step).coerceAtLeast(0) * w + x]
        val d = from[(y + step).coerceAtMost(h - 1) * w + x]
        val detail = luma(from[i]) - (luma(a) + luma(b) + luma(c) + luma(d)) / 4f
        // Very small differences are noise. Do not make them stronger.
        val add = if (abs(detail) < 3f) 0 else (detail * amount * 1.4f).toInt().coerceIn(-40, 40)
        to[i] = rgb(from[i].red + add, from[i].green + add, from[i].blue + add)
    }
    return Bitmap.createBitmap(to, w, h, Bitmap.Config.ARGB_8888)
}

/** The one-tap correction. It uses the full range from dark to light, and it removes a strong color of the lamp. */
fun autoEdits(photo: Bitmap): Edits {
    val small = Bitmap.createScaledBitmap(photo, 96, (96 * photo.height / photo.width).coerceIn(1, 256), true)
    val pixels = IntArray(small.width * small.height)
    small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
    val light = pixels.map { luma(it) }.sorted()
    val dark = light[light.size * 2 / 100]
    val bright = light[light.size * 98 / 100]
    val range = (bright - dark).coerceAtLeast(1f)
    // The matrix has the scale 1 + contrast / 2, around the middle.
    val contrast = ((215f / range - 1f) * 2f * 0.6f).coerceIn(-0.1f, 0.4f)
    val middle = 128f + ((dark + bright) / 2f - 128f) * (1f + contrast * 0.5f)
    val brightness = ((128f - middle) / 80f * 0.6f).coerceIn(-0.3f, 0.4f)
    val red = pixels.sumOf { it.red } / pixels.size.toFloat()
    val blue = pixels.sumOf { it.blue } / pixels.size.toFloat()
    val cast = (red - blue) / (red + blue + 1f)
    // Warm wood and skin are also red, so only a strong color is a fault.
    val warmth = if (abs(cast) > 0.22f) (-(cast - 0.22f * if (cast > 0) 1 else -1) * 1.5f).coerceIn(-0.3f, 0.3f) else 0f
    // Adaptive saturation: boost flat/hazy photos gently, leave already-vivid photos natural.
    val avgSat = pixels.sumOf { c ->
        val hi = maxOf(c.red, c.green, c.blue)
        val lo = minOf(c.red, c.green, c.blue)
        if (hi == 0) 0.0 else (hi - lo).toDouble() / hi
    } / pixels.size
    val color = when {
        avgSat < 0.22 -> ((0.28 - avgSat) * 0.6).toFloat().coerceIn(0.05f, 0.14f)
        avgSat > 0.48 -> -0.05f
        else -> 0f
    }
    return Edits(brightness = brightness, contrast = contrast, warmth = warmth, color = color)
}
