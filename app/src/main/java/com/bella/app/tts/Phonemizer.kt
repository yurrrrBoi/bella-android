package com.bella.app.tts

/** Turns text into phonemes (eSpeak NG on Android, a stub in tests). */
interface Phonemizer {
    fun phonemize(text: String): String
}
