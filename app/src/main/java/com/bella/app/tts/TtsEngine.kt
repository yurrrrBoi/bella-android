package com.bella.app.tts

/** Neural text-to-speech engine: text in, mono 16-bit PCM out. */
interface TtsEngine {
    fun synthesize(text: String): ShortArray
}
