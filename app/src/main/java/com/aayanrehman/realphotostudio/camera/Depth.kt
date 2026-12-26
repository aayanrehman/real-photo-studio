package com.aayanrehman.realphotostudio.camera

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import com.aayanrehman.realphotostudio.shoot.Mask
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.FloatBuffer
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/*
 * The 3D shape of the people in a picture. Depth Anything V2 Small (Apache-2.0) measures how near each point is.
 * The phone downloads the model one time, when the user adds the first pose. No picture leaves the phone.
 */

/** A fixed version of the file. The app checks its fingerprint before it uses it. */
private const val MODEL_URL = "https://huggingface.co/onnx-community/depth-anything-v2-small/resolve/4472b7362082ad9968fee890ca0f1e5aca36b93d/onnx/model_quantized.onnx"
private const val MODEL_HASH = "fcf51f1b230362b28690bb9d1809bf0431f29cad20534e3f589bd7285547f20d"
private const val MODEL_SIZE = 27_258_801L

/** The model needs sides that are multiples of 14. This is 3:4, the same as the camera picture. */
private const val DEPTH_WIDE = 392
private const val DEPTH_HIGH = 518

private val oneAtATime = Mutex()

private fun modelFile(context: Context) = File(context.noBackupFilesDir, "depth-v2-small.onnx")

/** Downloads the model when it is not on the phone yet. [onProgress] gets 0 to 1. Returns null without the internet. */
private suspend fun depthModel(context: Context, onProgress: (Float) -> Unit): File? = withContext(Dispatchers.IO) {
    val file = modelFile(context)
    if (file.length() == MODEL_SIZE) return@withContext file
    val part = File(file.path + ".part")
    try {
        val hash = MessageDigest.getInstance("SHA-256")
        val link = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply { connectTimeout = 10_000; readTimeout = 15_000 }
        try {
            link.inputStream.use { from ->
                part.outputStream().use { to ->
                    val bytes = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        ensureActive()
                        val count = from.read(bytes)
                        if (count < 0) break
                        hash.update(bytes, 0, count)
                        to.write(bytes, 0, count)
                        done += count
                        onProgress((done.toFloat() / MODEL_SIZE).coerceAtMost(1f))
                    }
                }
            }
        } finally {
            link.disconnect()
        }
        if (hash.digest().joinToString("") { "%02x".format(it) } != MODEL_HASH) throw IOException("The model file is not correct")
        file.takeIf { part.renameTo(it) }
    } catch (error: IOException) {
        Log.w("Depth", "No depth model", error)
        null
    } finally {
        part.delete()
    }
}

/** How near each point of a 3:4 [picture] is. A larger number is nearer. Null when the model is not on this phone. */
suspend fun findDepth(context: Context, picture: Bitmap, onProgress: (Float) -> Unit = {}): Mask? = oneAtATime.withLock {
    val model = depthModel(context, onProgress) ?: return@withLock null
    withContext(Dispatchers.Default) {
        val small = Bitmap.createScaledBitmap(picture, DEPTH_WIDE, DEPTH_HIGH, true)
        val pixels = IntArray(DEPTH_WIDE * DEPTH_HIGH).also { small.getPixels(it, 0, DEPTH_WIDE, 0, 0, DEPTH_WIDE, DEPTH_HIGH) }
        val count = pixels.size
        // The usual color balance of ImageNet models.
        val input = FloatArray(count * 3)
        for (i in pixels.indices) {
            input[i] = (Color.red(pixels[i]) / 255f - 0.485f) / 0.229f
            input[count + i] = (Color.green(pixels[i]) / 255f - 0.456f) / 0.224f
            input[2 * count + i] = (Color.blue(pixels[i]) / 255f - 0.406f) / 0.225f
        }
        try {
            val start = System.currentTimeMillis()
            val engine = OrtEnvironment.getEnvironment()
            OrtSession.SessionOptions().use { options ->
                options.setIntraOpNumThreads(4)
                engine.createSession(model.path, options).use { session ->
                    OnnxTensor.createTensor(engine, FloatBuffer.wrap(input), longArrayOf(1, 3, DEPTH_HIGH.toLong(), DEPTH_WIDE.toLong())).use { tensor ->
                        session.run(mapOf(session.inputNames.first() to tensor)).use { result ->
                            val found = result[0] as OnnxTensor
                            val shape = found.info.shape
                            val values = FloatArray(found.floatBuffer.remaining()).also { found.floatBuffer.get(it) }
                            Log.i("Depth", "3D shape in ${System.currentTimeMillis() - start} ms")
                            Mask(shape[shape.size - 1].toInt(), shape[shape.size - 2].toInt(), values)
                        }
                    }
                }
            }
        } catch (error: OrtException) {
            Log.w("Depth", "The depth model did not run", error)
            null
        }
    }
}
