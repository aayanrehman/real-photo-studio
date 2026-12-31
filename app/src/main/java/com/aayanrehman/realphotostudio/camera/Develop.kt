package com.aayanrehman.realphotostudio.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.exifinterface.media.ExifInterface
import com.aayanrehman.realphotostudio.director.Language
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.stream.IntStream
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val FINE = 4096
private val TO_LIGHT = FloatArray(256) { (it / 255.0).pow(2.2).toFloat() }
/** From light back to a value of the picture. The table uses the root, because the dark parts need more steps. */
private val TO_VALUE = FloatArray(FINE + 2) { (it.toDouble() / FINE).pow(2 / 2.2).toFloat() }
private const val STRIP = 64

private fun soft(a: Float, b: Float, x: Float): Float {
    val t = ((x - a) / (b - a)).coerceIn(0f, 1f)
    return t * t * (3 - 2 * t)
}

private fun toValue(light: Float): Float {
    val at = sqrt(light.coerceIn(0f, 1f)) * FINE
    val i = at.toInt()
    return TO_VALUE[i] + (TO_VALUE[i + 1] - TO_VALUE[i]) * (at - i)
}

/**
 * Gives the light to all points of a photo, in its place. It is the same work as [Tone], with tables, because a photo has 12 million points.
 * [turn] is the clockwise rotation, in degrees, that makes the photo upright. [faces] are places in the upright photo.
 */
internal fun Bitmap.develop(look: Grade, faces: List<FaceSpot>, turn: Int = 0) {
    val width = width
    val height = height
    val lying = turn == 90 || turn == 270
    val across = if (lying) height.toDouble() / width else width.toDouble() / height
    val people = faces.take(4)
    // The light of a face is one part for the column times one part for the row.
    val columns = people.map { face -> FloatArray(width) { x ->
        val at = (x + 0.5) / width
        when (turn) { 90 -> nearY(at, face); 270 -> nearY(1 - at, face); 180 -> nearX(1 - at, face, across); else -> nearX(at, face, across) }.toFloat()
    } }
    val rows = people.map { face -> FloatArray(height) { y ->
        val at = (y + 0.5) / height
        when (turn) { 90 -> nearX(1 - at, face, across); 270 -> nearX(at, face, across); 180 -> nearY(1 - at, face); else -> nearY(at, face) }.toFloat()
    } }
    val ev = look[Part.EV].toFloat()
    val face = if (people.isEmpty()) 0f else look[Part.FACE].toFloat()
    val shadows = look[Part.SHADOWS].toFloat() * 0.6f
    val highlights = look[Part.HIGHLIGHTS].toFloat() * 0.12f
    val warmth = look[Part.WARMTH].toFloat()
    val red = 1 + 0.16f * warmth
    val green = 1 + 0.02f * warmth
    val blue = 1 - 0.16f * warmth
    val depth = look[Part.DEPTH].toFloat() * 0.5f
    val color = 1 + look[Part.COLOR].toFloat() * 0.6f

    IntStream.range(0, (height + STRIP - 1) / STRIP).parallel().forEach { strip ->
        val from = strip * STRIP
        val count = minOf(STRIP, height - from)
        val points = IntArray(width * count)
        getPixels(points, 0, width, 0, from, width, count)
        var push = Float.NaN
        var gain = 1f
        var much = 0f
        var end = 1f
        for (i in points.indices) {
            val c = points[i]
            val x = i % width
            val y = from + i / width
            val r0 = c shr 16 and 255
            val g0 = c shr 8 and 255
            val b0 = c and 255
            var now = ev
            if (face > 0f) {
                var close = 0f
                for (p in people.indices) close = maxOf(close, columns[p][x] * rows[p][y])
                if (close > 0.002f) now += face * close * (1 - 0.75f * soft(0.72f, 0.98f, (r0 * 0.299f + g0 * 0.587f + b0 * 0.114f) / 255))
            }
            if (now != push) {
                push = now
                gain = exp(push * 0.6931472f)
                much = (push * 3).coerceIn(0f, 1f)
                end = 1 - exp(-(maxOf(gain, 1f) - 0.62f) / 0.38f)
            }
            fun tone(value: Int): Float {
                val light = TO_LIGHT[value] * gain
                return toValue(if (light < 0.62f || much == 0f) light else light + (0.62f + 0.38f * (1 - exp(-(light - 0.62f) / 0.38f)) / end - light) * much)
            }
            var r = tone(r0)
            var g = tone(g0)
            var b = tone(b0)
            var l = r * 0.299f + g * 0.587f + b * 0.114f
            val dark = 1 - l
            val k = (l + shadows * l * dark * dark * dark + if (highlights == 0f) 0f else highlights * soft(0.5f, 0.8f, l) * (1 - soft(0.85f, 1f, l))) / maxOf(l, 0.001f)
            r = (r * k * red).coerceIn(0f, 1f); g = (g * k * green).coerceIn(0f, 1f); b = (b * k * blue).coerceIn(0f, 1f)
            r += (r * r * (3 - 2 * r) - r) * depth; g += (g * g * (3 - 2 * g) - g) * depth; b += (b * b * (3 - 2 * b) - b) * depth
            l = r * 0.299f + g * 0.587f + b * 0.114f
            fun out(value: Float) = ((l + (value - l) * color) * 255 + 0.5f).toInt().coerceIn(0, 255)
            points[i] = 0xFF000000.toInt() or (out(r) shl 16) or (out(g) shl 8) or out(b)
        }
        setPixels(points, 0, width, 0, from, width, count)
    }
}

/** A small copy of an upright photo, for the measurement. */
internal fun Bitmap.toPixels(): Pixels {
    val wide = (480 * width / height).coerceAtLeast(60)
    val small = Bitmap.createScaledBitmap(this, wide, 480, true)
    val colors = IntArray(wide * 480)
    small.getPixels(colors, 0, wide, 0, 0, wide, 480)
    return Pixels(wide, 480, colors)
}

/** The start of the note that the app writes in the photo file, so that nobody has to guess what the app changed. */
internal const val LIGHT_NOTE = "Light set by the app: "

/** The settings as words, for example "Exposure +1.3". */
fun Grade.words(name: (Part) -> String): List<String> = changed.map { part ->
    val value = this[part]
    val number = if (part == Part.EV || part == Part.FACE) String.format(Locale.US, "%.1f", kotlin.math.abs(value)) else "${(kotlin.math.abs(value) * 100).roundToInt()}"
    "${name(part)} ${if (value > 0) "+" else "−"}$number"
}

/** Gives the light to the photo in this file. The facts in the file stay. Without enough memory the photo stays as the camera took it: then the answer is false. */
internal fun File.develop(look: Grade, faces: List<FaceSpot>, quality: Int): Boolean {
    if (look.plain) return false
    val taken = readBytes()
    val old = ExifInterface(taken.inputStream())
    val next = File(parentFile, "$name.light")
    var photo: Bitmap? = null
    try {
        photo = BitmapFactory.decodeByteArray(taken, 0, taken.size, BitmapFactory.Options().apply { inMutable = true }) ?: throw IOException("Cannot read the photo")
        // A mirrored file is very rare. Its faces are on the other side, so it gets only the light for the whole picture.
        photo.develop(look, if (old.isFlipped) emptyList() else faces, old.rotationDegrees)
        if (!next.outputStream().use { photo.compress(Bitmap.CompressFormat.JPEG, quality, it) }) throw IOException("Cannot write the photo")
        ExifInterface(next).apply {
            for (fact in FACTS + ExifInterface.TAG_ORIENTATION) old.getAttribute(fact)?.let { setAttribute(fact, it) }
            setAttribute(ExifInterface.TAG_USER_COMMENT, LIGHT_NOTE + look.words { it.title.of(Language.ENGLISH) }.joinToString().replace('−', '-'))
            saveAttributes()
        }
        writeBytes(next.readBytes())
        return true
    } catch (_: OutOfMemoryError) {
        return false
    } finally {
        photo?.recycle()
        next.delete()
    }
}
