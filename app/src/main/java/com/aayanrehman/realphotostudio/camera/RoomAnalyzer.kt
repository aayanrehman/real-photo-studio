package com.aayanrehman.realphotostudio.camera

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageProxy
import com.aayanrehman.realphotostudio.director.RoomLook
import com.aayanrehman.realphotostudio.director.Thing
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabel
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import kotlin.math.log2

/** Finds the things in a picture. The model is in the app, so no picture leaves the phone. */
class ThingFinder : AutoCloseable {
    private val labeler = ImageLabeling.getClient(ImageLabelerOptions.Builder().setConfidenceThreshold(0.6f).build())
    fun find(input: InputImage): Task<List<ImageLabel>> = labeler.process(input)
    override fun close() = labeler.close()
}

/** Advice-changing objects need higher confidence than general background labels. */
private val STRICT_THINGS = setOf(Thing.CHAIR, Thing.COUCH, Thing.STAIRS, Thing.BRICKS, Thing.MONUMENT)

internal fun List<ImageLabel>.toThings(): Set<Thing> = mapNotNull { label ->
    val thing = Thing.of(label.text) ?: return@mapNotNull null
    val needed = if (thing in STRICT_THINGS) 0.75f else 0.6f
    thing.takeIf { label.confidence >= needed }
}.toSet()

/** Reads the place while the user turns: light, colors, edges and things. */
class RoomAnalyzer(private val ev: () -> Float?, private val onLook: (RoomLook) -> Unit) : FrameReader {
    private val finder = ThingFinder()
    private var frame = 0

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(proxy: ImageProxy) {
        val image = proxy.image ?: return proxy.close()
        val rotation = proxy.imageInfo.rotationDegrees
        // The things need more time than the light. The user turns slowly, so one of four frames is enough.
        val task = if (frame++ % 4 == 0) finder.find(InputImage.fromMediaImage(image, rotation)) else Tasks.forResult(emptyList())
        task.addOnCompleteListener {
            proxy.use { onLook(it.look(rotation, if (task.isSuccessful) task.result.toThings() else emptySet())) }
        }
    }

    private fun ImageProxy.look(rotation: Int, things: Set<Thing>): RoomLook {
        val y = planes[0]
        val grid = LumaGrid.from(y.buffer, width, height, y.rowStride, rotation)
        fun color(index: Int) = planes[index].let { meanLuma(it.buffer, width / 2, height / 2, it.rowStride, Region.FULL, it.pixelStride) }
        val mean = grid.mean()
        // Without a light value from the camera, only the brightness of the picture remains. It is a weak measure.
        return RoomLook((ev() ?: 7f) + log2(maxOf(mean, 4f) / 118f), grid.blown(Region.FULL), grid.edges(Region.FULL), mean, color(1), color(2), things)
    }

    override fun close() = finder.close()
}
