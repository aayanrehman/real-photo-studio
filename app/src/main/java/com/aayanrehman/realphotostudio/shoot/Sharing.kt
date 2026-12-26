package com.aayanrehman.realphotostudio.shoot

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap

/** The apps that get their own button. The manifest must list the same package names. */
enum class SocialApp(val title: String, val packageName: String) {
    INSTAGRAM("Instagram", "com.instagram.android"),
    WHATSAPP("WhatsApp", "com.whatsapp"),
    TIKTOK("TikTok", "com.zhiliaoapp.musically"),
    TIKTOK_ASIA("TikTok", "com.ss.android.ugc.trill"),
    SNAPCHAT("Snapchat", "com.snapchat.android"),
    FACEBOOK("Facebook", "com.facebook.katana"),
    THREADS("Threads", "com.instagram.barcelona"),
    X("X", "com.twitter.android"),
    MESSENGER("Messenger", "com.facebook.orca"),
    TELEGRAM("Telegram", "org.telegram.messenger"),
    PINTEREST("Pinterest", "com.pinterest"),
    BEREAL("BeReal", "com.bereal.ft"),
    SHARECHAT("ShareChat", "in.mohalla.sharechat"),
    REDDIT("Reddit", "com.reddit.frontpage"),
    DISCORD("Discord", "com.discord"),
    LINKEDIN("LinkedIn", "com.linkedin.android"),
    WHATSAPP_BUSINESS("WA Business", "com.whatsapp.w4b"),
}

/** An app that is on this phone, with its own icon. */
data class ShareTarget(val app: SocialApp, val icon: ImageBitmap?)

fun installedApps(context: Context): List<ShareTarget> = SocialApp.entries.mapNotNull { app ->
    try {
        ShareTarget(app, context.packageManager.getApplicationIcon(app.packageName).toBitmap(144, 144).asImageBitmap())
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }
}

private fun shareUri(context: Context, photo: PhotoItem): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.files", photo.file)

fun sendIntent(uri: Uri, mimeType: String, app: SocialApp?): Intent = Intent(Intent.ACTION_SEND)
    .setType(mimeType)
    .setPackage(app?.packageName)
    .putExtra(Intent.EXTRA_STREAM, uri)
    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    .apply { clipData = ClipData.newRawUri(null, uri) }

/** Sends the photo as a file. Chat apps make usual photos smaller, and that removes the signature. */
fun shareAsFile(context: Context, photo: PhotoItem) =
    context.startActivity(Intent.createChooser(sendIntent(shareUri(context, photo), "application/octet-stream", null), null))

/** Sends a scanned paper as a PDF. */
fun sharePdf(context: Context, pdf: Uri) =
    context.startActivity(Intent.createChooser(sendIntent(pdf, "application/pdf", null), null))

/** Opens [app] with the photo. With no app, or when the app refuses, Android shows its full share list. */
fun share(context: Context, photo: PhotoItem, app: SocialApp? = null) {
    val uri = shareUri(context, photo)
    if (app != null) {
        try {
            return context.startActivity(sendIntent(uri, photo.mimeType, app))
        } catch (_: ActivityNotFoundException) {
            // This version of the app does not accept the file. Use the full list.
        }
    }
    context.startActivity(Intent.createChooser(sendIntent(uri, photo.mimeType, null), null))
}
