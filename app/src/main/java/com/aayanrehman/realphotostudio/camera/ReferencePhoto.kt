package com.aayanrehman.realphotostudio.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import com.aayanrehman.realphotostudio.director.BodyReading
import com.aayanrehman.realphotostudio.director.FaceReading
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** What the app must copy from a picture. */
data class Reference(val face: FaceReading, val body: BodyReading?, val lightSide: Float)

/**
 * Copies the picture that the user selected to [output], and reads the face, the pose and the light.
 * Returns null when there is no face. The picture stays on the phone.
 */
suspend fun readReference(context: Context, uri: Uri, output: File): Reference? {
    val photo = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open the picture")
        input.use { source -> output.outputStream().use { source.copyTo(it) } }
        loadSmall(output)
    }
    val face = findFace(photo) ?: return null
    val body = PoseDetection.getClient(PoseDetectorOptions.Builder().setDetectorMode(PoseDetectorOptions.SINGLE_IMAGE_MODE).build())
        .use { it.process(InputImage.fromBitmap(photo, 0)).result() }.toReading(photo.width, photo.height)
    val box = face.boundingBox
    val region = Region(
        box.left.toFloat() / photo.width, box.top.toFloat() / photo.height,
        box.right.toFloat() / photo.width, box.bottom.toFloat() / photo.height,
    )
    return Reference(face.toReading(photo.width, photo.height), body, LumaGrid.from(photo, 256).side(region))
}

/** An upright copy that is large enough to read a face. */
internal fun loadSmall(file: File, longSide: Int = 1_280): Bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    val scale = longSide.toFloat() / maxOf(info.size.width, info.size.height)
    if (scale < 1f) decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
}

/** The largest face in a photo. */
internal suspend fun findFace(photo: Bitmap): Face? = findFaces(photo).firstOrNull()

/** All faces, the largest first. */
internal suspend fun findFaces(photo: Bitmap): List<Face> = FaceDetection.getClient(
    FaceDetectorOptions.Builder()
        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
        .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
        .build(),
).use { it.process(InputImage.fromBitmap(photo, 0)).result() }.sortedByDescending { it.boundingBox.height() }

internal suspend fun <T> Task<T>.result(): T = suspendCancellableCoroutine { next ->
    addOnSuccessListener { next.resume(it) }
    addOnFailureListener(next::resumeWithException)
}
