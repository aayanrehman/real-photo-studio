package com.aayanrehman.realphotostudio.shoot

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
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
    /** The RAW file of a Pro photo. Most photos have none. */
    val raw: File get() = File(file.path.removeSuffix(file.extension) + "dng")
    val mimeType: String get() = if (isVideo) "video/mp4" else "image/jpeg"
}

/** Keeps the photos and videos in private app storage. */
class PhotoStore(private val context: Context) {
    private val folder = File(context.filesDir, "photos").apply { mkdirs() }

    /** The camera writes here. A photo joins the library only when the user keeps it. */
    val drafts: File = context.cacheDir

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

    /** Moves a new file into the library. [raw] is the sensor data of the same photo. */
    fun keep(file: File, shotId: String, raw: File? = null): PhotoItem {
        val target = newFile(shotId, file.extension)
        move(file, target)
        val photo = PhotoItem(target)
        raw?.let { move(it, photo.raw) }
        reload()
        return photo
    }

    // Both folders are on the same disk, so a rename is usually immediate.
    private fun move(file: File, target: File) {
        if (!file.renameTo(target)) {
            file.copyTo(target)
            file.delete()
        }
    }

    /** Copies a picture from the phone into the library, so that the user can edit it. */
    fun bringIn(uri: Uri, shotId: String): PhotoItem {
        val target = newFile(shotId, "jpg")
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open the picture")
        input.use { from -> target.outputStream().use { from.copyTo(it) } }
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
        photo.raw.delete()
        reload()
    }

    /** True when this Android version can export without a storage permission. */
    val canExport: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    /** Copies a photo or a video to the phone gallery. Call this off the main thread. */
    fun export(photo: PhotoItem) {
        check(canExport)
        export(photo, photo.file, photo.mimeType)
        if (photo.raw.exists()) export(photo, photo.raw, "image/x-adobe-dng")
    }

    private fun export(photo: PhotoItem, file: File, type: String) {
        val resolver = context.contentResolver
        val place = if (photo.isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
        val collection = if (photo.isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "RealPhotoStudio-${file.name}")
            put(MediaStore.MediaColumns.MIME_TYPE, type)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "$place/Real Photo Studio")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values)
            ?: throw IOException("The gallery did not accept the photo")
        try {
            val output = resolver.openOutputStream(uri) ?: throw IOException("Cannot write to the gallery")
            output.use { out -> file.inputStream().use { it.copyTo(out) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: IOException) {
            resolver.delete(uri, null, null)
            throw e
        }
    }
}
