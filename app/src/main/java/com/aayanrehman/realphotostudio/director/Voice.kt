package com.aayanrehman.realphotostudio.director

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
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

/**
 * Speaks the cues. Each pose gets a different voice.
 * English lines are recordings of a natural voice. The voice of the phone speaks Hindi, and each line that has no recording.
 */
class Voice(private val context: Context, private val language: Language) : AutoCloseable {
    private val memory = context.applicationContext.getSharedPreferences("voice", Context.MODE_PRIVATE)
    private var ready = false
    private var pending: String? = null
    private val handler = Handler(Looper.getMainLooper())
    private val player = RecordingPlayer(context.applicationContext, handler)
    private var recorded: Recorded? = null
    private var speaking = false
    private var turn = 0
    private val next = Runnable {
        speaking = false
        pending?.let { say(it) }
    }
    private lateinit var engine: TextToSpeech
    private val wanted: Locale
        get() = if (language == Language.HINDI) Locale.forLanguageTag("hi-IN") else Locale.getDefault().takeIf { it.language == "en" } ?: Locale.US

    init {
        nextRecording()
        // The engine calls the listener later on the main thread, after the constructor.
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                // The speech app belongs to the phone. Its error must not close the camera.
                ready = try { engine.setLanguage(wanted) >= TextToSpeech.LANG_AVAILABLE } catch (_: RuntimeException) { false }
                engine.setSpeechRate(SPEED)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) = Unit
                    override fun onDone(id: String?) = finished(id)
                    @Deprecated("Old phones call this one.")
                    override fun onError(id: String?) = finished(id)
                    override fun onError(id: String?, errorCode: Int) = finished(id)
                })
                try { nextSpeaker() } catch (_: RuntimeException) { /* The usual voice stays. */ }
                pending?.let { say(it) }
            }
        }
    }

    /** The next pose starts with a different voice. A phone with one voice gets a small change of the tone. */
    fun change() {
        nextRecording()
        if (!ready) return
        try { nextSpeaker() } catch (_: RuntimeException) { /* The usual voice stays. */ }
    }

    private fun nextRecording() {
        if (language != Language.ENGLISH) return
        recorded = nextRecorded(context, memory.getString("recorded", null))
        recorded?.let { memory.edit().putString("recorded", it.name).apply() }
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

    /**
     * Speaks calmly: a little slower, with a pause between sentences and after the last one. It finishes a sentence before the next one.
     * When more words come while it speaks, only the newest words count. [now] is for words that are wrong a moment later.
     */
    fun say(text: String, now: Boolean = false) {
        val voice = recorded
        val parts = voice?.let { pieces(text, it.places.keys) }
        if ((!ready && parts == null) || (!now && speaking)) {
            pending = text
            return
        }
        pending = null
        speaking = true
        turn++
        handler.removeCallbacks(next)
        if (voice != null && parts != null) {
            val mine = turn
            if (ready) engine.stop()
            player.play(voice, parts) { good -> if (mine == turn && speaking) { handler.removeCallbacks(next); if (good || !ready) handler.postDelayed(next, REST_MS) else read(text) } }
            // A sound that never ends must not stop the guide.
            handler.postDelayed(next, 6_000L + text.length * 140L)
        } else {
            player.stop()
            read(text)
        }
    }

    /** The voice of the phone. */
    private fun read(text: String) {
        val parts = phrases(text)
        parts.forEachIndexed { index, part ->
            if (index > 0) engine.playSilentUtterance(BREATH_MS, TextToSpeech.QUEUE_ADD, "pause")
            engine.speak(part, if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, if (index == parts.lastIndex) "$turn" else "part")
        }
        // Some speech apps never tell that they finished.
        handler.removeCallbacks(next)
        handler.postDelayed(next, 3_000L + text.length * 140L)
    }

    private fun finished(id: String?) {
        handler.post {
            if (id == "$turn" && speaking) {
                handler.removeCallbacks(next)
                handler.postDelayed(next, REST_MS)
            }
        }
    }

    fun stop() {
        pending = null
        speaking = false
        handler.removeCallbacks(next)
        turn++
        player.stop()
        engine.stop()
    }

    override fun close() {
        player.stop()
        handler.removeCallbacksAndMessages(null)
        engine.shutdown()
    }

    private companion object {
        val TONES = floatArrayOf(1f, 0.92f, 1.07f)
        /** 1 is the usual speed of the phone. */
        const val SPEED = 0.86f
        const val BREATH_MS = 450L
        const val REST_MS = 900L
    }
}

/** The sentences of a text. The voice breathes between them. */
fun phrases(text: String): List<String> = text.split(Regex("(?<=[.!?।])\\s+")).map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf(text) }
