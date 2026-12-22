package com.aayanrehman.realphotostudio.shoot

import android.content.SharedPreferences
import com.aayanrehman.realphotostudio.director.Language

/** How the app gives its suggestions. */
enum class TipMode { OFF, ASK, AUTO }

/** The choices that the app remembers. */
data class AppSettings(
    val language: Language = Language.ENGLISH,
    val tips: TipMode = TipMode.ASK,
    val voice: Boolean = true,
    /** The guide takes the photo when all is correct. Off: the user always presses the button. */
    val autoPhoto: Boolean = true,
    /** Copies each new photo and video to the phone gallery, as a usual camera does. */
    val autoSave: Boolean = true,
    val openCamera: Boolean = false,
    /** Another person holds the phone. The guide then speaks to that person. */
    val friend: Boolean = false,
    /** Signs each new photo, so that anyone can check it. */
    val proof: Boolean = true,
    val moonAlert: Boolean = false,
    val goldenAlert: Boolean = false,
) {
    /** Ideas and the Guided mode. Off gives a usual camera. */
    val suggestions: Boolean get() = tips != TipMode.OFF
}

fun SharedPreferences.readSettings(): AppSettings {
    val usual = AppSettings()
    // Older builds had only on and off.
    val tips = getString("tips", null) ?: if (getBoolean("suggestions", true)) TipMode.ASK.name else TipMode.OFF.name
    return AppSettings(
        language = if (getString("language", null) == Language.HINDI.name) Language.HINDI else Language.ENGLISH,
        tips = TipMode.entries.find { it.name == tips } ?: usual.tips,
        voice = getBoolean("voice", usual.voice),
        autoPhoto = getBoolean("autoPhoto", usual.autoPhoto),
        autoSave = getBoolean("autoSave", usual.autoSave),
        openCamera = getBoolean("openCamera", usual.openCamera),
        friend = getBoolean("friend", usual.friend),
        proof = getBoolean("proof", usual.proof),
        moonAlert = getBoolean("moonAlert", usual.moonAlert),
        goldenAlert = getBoolean("goldenAlert", usual.goldenAlert),
    )
}

fun SharedPreferences.writeSettings(settings: AppSettings) = edit()
    .putString("language", settings.language.name)
    .putString("tips", settings.tips.name)
    .putBoolean("voice", settings.voice)
    .putBoolean("autoPhoto", settings.autoPhoto)
    .putBoolean("autoSave", settings.autoSave)
    .putBoolean("openCamera", settings.openCamera)
    .putBoolean("friend", settings.friend)
    .putBoolean("proof", settings.proof)
    .putBoolean("moonAlert", settings.moonAlert)
    .putBoolean("goldenAlert", settings.goldenAlert)
    .apply()

/** Learns which tips the user does not want. Three refusals, with no "yes" between them, stop a tip. */
class TipMemory(private val store: SharedPreferences) {
    fun answer(tip: String, accepted: Boolean) =
        store.edit().putInt(PREFIX + tip, if (accepted) 0 else store.getInt(PREFIX + tip, 0) + 1).apply()

    fun stopped(): Set<String> =
        store.all.filter { (key, count) -> key.startsWith(PREFIX) && (count as? Int ?: 0) >= 3 }.keys.map { it.removePrefix(PREFIX) }.toSet()

    /** The user selected a mode again. Start with all tips. */
    fun clear() = store.edit().apply { store.all.keys.filter { it.startsWith(PREFIX) }.forEach(::remove) }.apply()

    private companion object {
        const val PREFIX = "refused-"
    }
}
