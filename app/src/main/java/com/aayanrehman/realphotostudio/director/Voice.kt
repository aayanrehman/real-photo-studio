package com.aayanrehman.realphotostudio.director

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/** Speaks the cues with the voice engine of the phone. */
class Voice(context: Context, private val language: Language) : AutoCloseable {
    private var ready = false
    private var pending: String? = null
    private lateinit var engine: TextToSpeech

    init {
        // The engine calls the listener later on the main thread, after the constructor.
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val phone = Locale.getDefault()
                val voice = if (language == Language.HINDI) Locale.forLanguageTag("hi-IN") else phone.takeIf { it.language == "en" } ?: Locale.US
                val result = engine.setLanguage(voice)
                ready = result >= TextToSpeech.LANG_AVAILABLE
                pending?.let(::say)
                pending = null
            }
        }
    }

    fun say(text: String) {
        if (ready) engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, text) else pending = text
    }

    fun stop() {
        pending = null
        engine.stop()
    }

    override fun close() = engine.shutdown()
}
