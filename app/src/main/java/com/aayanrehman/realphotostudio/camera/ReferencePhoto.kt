package com.aayanrehman.realphotostudio.camera

import android.content.Context
import android.net.Uri
import com.aayanrehman.realphotostudio.director.FaceReading
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Copies the picture that the user selected to [output], and finds the main face.
 * Returns null when there is no face. The picture stays on the phone.
 */
suspend fun readReference(context: Context, uri: Uri, output: File): FaceReading? {
    val image = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open the picture")
        input.use { source -> output.outputStream().use { source.copyTo(it) } }
        InputImage.fromFilePath(context, Uri.fromFile(output))
    }
    val sideways = image.rotationDegrees % 180 != 0
    val width = if (sideways) image.height else image.width
    val height = if (sideways) image.width else image.height

    val detector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .build(),
    )
    return detector.use {
        suspendCancellableCoroutine { next ->
            it.process(image)
                .addOnSuccessListener { faces ->
                    next.resume(faces.maxByOrNull { face -> face.boundingBox.height() }?.toReading(width, height))
                }
                .addOnFailureListener(next::resumeWithException)
        }
    }
}
