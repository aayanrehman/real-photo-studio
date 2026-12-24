package com.aayanrehman.realphotostudio.director

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice as Speaker
import java.util.Locale

/** What the app must know about one voice of the phone. */
data class VoiceFacts(val name: String, val locale: Locale, val quality: Int, val offline: Boolean, val installed: Boolean = true)

/** The good voices for this language. The voices of the phone's own country come first. A voice that needs internet can stop in the middle. */
fun goodVoices(all: List<VoiceFacts>, wanted: Locale): List<VoiceFacts> {
    val near = all.filter { it.offline && it.installed && it.locale.language == wanted.language }
        .filter { it.locale.country == wanted.country || (wanted.language == "en" && it.locale.country in setOf("US", "GB")) }
    val best = near.maxOfOrNull { it.quality } ?: return emptyList()
    return near.filter { it.quality == best }.sortedWith(compareBy({ it.locale.country != wanted.country }, { it.name }))
}

/** Another voice than the last one. */
fun nextVoice(voices: List<VoiceFacts>, last: String?): VoiceFacts? =
    if (voices.isEmpty()) null else voices[(voices.indexOfFirst { it.name == last } + 1) % voices.size]

/** Speaks the cues with the voices of the phone. Each pose gets a different voice. */
class Voice(context: Context, private val language: Language) : AutoCloseable {
    private val memory = context.applicationContext.getSharedPreferences("voice", Context.MODE_PRIVATE)
    private var ready = false
    private var pending: String? = null
    private lateinit var engine: TextToSpeech
    private val wanted: Locale
        get() = if (language == Language.HINDI) Locale.forLanguageTag("hi-IN") else Locale.getDefault().takeIf { it.language == "en" } ?: Locale.US

    init {
        // The engine calls the listener later on the main thread, after the constructor.
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                // The speech app belongs to the phone. Its error must not close the camera.
                ready = try { engine.setLanguage(wanted) >= TextToSpeech.LANG_AVAILABLE } catch (_: RuntimeException) { false }
                change()
                pending?.let(::say)
                pending = null
            }
        }
    }

    /** The next pose starts with a different voice. A phone with one voice gets a small change of the tone. */
    fun change() {
        if (!ready) return
        try { nextSpeaker() } catch (_: RuntimeException) { /* The usual voice stays. */ }
    }

    private fun nextSpeaker() {
        // Some engines give null, or an error, when they have no list.
        val speakers: Set<Speaker> = try { engine.voices.orEmpty() } catch (_: Exception) { emptySet() }
        val good = goodVoices(speakers.map { VoiceFacts(it.name, it.locale, it.quality, !it.isNetworkConnectionRequired, TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty()) }, wanted)
        val key = "last-${language.name}"
        val next = nextVoice(good, memory.getString(key, null))
        next?.let { chosen -> speakers.firstOrNull { it.name == chosen.name }?.let(engine::setVoice) }
        val round = memory.getInt("round", 0) + 1
        engine.setPitch(if (good.size > 1) 1f else TONES[round % TONES.size])
        memory.edit().putString(key, next?.name).putInt("round", round).apply()
    }

    fun say(text: String) {
        if (ready) engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, text) else pending = text
    }

    fun stop() {
        pending = null
        engine.stop()
    }

    override fun close() = engine.shutdown()

    private companion object {
        val TONES = floatArrayOf(1f, 0.92f, 1.07f)
    }
}
