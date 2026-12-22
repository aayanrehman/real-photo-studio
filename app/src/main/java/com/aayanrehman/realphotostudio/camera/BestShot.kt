package com.aayanrehman.realphotostudio.camera

import android.graphics.Bitmap
import com.aayanrehman.realphotostudio.director.FaceReading
import com.google.mlkit.common.MlKitException
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What matters when the app compares photos of the same moment. */
data class ShotCheck(val face: FaceReading?, val sharpness: Double, /** The other people in a group. */ val others: List<FaceReading> = emptyList())

/** The index of the best photo: open eyes first, then the smile, then sharpness. */
fun bestShot(checks: List<ShotCheck>, wantsSmile: Boolean): Int {
    val sharpest = checks.maxOfOrNull { it.sharpness }?.takeIf { it > 0 } ?: 1.0
    fun score(check: ShotCheck): Double {
        val face = check.face ?: return check.sharpness / sharpest - 10
        // Eyes above 0.8 are open. A larger value does not make a better photo.
        // In a group, one person with closed eyes spoils the photo.
        val all = check.others + face
        val eyes = all.minOf { (it.eyesOpen ?: 0.5f).coerceAtMost(0.8f) } * 4.0
        val smile = if (wantsSmile) all.map { it.smile ?: 0f }.average() else 0.0
        return eyes + smile + check.sharpness / sharpest * 1.5
    }
    return checks.indices.maxByOrNull { score(checks[it]) } ?: 0
}

suspend fun pickBest(files: List<File>, wantsSmile: Boolean): Int = try {
    bestShot(
        files.map { file ->
            val photo = withContext(Dispatchers.IO) { loadSmall(file) }
            val faces = findFaces(photo)
            val face = faces.firstOrNull()
            val people = faces.map { it.toReading(photo.width, photo.height) }.filter { it.height >= 0.4f * faces[0].boundingBox.height() / photo.height }
            withContext(Dispatchers.Default) { ShotCheck(people.firstOrNull(), sharpness(photo, face?.boundingBox), people.drop(1)) }
        },
        wantsSmile,
    )
} catch (_: MlKitException) {
    0
} catch (_: IOException) {
    0
}

/** Measures the face only. A sharp wall behind a blurred face is not a good photo. */
private fun sharpness(photo: Bitmap, box: android.graphics.Rect?): Double {
    val size = minOf(photo.width, photo.height, 256)
    val x = ((box?.centerX() ?: (photo.width / 2)) - size / 2).coerceIn(0, photo.width - size)
    val y = ((box?.centerY() ?: (photo.height / 2)) - size / 2).coerceIn(0, photo.height - size)
    return photo.patch(x, y, size).sharpness()
}
