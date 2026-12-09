package com.bella.app.tts

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class KokoroTokenizerTest {

    @Test
    fun mapsKnownPhonemesToIds() {
        val tokenizer = KokoroTokenizer(mapOf("a" to 1, "b" to 2, " " to 0))
        assertArrayEquals(
            longArrayOf(1, 2, 0, 1),
            tokenizer.tokenize("ab a"),
        )
    }

    @Test
    fun skipsUnknownPhonemes() {
        val tokenizer = KokoroTokenizer(mapOf("a" to 5))
        assertArrayEquals(longArrayOf(5, 5), tokenizer.tokenize("axa"))
    }
}
