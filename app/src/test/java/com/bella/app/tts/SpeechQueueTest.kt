package com.bella.app.tts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechQueueTest {

    private class FakeEngine : TtsEngine {
        val synthesized = mutableListOf<String>()
        override fun synthesize(text: String): ShortArray {
            synthesized.add(text)
            return shortArrayOf(text.length.toShort())
        }
    }

    private class FakeSink : AudioSink {
        val played = mutableListOf<ShortArray>()
        var stopped = false
        override fun play(pcm: ShortArray) {
            played.add(pcm)
        }

        override fun stop() {
            stopped = true
        }
    }

    @Test
    fun speaksSentencesInOrder() {
        val engine = FakeEngine()
        val sink = FakeSink()
        SpeechQueue(engine, sink).speak(listOf("one", "two", "three"))

        assertEquals(listOf("one", "two", "three"), engine.synthesized)
        assertEquals(3, sink.played.size)
    }

    @Test
    fun skipsBlankSentences() {
        val engine = FakeEngine()
        val sink = FakeSink()
        SpeechQueue(engine, sink).speak(listOf("one", "  ", "two"))

        assertEquals(listOf("one", "two"), engine.synthesized)
    }

    @Test
    fun interruptStopsTheSink() {
        val sink = FakeSink()
        SpeechQueue(FakeEngine(), sink).interrupt()
        assertTrue(sink.stopped)
    }
}
