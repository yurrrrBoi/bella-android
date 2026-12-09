package com.bella.app.tts

/**
 * Port of the desktop `split_sentences` helper: a sentence ends at . ! ? or an
 * ellipsis followed by whitespace.
 */
object SentenceSplitter {
    private val sentenceEnd = Regex("(?<=[.!?\\u2026])\\s+")

    /** Returns (complete sentences, leftover text). */
    fun split(buffer: String): Pair<List<String>, String> {
        val parts = sentenceEnd.split(buffer)
        if (parts.size <= 1) return emptyList<String>() to buffer
        val sentences = parts.dropLast(1)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        return sentences to parts.last()
    }

    /** Splits a full text, keeping any trailing fragment as a final sentence. */
    fun splitAll(text: String): List<String> {
        val (sentences, leftover) = split(text)
        val result = sentences.toMutableList()
        val tail = leftover.trim()
        if (tail.isNotEmpty()) result.add(tail)
        return result
    }
}
