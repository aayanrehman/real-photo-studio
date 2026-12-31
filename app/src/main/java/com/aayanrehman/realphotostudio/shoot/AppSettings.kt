package com.aayanrehman.realphotostudio.shoot

import android.content.SharedPreferences
import com.aayanrehman.realphotostudio.director.Language

/** How the app gives its suggestions. */
enum class TipMode { OFF, ASK, AUTO }

/** The size of a video. */
enum class VideoSize(val title: String) { HD("HD"), FULL("Full HD"), UHD("4K") }

/** The choices that the app remembers. */
data class AppSettings(
    val language: Language = Language.ENGLISH,
    val tips: TipMode = TipMode.AUTO,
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
    /** Puts the visible seal on the photos that go to other apps. */
    val seal: Boolean = true,
    val moonAlert: Boolean = false,
    val goldenAlert: Boolean = false,
    /** The outline and the marks on the live picture, in the Guided mode. The user sees the reference photo before the camera opens. */
    val stencil: Boolean = false,
    val grid: Boolean = false,
    /** A line that shows if the phone is level. */
    val level: Boolean = false,
    /** Saves a selfie as the user sees it on the screen. */
    val mirrorSelfie: Boolean = true,
    val sound: Boolean = true,
    /** A long press on the shutter takes many photos. Off: it records a video. */
    val holdBurst: Boolean = false,
    val smallFiles: Boolean = false,
    /** Writes the area in the photo file. */
    val placeTag: Boolean = false,
    val videoSize: VideoSize = VideoSize.FULL,
    val smooth60: Boolean = false,
    val steadyVideo: Boolean = true,
) {
    /** Ideas and the Guided mode. Off gives a usual camera. */
    val suggestions: Boolean get() = tips != TipMode.OFF
}

fun SharedPreferences.readSettings(): AppSettings {
    val usual = AppSettings()
    // Before build 16 the usual choice was "Ask me", and the app saved it for each user. Only "Off" was a real choice.
    val tips = getString("tipMode", null) ?: if (getString("tips", null) == TipMode.OFF.name || !getBoolean("suggestions", true)) TipMode.OFF.name else usual.tips.name
    return AppSettings(
        language = if (getString("language", null) == Language.HINDI.name) Language.HINDI else Language.ENGLISH,
        tips = TipMode.entries.find { it.name == tips } ?: usual.tips,
        voice = getBoolean("voice", usual.voice),
        autoPhoto = getBoolean("autoPhoto", usual.autoPhoto),
        autoSave = getBoolean("autoSave", usual.autoSave),
        openCamera = getBoolean("openCamera", usual.openCamera),
        friend = getBoolean("friend", usual.friend),
        proof = getBoolean("proof", usual.proof),
        seal = getBoolean("seal", usual.seal),
        moonAlert = getBoolean("moonAlert", usual.moonAlert),
        goldenAlert = getBoolean("goldenAlert", usual.goldenAlert),
        stencil = getBoolean("poseOutline", usual.stencil),
        grid = getBoolean("grid", usual.grid),
        level = getBoolean("level", usual.level),
        mirrorSelfie = getBoolean("selfieAsSeen", usual.mirrorSelfie),
        sound = getBoolean("sound", usual.sound),
        holdBurst = getBoolean("holdBurst", usual.holdBurst),
        smallFiles = getBoolean("smallFiles", usual.smallFiles),
        placeTag = getBoolean("placeTag", usual.placeTag),
        videoSize = VideoSize.entries.find { it.name == getString("videoSize", null) } ?: usual.videoSize,
        smooth60 = getBoolean("smooth60", usual.smooth60),
        steadyVideo = getBoolean("steadyVideo", usual.steadyVideo),
    )
}

fun SharedPreferences.writeSettings(settings: AppSettings) = edit()
    .putString("language", settings.language.name)
    .putString("tipMode", settings.tips.name)
    .putBoolean("voice", settings.voice)
    .putBoolean("autoPhoto", settings.autoPhoto)
    .putBoolean("autoSave", settings.autoSave)
    .putBoolean("openCamera", settings.openCamera)
    .putBoolean("friend", settings.friend)
    .putBoolean("proof", settings.proof)
    .putBoolean("seal", settings.seal)
    .putBoolean("moonAlert", settings.moonAlert)
    .putBoolean("goldenAlert", settings.goldenAlert)
    .putBoolean("poseOutline", settings.stencil)
    .putBoolean("grid", settings.grid)
    .putBoolean("level", settings.level)
    .putBoolean("selfieAsSeen", settings.mirrorSelfie)
    .putBoolean("sound", settings.sound)
    .putBoolean("holdBurst", settings.holdBurst)
    .putBoolean("smallFiles", settings.smallFiles)
    .putBoolean("placeTag", settings.placeTag)
    .putString("videoSize", settings.videoSize.name)
    .putBoolean("smooth60", settings.smooth60)
    .putBoolean("steadyVideo", settings.steadyVideo)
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
