package com.aayanrehman.realphotostudio.shoot

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException

/** A photo in the app. The file name holds the time and the shot: `1766400000000-portrait.jpg`. */
data class PhotoItem(val file: File) {
    val shotId: String get() = file.nameWithoutExtension.substringAfter('-', "")
    val takenAt: Long get() = file.name.substringBefore('-').toLongOrNull() ?: file.lastModified()
}

/** Keeps the photos in private app storage. The user decides when to export or share them. */
class PhotoStore(private val context: Context) {
    private val folder = File(context.filesDir, "photos").apply { mkdirs() }

    /** The camera writes here. The photo joins the library only when the user keeps it. */
    val draft = File(context.cacheDir, "draft.jpg")

    /** Newest first. Compose screens update when this changes. */
    var photos by mutableStateOf(emptyList<PhotoItem>())
        private set

    init {
        moveOldPhotos()
        refresh()
    }

    private fun refresh() {
        photos = folder.listFiles { file -> file.extension == "jpg" }.orEmpty().map(::PhotoItem).sortedByDescending { it.takenAt }
    }

    /** The first builds kept one file for each shot in a different folder. */
    private fun moveOldPhotos() {
        val old = File(context.filesDir, "shoot").listFiles().orEmpty()
        old.filter { it.extension == "jpg" && !it.name.endsWith(".draft.jpg") }
            .forEach { it.renameTo(newFile(it.nameWithoutExtension, it.lastModified())) }
    }

    private fun newFile(shotId: String, time: Long = System.currentTimeMillis()): File {
        var stamp = time
        while (File(folder, "$stamp-$shotId.jpg").exists()) stamp++
        return File(folder, "$stamp-$shotId.jpg")
    }

    /** The newest photo of a shot, or null when the user has none. */
    fun latest(shotId: String): PhotoItem? = photos.firstOrNull { it.shotId == shotId }

    fun keepDraft(shotId: String): PhotoItem {
        val target = newFile(shotId)
        // Both folders are on the same disk, so this is usually immediate.
        if (!draft.renameTo(target)) draft.copyTo(target)
        draft.delete()
        refresh()
        return PhotoItem(target)
    }

    /** Saves an edit as a new photo. The original does not change. */
    fun saveEdit(original: PhotoItem, bitmap: Bitmap): PhotoItem {
        val target = newFile(original.shotId)
        target.outputStream().use {
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)) throw IOException("Cannot write the photo")
        }
        return PhotoItem(target)
    }

    fun reload() = refresh()

    fun delete(photo: PhotoItem) {
        photo.file.delete()
        refresh()
    }

    fun shareIntent(photo: PhotoItem): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", photo.file)
        val send = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = android.content.ClipData.newRawUri(null, uri)
        return Intent.createChooser(send, null)
    }

    /** True when this Android version can export without a storage permission. */
    val canExport: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    /** Copies a photo to the phone gallery. Call this off the main thread. */
    fun export(photo: PhotoItem) {
        check(canExport)
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "RealPhotoStudio-${photo.file.name}")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Real Photo Studio")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("The gallery did not accept the photo")
        try {
            val output = resolver.openOutputStream(uri) ?: throw IOException("Cannot write to the gallery")
            output.use { out -> photo.file.inputStream().use { it.copyTo(out) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        } catch (e: IOException) {
            resolver.delete(uri, null, null)
            throw e
        }
    }
}
