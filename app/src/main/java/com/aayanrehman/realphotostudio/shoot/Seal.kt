package com.aayanrehman.realphotostudio.shoot

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * The seal of a photo that this camera took and signed. The iPhone version draws the same seal in docs/iphone/js/seal.js.
 */

private const val WORDS = "REAL PHOTO  •  NOT AI  •  "
private const val LONG_SIDE = 4_096

/** The size of the seal and its distance from the edges, as parts of the shorter side of the photo. */
const val SEAL_SIZE = 0.27f
const val SEAL_EDGE = 0.045f

/** Each kept photo counts. A round number gets a larger party. */
fun isRound(count: Int) = count == 1 || count == 10 || (count > 0 && count % 25 == 0)

/** The gold edge with the words. On the screen it turns slowly. */
fun Canvas.drawSealRing(x: Float, y: Float, r: Float, font: Typeface) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.shader = LinearGradient(
        x - r, y - r, x + r, y + r,
        intArrayOf(0xFFFFE7B0.toInt(), 0xFFFFB938.toInt(), 0xFFF29A1F.toInt(), 0xFFFFD27A.toInt(), 0xFFE98A12.toInt()),
        floatArrayOf(0f, 0.35f, 0.6f, 0.8f, 1f), Shader.TileMode.CLAMP,
    )
    val edge = Path()
    for (step in 0..360) {
        val way = step * PI / 180
        val far = r * (0.965f + 0.035f * cos(way * 28).toFloat())
        val px = x + cos(way).toFloat() * far
        val py = y + sin(way).toFloat() * far
        if (step == 0) edge.moveTo(px, py) else edge.lineTo(px, py)
    }
    edge.close()
    drawPath(edge, paint)

    val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF1B1408.toInt()
        typeface = font
        textSize = r * 0.205f
        textAlign = Paint.Align.CENTER
    }
    val text = WORDS + WORDS
    val wide = FloatArray(text.length)
    ink.getTextWidths(text, wide)
    val all = wide.sum()
    val middle = -(ink.ascent() + ink.descent()) / 2
    var at = 0f
    text.forEachIndexed { index, letter ->
        save()
        rotate((at + wide[index] / 2) / all * 360f, x, y)
        drawText(letter.toString(), x, y - r * 0.775f + middle, ink)
        restore()
        at += wide[index]
    }
}

/** The dark middle with the check mark and the day. */
fun Canvas.drawSealCore(x: Float, y: Float, r: Float, font: Typeface, time: Long) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.shader = RadialGradient(x - r * 0.2f, y - r * 0.25f, r * 0.8f, 0xFF3A2C12.toInt(), 0xFF120D05.toInt(), Shader.TileMode.CLAMP)
    drawCircle(x, y, r * 0.62f, paint)
    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = r * 0.02f
        color = 0xBFFFE7B0.toInt()
    }
    drawCircle(x, y, r * 0.555f, line)
    line.strokeWidth = r * 0.115f
    line.color = 0xFFFFB938.toInt()
    drawPath(Path().apply { moveTo(x - r * 0.23f, y - r * 0.1f); lineTo(x - r * 0.06f, y + r * 0.07f); lineTo(x + r * 0.25f, y - r * 0.27f) }, line)
    val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFE9BF.toInt()
        typeface = font
        textSize = r * 0.135f
        textAlign = Paint.Align.CENTER
    }
    val day = SimpleDateFormat("d MMM yyyy", Locale.UK).format(Date(time)).uppercase(Locale.UK)
    drawText(day, x, y + r * 0.31f - (ink.ascent() + ink.descent()) / 2, ink)
}

/** Puts the seal in the bottom right corner. */
fun Bitmap.putSeal(font: Typeface, time: Long) {
    val side = min(width, height)
    val r = side * SEAL_SIZE / 2
    val x = width - side * SEAL_EDGE - r
    val y = height - side * SEAL_EDGE - r
    Canvas(this).apply {
        drawCircle(x, y, r * 1.14f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(x, y + r * 0.04f, r * 1.14f, intArrayOf(0x73000000, 0x73000000, 0), floatArrayOf(0f, 0.8f, 1f), Shader.TileMode.CLAMP)
        })
        drawSealRing(x, y, r, font)
        drawSealCore(x, y, r, font, time)
    }
}

/** A copy of the photo with the seal, for other apps. The photo in the library, with its signature, does not change. */
fun sealedCopy(context: Context, photo: PhotoItem, font: Typeface): PhotoItem {
    val folder = File(context.cacheDir, "stamped").apply { mkdirs() }
    // The other app can still read the last copies.
    folder.listFiles().orEmpty().sortedByDescending { it.lastModified() }.drop(4).forEach { it.delete() }
    val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(photo.file)) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        decoder.isMutableRequired = true
        val scale = LONG_SIDE.toFloat() / max(info.size.width, info.size.height)
        if (scale < 1f) decoder.setTargetSize((info.size.width * scale).roundToInt(), (info.size.height * scale).roundToInt())
    }
    try {
        bitmap.putSeal(font, photo.takenAt)
        val copy = File(folder, photo.file.name)
        copy.outputStream().use { if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 94, it)) throw IOException("Cannot write the copy") }
        return PhotoItem(copy)
    } finally {
        bitmap.recycle()
    }
}
