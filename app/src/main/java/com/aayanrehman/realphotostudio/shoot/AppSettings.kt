package com.aayanrehman.realphotostudio.shoot

import android.content.SharedPreferences
import com.aayanrehman.realphotostudio.director.Language

/** The choices that the app remembers. */
data class AppSettings(
    val language: Language = Language.ENGLISH,
    /** Ideas and the Guided mode. Off gives a usual camera. */
    val suggestions: Boolean = true,
    val voice: Boolean = true,
    /** Copies each new photo and video to the phone gallery, as a usual camera does. */
    val autoSave: Boolean = true,
    val openCamera: Boolean = false,
)

fun SharedPreferences.readSettings(): AppSettings {
    val usual = AppSettings()
    return AppSettings(
        language = if (getString("language", null) == Language.HINDI.name) Language.HINDI else Language.ENGLISH,
        suggestions = getBoolean("suggestions", usual.suggestions),
        voice = getBoolean("voice", usual.voice),
        autoSave = getBoolean("autoSave", usual.autoSave),
        openCamera = getBoolean("openCamera", usual.openCamera),
    )
}

fun SharedPreferences.writeSettings(settings: AppSettings) = edit()
    .putString("language", settings.language.name)
    .putBoolean("suggestions", settings.suggestions)
    .putBoolean("voice", settings.voice)
    .putBoolean("autoSave", settings.autoSave)
    .putBoolean("openCamera", settings.openCamera)
    .apply()
