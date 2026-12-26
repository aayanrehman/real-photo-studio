package com.aayanrehman.realphotostudio.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import com.aayanrehman.realphotostudio.director.BodyReading
import com.aayanrehman.realphotostudio.director.FaceReading
import com.aayanrehman.realphotostudio.director.FrameReading
import com.aayanrehman.realphotostudio.director.LightReading
import com.aayanrehman.realphotostudio.director.people
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** What the app must copy from a picture. */
/** [solid] is true when the outline has the 3D shape inside. Without the depth model it has only the edge. */
class NewPose(val faces: List<FaceReading>, val body: BodyReading?, val picture: Bitmap, val outline: Bitmap, val solid: Boolean)

/**
 * Reads the pose in [source]: the faces, the arms and the shape of the people. The picture stays on the phone.
 * Returns null when there is no clear face or no person.
 */
suspend fun readPose(context: Context, source: File, onDownload: (Float) -> Unit = {}): NewPose? {
    val photo = withContext(Dispatchers.IO) { loadSmall(source) }
    val found = findFaces(photo).map { it.toReading(photo.width, photo.height) }
    val people = FrameReading(found, LightReading(0f, null)).people().ifEmpty { return null }
    val mask = findMask(context, photo) ?: return null
    val frame = withContext(Dispatchers.Default) {
        val rows = mask.rows() ?: return@withContext null
        val middle = (people.minOf { it.centerX - it.width / 2 } + people.maxOf { it.centerX + it.width / 2 }) / 2
        poseFrame(photo.width, photo.height, middle * photo.width, rows.start * photo.height, rows.endInclusive * photo.height)
    } ?: return null
    val framed = withContext(Dispatchers.Default) { photo.inside(frame) }
    // The detectors read the picture again in its new frame. So all positions are those of the camera picture.
    val faces = FrameReading(findFaces(framed).map { it.toReading(framed.width, framed.height) }, LightReading(0f, null)).people().ifEmpty { return null }
    val body = if (faces.size > 1) null else PoseDetection.getClient(PoseDetectorOptions.Builder().setDetectorMode(PoseDetectorOptions.SINGLE_IMAGE_MODE).build())
        .use { it.process(InputImage.fromBitmap(framed, 0)).result() }.toReading(framed.width, framed.height)
    val depth = findDepth(context, framed, onDownload)
    return withContext(Dispatchers.Default) {
        val shape = mask.inside(frame, photo.width, photo.height, OUTLINE_WIDTH, OUTLINE_HEIGHT)
        val outline = drawOutline(shape, framed.brightness(OUTLINE_WIDTH, OUTLINE_HEIGHT), OUTLINE_WIDTH, OUTLINE_HEIGHT, faces, depth?.stretched(OUTLINE_WIDTH, OUTLINE_HEIGHT))
        NewPose(faces, body, photo.shown(frame), Bitmap.createBitmap(outline, OUTLINE_WIDTH, OUTLINE_HEIGHT, Bitmap.Config.ARGB_8888), depth != null)
    }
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
