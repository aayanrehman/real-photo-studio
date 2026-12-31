package com.aayanrehman.realphotostudio.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.IOException

/** The facts about a photo that must stay in the file. */
internal val FACTS = listOf(
    ExifInterface.TAG_MAKE, ExifInterface.TAG_MODEL, ExifInterface.TAG_SOFTWARE,
    ExifInterface.TAG_DATETIME, ExifInterface.TAG_DATETIME_ORIGINAL, ExifInterface.TAG_DATETIME_DIGITIZED,
    ExifInterface.TAG_SUBSEC_TIME, ExifInterface.TAG_SUBSEC_TIME_ORIGINAL, ExifInterface.TAG_SUBSEC_TIME_DIGITIZED,
    ExifInterface.TAG_OFFSET_TIME, ExifInterface.TAG_OFFSET_TIME_ORIGINAL, ExifInterface.TAG_OFFSET_TIME_DIGITIZED,
    ExifInterface.TAG_EXPOSURE_TIME, ExifInterface.TAG_F_NUMBER, ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
    ExifInterface.TAG_FOCAL_LENGTH, ExifInterface.TAG_FLASH, ExifInterface.TAG_WHITE_BALANCE,
    ExifInterface.TAG_GPS_LATITUDE, ExifInterface.TAG_GPS_LATITUDE_REF, ExifInterface.TAG_GPS_LONGITUDE, ExifInterface.TAG_GPS_LONGITUDE_REF,
    ExifInterface.TAG_GPS_ALTITUDE, ExifInterface.TAG_GPS_ALTITUDE_REF, ExifInterface.TAG_GPS_TIMESTAMP, ExifInterface.TAG_GPS_DATESTAMP,
    ExifInterface.TAG_GPS_PROCESSING_METHOD,
)

/**
 * Makes a new selfie the same as the live picture.
 * This changes the pixels. A mirror mark in the file is not sufficient, because many galleries and chat apps ignore it.
 */
internal fun File.keepAsSeen() {
    val taken = readBytes()
    val old = ExifInterface(taken.inputStream())
    try {
        val photo = BitmapFactory.decodeByteArray(taken, 0, taken.size) ?: throw IOException("Cannot read the photo")
        val turn = Matrix().apply {
            postRotate(old.rotationDegrees.toFloat())
            postScale(-1f, 1f)
        }
        val seen = Bitmap.createBitmap(photo, 0, 0, photo.width, photo.height, turn, true)
        photo.recycle()
        val next = File(parentFile, "$name.new")
        try {
            val saved = next.outputStream().use { seen.compress(Bitmap.CompressFormat.JPEG, 96, it) }
            seen.recycle()
            if (!saved) throw IOException("Cannot write the photo")
            ExifInterface(next).apply {
                for (fact in FACTS) old.getAttribute(fact)?.let { setAttribute(fact, it) }
                setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
                saveAttributes()
            }
            writeBytes(next.readBytes())
        } finally {
            next.delete()
        }
    } catch (_: OutOfMemoryError) {
        // The mark is better than no change.
        ExifInterface(this).apply {
            flipHorizontally()
            saveAttributes()
        }
    }
}
