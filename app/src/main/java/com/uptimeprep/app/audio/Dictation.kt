package com.uptimeprep.app.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Turns speech into text with the device's speech recognizer, asking it to stay on the device
 * (Samsung and Google both have offline packs). Without an offline pack the recognizer may use its
 * online service. Must be created and used on the main thread.
 */
class Dictation(context: Context, private val languageTag: String) {
    val available: Boolean = SpeechRecognizer.isRecognitionAvailable(context)
    private val recognizer: SpeechRecognizer? = if (available) SpeechRecognizer.createSpeechRecognizer(context) else null

    /**
     * Listens until the speaker pauses. [onText] gets the words so far (`final` once recognition is
     * done); [onEnd] runs when listening stops, with an error code from [SpeechRecognizer] or null.
     */
    fun start(onText: (text: String, final: Boolean) -> Unit, onEnd: (error: Int?) -> Unit) {
        val recognizer = recognizer ?: return onEnd(SpeechRecognizer.ERROR_CLIENT)
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onPartialResults(partialResults: Bundle?) {
                best(partialResults)?.let { onText(it, false) }
            }
            override fun onResults(results: Bundle?) {
                best(results)?.let { onText(it, true) }
                onEnd(null)
            }
            override fun onError(error: Int) = onEnd(error)
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        recognizer.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                // Exam answers have pauses for thought; don't stop at the first one.
                .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
                .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L),
        )
    }

    fun stop() {
        recognizer?.stopListening()
    }

    fun release() {
        recognizer?.destroy()
    }

    private fun best(bundle: Bundle?): String? =
        bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }
}
