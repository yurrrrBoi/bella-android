package com.bella.app.tts

import org.junit.Assert.assertEquals
import org.junit.Test

class SentenceSplitterTest {

    @Test
    fun splitsCompleteSentencesFromLeftover() {
        val (sentences, leftover) = SentenceSplitter.split("Hello there. How are you")
        assertEquals(listOf("Hello there."), sentences)
        assertEquals("How are you", leftover)
    }

    @Test
    fun noCompleteSentenceKeepsBuffer() {
        val (sentences, leftover) = SentenceSplitter.split("just a fragment")
        assertEquals(emptyList<String>(), sentences)
        assertEquals("just a fragment", leftover)
    }

    @Test
    fun splitAllIncludesTrailingFragment() {
        assertEquals(
            listOf("One.", "Two!", "Three?", "and four"),
            SentenceSplitter.splitAll("One. Two! Three? and four"),
        )
    }
}
