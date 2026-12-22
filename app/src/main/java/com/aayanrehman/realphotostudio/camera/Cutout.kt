package com.aayanrehman.realphotostudio.camera

import android.graphics.Bitmap
import com.aayanrehman.realphotostudio.shoot.Mask
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Finds the people in a photo. The model is in the app, so this works without the internet.
 * When there are no people, it looks for an animal or an object. Google Play installs that model one time.
 * Returns null when it finds nothing.
 */
suspend fun findMask(context: Context, photo: Bitmap): Mask? {
    val scale = minOf(1f, MASK_SIDE.toFloat() / maxOf(photo.width, photo.height))
    val small = withContext(Dispatchers.Default) {
        Bitmap.createScaledBitmap(photo, (photo.width * scale).toInt().coerceAtLeast(1), (photo.height * scale).toInt().coerceAtLeast(1), true)
            .let { if (it.config == Bitmap.Config.ARGB_8888) it else it.copy(Bitmap.Config.ARGB_8888, false) }
    }
    val image = InputImage.fromBitmap(small, 0)
    val people = Segmentation.getClient(SelfieSegmenterOptions.Builder().setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE).build()).use { it.process(image).result() }
    val mask = withContext(Dispatchers.Default) {
        val values = FloatArray(people.width * people.height)
        people.buffer.apply { rewind() }.asFloatBuffer().get(values)
        Mask(people.width, people.height, values)
    }
    if (mask.share() >= SMALLEST) return mask
    return try {
        SubjectSegmentation.getClient(SubjectSegmenterOptions.Builder().enableForegroundConfidenceMask().build()).use { client ->
            ModuleInstall.getClient(context).installModules(ModuleInstallRequest.newBuilder().addApi(client).build()).result()
            val found = client.process(image).result().foregroundConfidenceMask ?: return null
            val values = FloatArray(small.width * small.height)
            found.rewind()
            found.get(values)
            Mask(small.width, small.height, values).takeIf { it.share() >= SMALLEST }
        }
    } catch (_: MlKitException) {
        null // The model is not on this phone yet, or this phone has no Google Play.
    } catch (_: com.google.android.gms.common.api.ApiException) {
        null
    }
}

private const val MASK_SIDE = 1_024
private const val SMALLEST = 0.015f
