package com.bella.app.tts

/** Destination for synthesized audio (AudioTrack on device, a fake in tests). */
interface AudioSink {
    fun play(pcm: ShortArray)
    fun stop()
}
