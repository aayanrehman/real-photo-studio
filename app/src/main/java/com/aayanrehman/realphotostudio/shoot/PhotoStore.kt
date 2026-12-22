package com.aayanrehman.realphotostudio.shoot

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.IOException

/** Keeps the photos in private app storage. The user decides when to export them. */
class PhotoStore(private val context: Context) {
    private val folder = File(context.filesDir, "shoot").apply { mkdirs() }

    /** The camera writes here. The photo joins the set only when the user keeps it. */
    fun draft(shotId: String) = File(folder, "$shotId.draft.jpg")

    fun kept(shotId: String): File? = File(folder, "$shotId.jpg").takeIf { it.exists() }

    fun keep(shotId: String): File {
        val target = File(folder, "$shotId.jpg")
        draft(shotId).copyTo(target, overwrite = true)
        draft(shotId).delete()
        return target
    }

    fun discardDraft(shotId: String) {
        draft(shotId).delete()
    }

    /** True when this Android version can export without a storage permission. */
    val canExport: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    /** Copies a photo to the phone gallery. Call this off the main thread. */
    fun export(photo: File) {
        check(canExport)
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "RealPhotoStudio-${photo.nameWithoutExtension}-${photo.lastModified()}.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Real Photo Studio")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("The gallery did not accept the photo")
        try {
            val output = resolver.openOutputStream(uri) ?: throw IOException("Cannot write to the gallery")
            output.use { out -> photo.inputStream().use { it.copyTo(out) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        } catch (e: IOException) {
            resolver.delete(uri, null, null)
            throw e
        }
    }
}
