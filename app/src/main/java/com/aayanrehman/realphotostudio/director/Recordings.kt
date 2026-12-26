package com.aayanrehman.realphotostudio.director

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import java.io.IOException
import org.json.JSONException
import org.json.JSONObject

/** The recordings that are in the app. design/voices/make.py makes them. Each pose gets the next one. */
val RECORDED = listOf("ava", "max", "emma")

/** One recorded voice: for each line, its first byte and its length in the file. */
class Recorded(val name: String, val places: Map<String, Pair<Long, Long>>)

fun readRecorded(name: String, json: String): Recorded {
    val list = JSONObject(json)
    return Recorded(name, list.keys().asSequence().associateWith { list.getJSONArray(it).run { getLong(0) to getLong(1) } })
}

/** The voice after [last] that is in the app, or null when the app has no recordings. */
fun nextRecorded(context: Context, last: String?): Recorded? {
    val from = RECORDED.indexOf(last) + 1
    return RECORDED.indices.firstNotNullOfOrNull { step ->
        val name = RECORDED[(from + step) % RECORDED.size]
        try {
            readRecorded(name, context.assets.open("voices/$name.json").bufferedReader().use { it.readText() })
        } catch (_: IOException) {
            null
        } catch (_: JSONException) {
            null
        }
    }
}

/** The recordings for these words, or null. The longest one comes first, so "Good. Now your body." stays in one piece. */
fun pieces(text: String, known: Set<String>): List<String>? {
    val words = text.trim().split(Regex("\\s+"))
    val found = mutableListOf<String>()
    var from = 0
    while (from < words.size) {
        val to = (words.size downTo from + 1).firstOrNull { words.subList(from, it).joinToString(" ") in known } ?: return null
        found += words.subList(from, to).joinToString(" ")
        from = to
    }
    return found
}

/** Plays recordings one after the other, with a breath between them. All calls are on the main thread. */
class RecordingPlayer(private val context: Context, private val handler: Handler) {
    private var player: MediaPlayer? = null
    private var following: Runnable? = null

    /** [onEnd] gets false when the phone cannot play a recording. */
    fun play(voice: Recorded, parts: List<String>, onEnd: (Boolean) -> Unit) {
        stop()
        one(voice, parts, 0, onEnd)
    }

    private fun one(voice: Recorded, parts: List<String>, index: Int, onEnd: (Boolean) -> Unit) {
        val place = parts.getOrNull(index)?.let(voice.places::get) ?: return onEnd(true)
        val next = MediaPlayer()
        player = next
        var over = false
        fun end(good: Boolean) {
            if (over || player !== next) return
            over = true
            stop()
            if (!good) return onEnd(false)
            following = Runnable { one(voice, parts, index + 1, onEnd) }.also { handler.postDelayed(it, if (index < parts.lastIndex) BREATH_MS else 0) }
        }
        try {
            next.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            context.assets.openFd("voices/${voice.name}.ogg").use { next.setDataSource(it.fileDescriptor, it.startOffset + place.first, place.second) }
            next.setOnPreparedListener { if (player === next) next.start() }
            next.setOnCompletionListener { end(true) }
            next.setOnErrorListener { _, _, _ -> end(false); true }
            next.prepareAsync()
        } catch (_: IOException) {
            end(false)
        } catch (_: RuntimeException) {
            end(false)
        }
    }

    fun stop() {
        following?.let(handler::removeCallbacks)
        following = null
        player?.release()
        player = null
    }

    private companion object {
        const val BREATH_MS = 280L
    }
}
