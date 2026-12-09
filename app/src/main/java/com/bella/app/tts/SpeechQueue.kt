package com.bella.app.tts

/** Speaks a list of sentences in order, with the ability to be interrupted. */
class SpeechQueue(
    private val engine: TtsEngine,
    private val sink: AudioSink,
) {
    @Volatile
    private var interrupted = false

    fun speak(sentences: List<String>) {
        interrupted = false
        for (sentence in sentences) {
            if (interrupted) break
            if (sentence.isBlank()) continue
            sink.play(engine.synthesize(sentence))
        }
    }

    fun interrupt() {
        interrupted = true
        sink.stop()
    }
}
