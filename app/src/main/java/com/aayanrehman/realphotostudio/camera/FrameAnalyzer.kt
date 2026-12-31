package com.aayanrehman.realphotostudio.camera

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.aayanrehman.realphotostudio.director.Around
import com.aayanrehman.realphotostudio.director.BodyReading
import com.aayanrehman.realphotostudio.director.FaceReading
import com.aayanrehman.realphotostudio.director.FrameReading
import com.aayanrehman.realphotostudio.director.LightReading
import com.aayanrehman.realphotostudio.director.MainThing
import com.aayanrehman.realphotostudio.director.SceneReading
import com.aayanrehman.realphotostudio.director.Spot
import com.aayanrehman.realphotostudio.director.Thing
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.objects.DetectedObject
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import kotlin.math.sqrt

/** Reads preview frames. Close it when the camera closes. */
interface FrameReader : ImageAnalysis.Analyzer, AutoCloseable

/** Reads faces, the body, light and the background from preview frames. All work stays on the phone. */
class FrameAnalyzer(
    withBody: Boolean,
    /** The light that the camera measures now, in exposure values. */
    private val ev: () -> Float?,
    /** The shape of the photo (width divided by height, upright) when the app wants to measure its light. Null: not now. */
    private val shape: () -> Float? = { null },
    private val onReading: (FrameReading) -> Unit,
) : FrameReader {
    private val faces = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            // In a group each face is small.
            .setMinFaceSize(0.06f)
            .build(),
    )
    private val poses = if (withBody) {
        PoseDetection.getClient(PoseDetectorOptions.Builder().setDetectorMode(PoseDetectorOptions.STREAM_MODE).build())
    } else {
        null
    }
    private val finder = if (withBody) ThingFinder() else null
    private val objects = if (withBody) {
        ObjectDetection.getClient(ObjectDetectorOptions.Builder().setDetectorMode(ObjectDetectorOptions.STREAM_MODE).build())
    } else {
        null
    }
    private var main: MainThing? = null
    /** The last frame had a face. Then the app does not look for an object. */
    private var person = false
    private var frame = 0
    private var pictureAt = 0L
    private var body: BodyReading? = null
    /** The things in the last two looks. One look can miss a thing. */
    private var things: Pair<Set<Thing>, Set<Thing>> = emptySet<Thing>() to emptySet()

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(proxy: ImageProxy) {
        val image = proxy.image ?: return proxy.close()
        val rotation = proxy.imageInfo.rotationDegrees
        val sideways = rotation == 90 || rotation == 270
        val width = if (sideways) proxy.height else proxy.width
        val height = if (sideways) proxy.width else proxy.height
        val input = InputImage.fromMediaImage(image, rotation)

        val faceTask = faces.process(input)
        // A body moves slowly, and this model is the slow one. One of three frames is enough.
        val poseTask = if (person && frame % 3 == 0) poses?.process(input) else null
        // The place changes slowly. A look every two seconds is enough.
        val thingTask = if (frame % 40 == 1) finder?.find(input) else null
        val objectTask = if (!person && frame % 3 == 2) objects?.process(input) else null
        frame++
        // The listener runs on the main thread. The frame stays open until it finishes.
        Tasks.whenAllComplete(listOfNotNull(faceTask, poseTask, thingTask, objectTask)).addOnCompleteListener {
            proxy.use {
                if (poseTask?.isSuccessful == true) body = poseTask.result.toReading(width, height)
                if (thingTask?.isSuccessful == true) things = things.second to thingTask.result.toThings()
                if (objectTask?.isSuccessful == true) main = objectTask.result.map { it.toThing(width, height) }.maxByOrNull { it.width * it.height }
                if (faceTask.isSuccessful) {
                    person = faceTask.result.isNotEmpty()
                    if (person) main = null else body = null
                }
                if (faceTask.isSuccessful) onReading(read(proxy, faceTask.result, width, height, rotation))
            }
        }
    }

    private fun read(proxy: ImageProxy, found: List<Face>, width: Int, height: Int, rotation: Int): FrameReading {
        val plane = proxy.planes[0]
        val grid = LumaGrid.from(plane.buffer, proxy.width, proxy.height, plane.rowStride, rotation)
        val boxes = found.sortedByDescending { it.boundingBox.height() }.map { it.boundingBox }.map {
            Region(it.left.toFloat() / width, it.top.toFloat() / height, it.right.toFloat() / width, it.bottom.toFloat() / height)
        }
        val box = boxes.firstOrNull()
        val now = SystemClock.elapsedRealtime()
        val wanted = shape()?.takeIf { now - pictureAt >= PICTURE_MS }
        if (wanted != null) pictureAt = now
        val kept = wanted?.let { centered(width.toFloat() / height, if (width > height) 1 / it else it) } ?: Region.FULL
        return FrameReading(
            faces = found.map { it.toReading(width, height) },
            light = lightOf(grid, box, ev(), boxes).copy(color = proxy.colorStrength()),
            body = body,
            scene = sceneOf(grid, box) { a, b -> proxy.colorDifference(a.toBuffer(rotation), b.toBuffer(rotation)) },
            around = Around(things = things.first + things.second),
            main = main,
            picture = if (wanted == null) null else proxy.pixels(kept, rotation),
            kept = kept,
        )
    }

    override fun close() {
        faces.close()
        poses?.close()
        finder?.close()
        objects?.close()
    }

    private companion object {
        const val PICTURE_MS = 280L
    }
}

/** A small upright copy with color. [area] is a part of the upright frame. */
private fun ImageProxy.pixels(area: Region, rotation: Int, rows: Int = 240): Pixels? {
    if (planes.size < 3) return null
    val lying = rotation % 180 != 0
    val wide = (if (lying) height else width) * (area.right - area.left)
    val high = (if (lying) width else height) * (area.bottom - area.top)
    val columns = (rows * wide / high).toInt().coerceAtLeast(60)
    val (light, blue, red) = planes
    val colors = IntArray(columns * rows)
    for (row in 0 until rows) for (column in 0 until columns) {
        val u = area.left + (area.right - area.left) * (column + 0.5f) / columns
        val v = area.top + (area.bottom - area.top) * (row + 0.5f) / rows
        val fx = when (rotation) { 90 -> v; 180 -> 1 - u; 270 -> 1 - v; else -> u }
        val fy = when (rotation) { 90 -> 1 - u; 180 -> 1 - v; 270 -> u; else -> v }
        val x = (fx * width).toInt().coerceIn(0, width - 1)
        val y = (fy * height).toInt().coerceIn(0, height - 1)
        colors[row * columns + column] = rgb(
            light.buffer.get(y * light.rowStride + x * light.pixelStride).toInt() and 255,
            blue.buffer.get(y / 2 * blue.rowStride + x / 2 * blue.pixelStride).toInt() and 255,
            red.buffer.get(y / 2 * red.rowStride + x / 2 * red.pixelStride).toInt() and 255,
        )
    }
    return Pixels(columns, rows, colors)
}

/** The color of one point, from the parts that the camera gives, as 0xRRGGBB. */
internal fun rgb(y: Int, u: Int, v: Int): Int {
    fun part(value: Float) = (value + 0.5f).toInt().coerceIn(0, 255)
    return part(y + 1.402f * (v - 128)) shl 16 or (part(y - 0.344f * (u - 128) - 0.714f * (v - 128)) shl 8) or part(y + 1.772f * (u - 128))
}

/** The head with the hair. The rest of the picture above the chin is the background. */
private fun Region.head(): Region {
    val w = right - left
    val h = bottom - top
    return Region(left - w * 0.4f, top - h * 0.5f, right + w * 0.4f, bottom + h * 0.3f)
}

/** The head and the body below it. White clothes are not a light. */
private fun Region.person(): Region {
    val w = right - left
    return Region(left - w * 0.9f, top - (bottom - top) * 0.4f, right + w * 0.9f, 1f)
}

internal fun lightOf(grid: LumaGrid, face: Region?, ev: Float?, people: List<Region> = listOfNotNull(face)): LightReading {
    if (face == null) return LightReading(grid.mean(), null, ev, grid.blown(Region.FULL))
    return LightReading(
        frame = grid.mean(),
        face = grid.mean(face),
        ev = ev,
        blownBackground = grid.blown(Region(0f, 0f, 1f, face.bottom), face.head()),
        blownFace = grid.blown(face),
        side = grid.side(face),
        // White clothes of the other people are also not a light.
        spot = grid.brightSpot(people.map { it.person() }.reduce { a, b -> Region(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), 1f) }),
    )
}

internal fun sceneOf(grid: LumaGrid, face: Region?, difference: (Region, Region) -> Float?): SceneReading {
    if (face == null) return SceneReading(busy = grid.edges(Region.FULL))
    val w = face.right - face.left
    val h = face.bottom - face.top
    val behind = Region(0f, 0f, 1f, face.bottom)
    val clothes = Region(face.left - w * 0.4f, face.bottom + h * 0.6f, face.right + w * 0.4f, minOf(1f, face.bottom + h * 1.7f))
    val visible = clothes.bottom - clothes.top > 0.06f
    // The wall next to the head, on the side with more space.
    val wall = if (face.left > 1f - face.right) {
        Region(0f, face.top, face.left - w * 0.4f, face.bottom)
    } else {
        Region(face.right + w * 0.4f, face.top, 1f, face.bottom)
    }
    return SceneReading(
        busy = grid.edges(behind, face.head()),
        pattern = if (visible) grid.edges(clothes) else null,
        contrast = if (visible && wall.right - wall.left > 0.05f) difference(clothes, wall) else null,
    )
}

/** The mean strength of the colors: 0 is gray. Very dark and very bright points have no useful color. */
private fun ImageProxy.colorStrength(): Float? {
    if (planes.size < 3) return null
    var sum = 0f
    var count = 0
    for (row in 8 until height step height / 32) for (col in 8 until width step width / 32) {
        fun at(index: Int, part: Int) = planes[index].let { it.buffer.get(row / part * it.rowStride + col / part * it.pixelStride).toInt() and 0xFF }
        val value = colorStrength(at(0, 1), at(1, 2), at(2, 2)) ?: continue
        sum += value
        count++
    }
    return if (count < 100) null else sum / count
}

/** The strength of one color, from the parts that the camera gives. */
internal fun colorStrength(y: Int, u: Int, v: Int): Float? {
    if (y !in 31..234) return null
    val red = (y + 1.402f * (v - 128)).coerceIn(0f, 255f)
    val green = (y - 0.344f * (u - 128) - 0.714f * (v - 128)).coerceIn(0f, 255f)
    val blue = (y + 1.772f * (u - 128)).coerceIn(0f, 255f)
    val high = maxOf(red, green, blue)
    return (high - minOf(red, green, blue)) / high
}

/** The distance between the mean colors of two regions. Below 9, they look almost the same. */
private fun ImageProxy.colorDifference(a: Region, b: Region): Float {
    var sum = 0f
    planes.forEachIndexed { index, plane ->
        val part = if (index == 0) 1 else 2
        fun mean(region: Region) = meanLuma(plane.buffer, width / part, height / part, plane.rowStride, region, plane.pixelStride)
        val gap = mean(a) - mean(b)
        sum += gap * gap
    }
    return sqrt(sum)
}

/** Gives each frame to the next analyzer, so that two of them share one camera. */
class SharedAnalyzer(private vararg val parts: FrameReader) : FrameReader {
    private var turn = 0
    override fun analyze(proxy: ImageProxy) = parts[turn++ % parts.size].analyze(proxy)
    override fun close() = parts.forEach { it.close() }
}

private fun DetectedObject.toThing(width: Int, height: Int) = MainThing(
    boundingBox.exactCenterX() / width, boundingBox.exactCenterY() / height, boundingBox.width().toFloat() / width, boundingBox.height().toFloat() / height,
)

internal fun Face.toReading(width: Int, height: Int): FaceReading {
    val left = leftEyeOpenProbability
    val right = rightEyeOpenProbability
    return FaceReading(
        centerX = boundingBox.exactCenterX() / width,
        centerY = boundingBox.exactCenterY() / height,
        height = boundingBox.height().toFloat() / height,
        yaw = headEulerAngleY,
        pitch = headEulerAngleX,
        roll = headEulerAngleZ,
        smile = smilingProbability,
        eyesOpen = if (left != null && right != null) minOf(left, right) else null,
        width = boundingBox.width().toFloat() / width,
    )
}

internal fun Pose.toReading(width: Int, height: Int): BodyReading? {
    if (allPoseLandmarks.isEmpty()) return null
    // The model also guesses the parts that are out of the picture. Do not use those.
    fun spot(type: Int): Spot? = getPoseLandmark(type)
        ?.takeIf { it.inFrameLikelihood > 0.7f && it.position.x in 0f..width.toFloat() && it.position.y in 0f..height.toFloat() }
        ?.let { Spot(it.position.x / height, it.position.y / height) }
    return BodyReading(
        aspect = width.toFloat() / height,
        leftShoulder = spot(PoseLandmark.LEFT_SHOULDER), rightShoulder = spot(PoseLandmark.RIGHT_SHOULDER),
        leftElbow = spot(PoseLandmark.LEFT_ELBOW), rightElbow = spot(PoseLandmark.RIGHT_ELBOW),
        leftWrist = spot(PoseLandmark.LEFT_WRIST), rightWrist = spot(PoseLandmark.RIGHT_WRIST),
        leftHip = spot(PoseLandmark.LEFT_HIP), rightHip = spot(PoseLandmark.RIGHT_HIP),
        leftAnkle = spot(PoseLandmark.LEFT_ANKLE), rightAnkle = spot(PoseLandmark.RIGHT_ANKLE),
        leftEye = spot(PoseLandmark.LEFT_EYE), rightEye = spot(PoseLandmark.RIGHT_EYE),
    )
}
