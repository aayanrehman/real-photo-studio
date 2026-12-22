package com.aayanrehman.realphotostudio

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import java.io.File

/** Keeps the last crash on the phone. Nothing leaves the phone until the user sends it. */
object CrashLog {
    private fun file(context: Context) = File(context.filesDir, "crash.txt")

    fun install(context: Context) {
        val app = context.applicationContext
        val usual = Thread.getDefaultUncaughtExceptionHandler()
        if (usual is Keeper) return
        Thread.setDefaultUncaughtExceptionHandler(Keeper(app, usual))
    }

    private class Keeper(private val app: Context, private val next: Thread.UncaughtExceptionHandler?) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(thread: Thread, error: Throwable) {
            // A second error here must not hide the first one.
            runCatching {
                val version = app.packageManager.getPackageInfo(app.packageName, 0).versionName
                file(app).writeText("App $version\n${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}\n\n${error.stackTraceToString()}")
            }
            next?.uncaughtException(thread, error)
        }
    }

    fun exists(context: Context) = file(context).exists()

    fun send(context: Context) {
        val text = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, file(context).readText())
        try {
            context.startActivity(Intent.createChooser(text, null))
            file(context).delete()
        } catch (_: ActivityNotFoundException) {
            // Keep the report. The user can try again.
        }
    }
}
