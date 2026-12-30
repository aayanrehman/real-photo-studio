package com.aayanrehman.realphotostudio.ui

import android.media.AudioManager
import android.media.ToneGenerator

/** One short beep for each second of the timer. The last ones are different. */
internal class Beep : AutoCloseable {
    // Some phones have no free sound channel. The timer then works without a sound.
    private val tone = try { ToneGenerator(AudioManager.STREAM_MUSIC, 55) } catch (_: RuntimeException) { null }

    fun play(last: Boolean) {
        try { tone?.startTone(if (last) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP, 90) } catch (_: RuntimeException) { /* No sound. */ }
    }

    override fun close() { tone?.release() }
}
