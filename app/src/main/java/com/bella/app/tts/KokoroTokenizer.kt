package com.bella.app.tts

/**
 * Maps phonemes to Kokoro token ids. The real vocabulary is loaded from the
 * bundled model metadata later; pass any [vocab] (char -> id) for now.
 */
class KokoroTokenizer(private val vocab: Map<String, Int>) {

    fun tokenize(phonemes: String): LongArray {
        val ids = ArrayList<Long>(phonemes.length)
        for (char in phonemes) {
            val id = vocab[char.toString()]
            if (id != null) ids.add(id.toLong())
        }
        return ids.toLongArray()
    }
}
