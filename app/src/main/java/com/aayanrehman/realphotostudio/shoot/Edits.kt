package com.aayanrehman.realphotostudio.shoot

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Shapes for the crop. [ratio] is width divided by height. Null keeps the shape of the photo. */
enum class Crop(val title: Txt, val ratio: Float?) {
    ORIGINAL(Txt("Original", "पूरी"), null),
    SQUARE(Txt("Square", "चौकोर"), 1f),
    POST(Txt("4:5 post", "4:5 पोस्ट"), 4f / 5f),
    STORY(Txt("9:16 story", "9:16 स्टोरी"), 9f / 16f),
    PASSPORT(Txt("Passport", "पासपोर्ट"), 35f / 45f),
}

/** Something on top of the photo. Positions and sizes are fractions of the photo, so they fit each resolution. */
sealed interface Layer

/** Text or an emoji. [x] and [y] are the center. [size] is a fraction of the photo width. */
data class TextLayer(
    val text: String,
    val color: Int,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val size: Float = 0.1f,
    val rotation: Float = 0f,
) : Layer

data class StrokeLayer(val points: List<Pair<Float, Float>>, val color: Int, val width: Float = 0.014f) : Layer

/** A ready-made color style. */
enum class Look(val title: Txt, val brightness: Float, val contrast: Float, val warmth: Float, val color: Float) {
    REAL(Txt("Real", "असली"), 0f, 0f, 0f, 0f),
    BRIGHT(Txt("Bright", "चमक"), 0.25f, 0.1f, 0f, 0.1f),
    VIVID(Txt("Vivid", "गहरे रंग"), 0.05f, 0.25f, 0f, 0.5f),
    RICH(Txt("Rich", "निखार"), 0f, 0.08f, 0f, 0.2f),
    WARM(Txt("Warm", "गर्म"), 0.08f, 0.05f, 0.6f, 0.1f),
    COOL(Txt("Cool", "ठंडा"), 0.05f, 0.1f, -0.6f, 0f),
    FILM(Txt("Film", "फ़िल्म"), 0.18f, -0.35f, 0.3f, -0.25f),
    MONO(Txt("Mono", "ब्लैक एंड व्हाइट"), 0f, 0.25f, 0f, -1f),
}

/**
 * Light, color, crop, text, drawing, style and background. No edit changes the face or the body.
 * Each color value goes from -1 to 1. Zero means no change.
 */
data class Edits(
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val warmth: Float = 0f,
    val color: Float = 0f,
    val quarterTurns: Int = 0,
    val crop: Crop = Crop.ORIGINAL,
    val layers: List<Layer> = emptyList(),
    /** Corrects a horizon that is not level, in degrees. */
    val straighten: Float = 0f,
    val mirror: Boolean = false,
    /** Dark corners, from 0 to 1. */
    val vignette: Float = 0f,
    val sharpness: Float = 0f,
    val style: Style = Style.NONE,
    /** Null keeps the real background. */
    val backdrop: Backdrop? = null,
) {
    /** The changes that need all pixels. The others use only a color matrix, so the preview is immediate. */
    val slow: Boolean get() = backdrop != null || style != Style.NONE || sharpness > 0f

    fun with(look: Look) = copy(brightness = look.brightness, contrast = look.contrast, warmth = look.warmth, color = look.color)

    fun has(look: Look) = brightness == look.brightness && contrast == look.contrast && warmth == look.warmth && color == look.color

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
        light.preConcat(ColorMatrix().apply { setSaturation(if (color < 0f) 1f + color else 1f + color * 0.8f) })
        return light.array
    }
}

/** The text layer nearest to a point, as an index, or null when the point is not near one. */
fun List<Layer>.textAt(x: Float, y: Float): Int? = withIndex()
    .filter { it.value is TextLayer }
    .map { (index, layer) -> index to hypot((layer as TextLayer).x - x, layer.y - y) }
    .filter { it.second < 0.2f }
    .minByOrNull { it.second }?.first

/** Draws the layers. The preview and the saved photo use this same code, so they look the same. */
fun Canvas.drawLayers(layers: List<Layer>, width: Float, height: Float, font: Typeface) {
    for (layer in layers) when (layer) {
        is StrokeLayer -> {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = layer.color
                style = Paint.Style.STROKE
                strokeWidth = layer.width * width
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val path = Path()
            layer.points.forEachIndexed { index, (x, y) ->
                if (index == 0) path.moveTo(x * width, y * height) else path.lineTo(x * width, y * height)
            }
            drawPath(path, paint)
        }

        is TextLayer -> {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = layer.color
                textSize = layer.size * width
                textAlign = Paint.Align.CENTER
                typeface = font
                // The shadow keeps the text readable on a light photo.
                setShadowLayer(textSize * 0.08f, 0f, textSize * 0.03f, 0x99000000.toInt())
            }
            val lines = layer.text.lines()
            val line = paint.fontSpacing * 0.86f
            save()
            translate(layer.x * width, layer.y * height)
            rotate(layer.rotation)
            lines.forEachIndexed { index, text ->
                val middle = (index - (lines.size - 1) / 2f) * line
                drawText(text, 0f, middle - (paint.ascent() + paint.descent()) / 2, paint)
            }
            restore()
        }
    }
}

/** The largest centered part with the shape [ratio], as left, top, width and height. */
fun cropArea(width: Int, height: Int, ratio: Float?): IntArray {
    if (ratio == null) return intArrayOf(0, 0, width, height)
    val w = minOf(width, (height * ratio).toInt()).coerceAtLeast(1)
    val h = minOf(height, (width / ratio).toInt()).coerceAtLeast(1)
    return intArrayOf((width - w) / 2, (height - h) / 2, w, h)
}

/** The new background, the style and the sharpness. [mask] and [scene] are necessary only for a new background. */
fun Bitmap.repaint(edits: Edits, mask: Mask? = null, scene: (Int) -> Bitmap = { this }): Bitmap {
    val behind = edits.backdrop?.takeIf { mask != null }?.let { changeBackground(this, mask!!, it, scene) } ?: this
    return behind.sharpened(edits.sharpness).withStyle(edits.style)
}

/** How much larger a picture must be, so that a turn of [degrees] leaves no empty corners. */
fun fillScale(width: Int, height: Int, degrees: Float): Float {
    val angle = Math.toRadians(abs(degrees).toDouble())
    val long = maxOf(width, height).toFloat() / minOf(width, height)
    return (cos(angle) + long * sin(angle)).toFloat()
}

/** Dark corners. The preview and the saved photo use this same code. */
fun Canvas.drawVignette(amount: Float, width: Float, height: Float) {
    if (amount <= 0f) return
    val shade = RadialGradient(
        width / 2, height / 2, hypot(width, height) / 2,
        intArrayOf(0, 0, ((amount * 200).toInt().coerceIn(0, 255)) shl 24), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP,
    )
    drawRect(0f, 0f, width, height, Paint().apply { shader = shade })
}

/** Rotates, straightens, then crops. The colors do not change here. */
fun Bitmap.reshape(edits: Edits): Bitmap {
    val turn = Matrix().apply {
        if (edits.mirror) postScale(-1f, 1f)
        postRotate(edits.quarterTurns * 90f)
    }
    var turned = Bitmap.createBitmap(this, 0, 0, width, height, turn, true)
    if (edits.straighten != 0f) {
        val source = turned
        val scale = fillScale(source.width, source.height, edits.straighten)
        turned = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        Canvas(turned).apply {
            rotate(edits.straighten, source.width / 2f, source.height / 2f)
            scale(scale, scale, source.width / 2f, source.height / 2f)
            drawBitmap(source, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        }
    }
    val (left, top, w, h) = cropArea(turned.width, turned.height, edits.crop.ratio)
    return Bitmap.createBitmap(turned, left, top, w, h)
}

fun Bitmap.applyEdits(edits: Edits, font: Typeface = Typeface.DEFAULT_BOLD, mask: Mask? = null, scene: (Int) -> Bitmap = { this }): Bitmap {
    val shaped = repaint(edits, mask, scene).reshape(edits)
    val result = Bitmap.createBitmap(shaped.width, shaped.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(result)
    canvas.drawBitmap(shaped, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(edits.matrix()) })
    canvas.drawVignette(edits.vignette, result.width.toFloat(), result.height.toFloat())
    canvas.drawLayers(edits.layers, result.width.toFloat(), result.height.toFloat(), font)
    return result
}
