package com.aayanrehman.realphotostudio.camera

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.aayanrehman.realphotostudio.director.FaceReading
import com.aayanrehman.realphotostudio.director.FrameReading
import com.aayanrehman.realphotostudio.director.LightReading
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions

/** Reads faces and light from each preview frame. All work stays on the phone. */
class FrameAnalyzer(private val onReading: (FrameReading) -> Unit) : ImageAnalysis.Analyzer, AutoCloseable {
    private val detector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .setMinFaceSize(0.08f)
            .build(),
    )

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(proxy: ImageProxy) {
        val image = proxy.image ?: return proxy.close()
        val rotation = proxy.imageInfo.rotationDegrees
        val sideways = rotation == 90 || rotation == 270
        val width = if (sideways) proxy.height else proxy.width
        val height = if (sideways) proxy.width else proxy.height

        // The listeners run on the main thread. The frame stays open until they finish.
        detector.process(InputImage.fromMediaImage(image, rotation))
            .addOnSuccessListener { faces -> onReading(read(proxy, faces, width, height, rotation)) }
            .addOnCompleteListener { proxy.close() }
    }

    private fun read(proxy: ImageProxy, faces: List<Face>, width: Int, height: Int, rotation: Int): FrameReading {
        val plane = proxy.planes[0]
        fun luma(region: Region) =
            meanLuma(plane.buffer, proxy.width, proxy.height, plane.rowStride, region.toBuffer(rotation))

        val faceLight = faces.singleOrNull()?.boundingBox?.let {
            luma(
                Region(
                    it.left.toFloat() / width,
                    it.top.toFloat() / height,
                    it.right.toFloat() / width,
                    it.bottom.toFloat() / height,
                ),
            )
        }
        return FrameReading(
            faces = faces.map { it.toReading(width, height) },
            light = LightReading(frame = luma(Region.FULL), face = faceLight),
        )
    }

    private fun Face.toReading(width: Int, height: Int): FaceReading {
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
        )
    }

    override fun close() = detector.close()
}
