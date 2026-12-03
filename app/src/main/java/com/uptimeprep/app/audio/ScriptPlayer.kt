package com.uptimeprep.app.audio

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.uptimeprep.app.content.Line
import java.util.Locale

/**
 * Reads a listening script aloud with the device's text-to-speech engine. Each speaker gets their
 * own installed voice when the engine has several for the language, otherwise their own pitch,
 * so a dialogue stays easy to follow. Callbacks arrive on the main thread.
 */
class ScriptPlayer(context: Context, private val locale: Locale, private val onReady: (Boolean) -> Unit) {
    private val main = Handler(Looper.getMainLooper())
    private var onFinished: (() -> Unit)? = null
    private val tts = TextToSpeech(context.applicationContext, ::onInit)

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) {
                if (utteranceId == LAST) main.post { onFinished?.invoke(); onFinished = null }
            }
            // A line that fails is skipped; the script still ends with the last (silent) utterance.
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = onDone(utteranceId)
            override fun onError(utteranceId: String?, errorCode: Int) = onDone(utteranceId)
        })
    }

    /**
     * Speaks [lines] in order with a short pause between them; [onDone] runs when the last one ends.
     * Returns false (and plays nothing) when the engine refuses the script, e.g. it isn't bound.
     */
    fun play(lines: List<Line>, onDone: () -> Unit): Boolean {
        tts.stop()
        onFinished = onDone
        val speakers = lines.map { it.speaker }.distinct()
        val voices = localVoices()
        lines.forEachIndexed { i, line ->
            val n = speakers.indexOf(line.speaker)
            if (voices.size > 1) {
                tts.voice = voices[n % voices.size]
                tts.setPitch(1f)
            } else {
                tts.setPitch(PITCHES[n % PITCHES.size])
            }
            val queued = tts.speak(line.text, TextToSpeech.QUEUE_ADD, null, "line$i") == TextToSpeech.SUCCESS &&
                tts.playSilentUtterance(if (i == lines.lastIndex) 1L else PAUSE_MS, TextToSpeech.QUEUE_ADD, if (i == lines.lastIndex) LAST else "pause$i") == TextToSpeech.SUCCESS
            if (!queued) {
                stop()
                return false
            }
        }
        return true
    }

    /** Called by the engine once it is bound, after the constructor has returned. */
    private fun onInit(status: Int) {
        val ok = status == TextToSpeech.SUCCESS && tts.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE
        if (ok) tts.language = locale
        main.post { onReady(ok) }
    }

    fun stop() {
        onFinished = null
        tts.stop()
    }

    fun release() {
        stop()
        tts.shutdown()
    }

    /** Installed, offline voices for the language, in a stable order (so a speaker keeps their voice). */
    private fun localVoices(): List<Voice> =
        runCatching { tts.voices.orEmpty() }.getOrDefault(emptySet())
            .filter { it.locale.language == locale.language && !it.isNetworkConnectionRequired &&
                TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features }
            .sortedBy { it.name }

    private companion object {
        const val LAST = "last"
        const val PAUSE_MS = 700L
        /** Speaker pitches when the engine has a single voice. */
        val PITCHES = floatArrayOf(1f, 0.8f, 1.25f, 0.9f)
    }
}
