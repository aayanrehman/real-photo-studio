package com.aayanrehman.realphotostudio.shoot

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.io.IOException

/** A photo or a video in the app. The file name holds the time and the shot: `1766400000000-portrait.jpg`. */
data class PhotoItem(val file: File) {
    val shotId: String get() = file.nameWithoutExtension.substringAfter('-', "")
    val takenAt: Long get() = file.name.substringBefore('-').toLongOrNull() ?: file.lastModified()
    val isVideo: Boolean get() = file.extension == "mp4"
    val mimeType: String get() = if (isVideo) "video/mp4" else "image/jpeg"
}

/** Keeps the photos and videos in private app storage. */
class PhotoStore(private val context: Context) {
    private val folder = File(context.filesDir, "photos").apply { mkdirs() }

    /** The camera writes here. The photo joins the library only when the user keeps it. */
    val draft = File(context.cacheDir, "draft.jpg")

    /** Newest first. Compose screens update when this changes. */
    var photos by mutableStateOf(emptyList<PhotoItem>())
        private set

    init {
        moveOldPhotos()
        reload()
    }

    fun reload() {
        photos = folder.listFiles { file -> file.extension == "jpg" || file.extension == "mp4" }.orEmpty().map(::PhotoItem).sortedByDescending { it.takenAt }
    }

    /** The first builds kept one file for each shot in a different folder. */
    private fun moveOldPhotos() {
        val old = File(context.filesDir, "shoot").listFiles().orEmpty()
        old.filter { it.extension == "jpg" && !it.name.endsWith(".draft.jpg") }
            .forEach { it.renameTo(newFile(it.nameWithoutExtension, "jpg", it.lastModified())) }
    }

    private fun newFile(shotId: String, type: String, time: Long = System.currentTimeMillis()): File {
        var stamp = time
        while (File(folder, "$stamp-$shotId.$type").exists()) stamp++
        return File(folder, "$stamp-$shotId.$type")
    }

    /** The newest photo of a shot, or null when the user has none. */
    fun latest(shotId: String): PhotoItem? = photos.firstOrNull { it.shotId == shotId }

    fun keepDraft(shotId: String): PhotoItem = keep(draft, shotId)

    /** Moves a new file into the library. */
    fun keep(file: File, shotId: String): PhotoItem {
        val target = newFile(shotId, file.extension)
        // Both folders are on the same disk, so this is usually immediate.
        if (!file.renameTo(target)) {
            file.copyTo(target)
            file.delete()
        }
        reload()
        return PhotoItem(target)
    }

    /** Saves an edit as a new photo. The original does not change. */
    fun saveEdit(original: PhotoItem, bitmap: Bitmap): PhotoItem {
        val target = newFile(original.shotId, "jpg")
        target.outputStream().use {
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)) throw IOException("Cannot write the photo")
        }
        return PhotoItem(target)
    }

    fun delete(photo: PhotoItem) {
        photo.file.delete()
        reload()
    }

    /** True when this Android version can export without a storage permission. */
    val canExport: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    /** Copies a photo or a video to the phone gallery. Call this off the main thread. */
    fun export(photo: PhotoItem) {
        check(canExport)
        val resolver = context.contentResolver
        val place = if (photo.isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
        val collection = if (photo.isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "RealPhotoStudio-${photo.file.name}")
            put(MediaStore.MediaColumns.MIME_TYPE, photo.mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "$place/Real Photo Studio")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values)
            ?: throw IOException("The gallery did not accept the photo")
        try {
            val output = resolver.openOutputStream(uri) ?: throw IOException("Cannot write to the gallery")
            output.use { out -> photo.file.inputStream().use { it.copyTo(out) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: IOException) {
            resolver.delete(uri, null, null)
            throw e
        }
    }
}
