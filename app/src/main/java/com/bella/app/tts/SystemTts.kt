package com.bella.app.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * Speaks Bella's replies with the device's built-in text-to-speech engine.
 * The Kokoro pipeline in this package can replace it later.
 */
class SystemTts(context: Context) {

    var ready by mutableStateOf(false)
        private set

    var speaking by mutableStateOf(false)
        private set

    private var tts: TextToSpeech? = null
    private var initSucceeded = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                initSucceeded = true
                setUp()
            }
        }
        setUp()
    }

    private fun setUp() {
        val engine = tts ?: return
        if (!initSucceeded || ready) return
        if (engine.setLanguage(Locale.US) == TextToSpeech.LANG_MISSING_DATA) return
        engine.setSpeechRate(0.95f)
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                speaking = true
            }

            override fun onDone(utteranceId: String?) {
                speaking = false
            }

            override fun onError(utteranceId: String?) {
                speaking = false
            }
        })
        ready = true
    }

    fun speak(text: String) {
        val engine = tts ?: return
        if (!ready) return
        engine.speak(text, TextToSpeech.QUEUE_ADD, null, text.hashCode().toString())
    }

    fun stop() {
        tts?.stop()
        speaking = false
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
