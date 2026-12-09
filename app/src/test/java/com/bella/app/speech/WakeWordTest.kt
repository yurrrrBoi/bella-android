package com.bella.app.speech

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeWordTest {

    @Test
    fun detectsWakeWord() {
        assertTrue(WakeWord.contains("Hey Bella, open YouTube"))
    }

    @Test
    fun ignoresTextWithoutWakeWord() {
        assertFalse(WakeWord.contains("open YouTube"))
    }

    @Test
    fun stripsWakeWord() {
        assertEquals("open YouTube", WakeWord.command("Hey Bella, open YouTube"))
    }

    @Test
    fun bareWakeWordLeavesEmptyCommand() {
        assertEquals("", WakeWord.command("Bella"))
    }

    @Test
    fun keepsCommandAfterWakeWord() {
        assertEquals("play jazz", WakeWord.command("Bella play jazz"))
    }
}
