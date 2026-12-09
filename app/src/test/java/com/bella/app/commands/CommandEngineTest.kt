package com.bella.app.commands

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommandEngineTest {

    private class FakeActions : CommandActions {
        var lastCall: String? = null

        override fun openApp(name: String): String {
            lastCall = "openApp:$name"
            return "Opening $name."
        }

        override fun openUrl(target: String): String {
            lastCall = "openUrl:$target"
            return "Opening $target."
        }

        override fun playSong(query: String, platform: String): String {
            lastCall = "playSong:$query:$platform"
            return "Playing $query."
        }

        override fun mediaControl(action: String): String {
            lastCall = "media:$action"
            return "Media $action."
        }

        override fun setVolume(level: Int): String {
            lastCall = "volume:$level"
            return "Volume $level."
        }

        override fun adjustVolume(direction: String): String {
            lastCall = "adjust:$direction"
            return "Volume $direction."
        }

        override fun openBella(): String {
            lastCall = "openBella"
            return "Opening Bella."
        }

        override fun openMessages(person: String?): String {
            lastCall = "openMessages:${person ?: "latest"}"
            return if (person == null) "Opening your latest chat." else "Opening $person."
        }

        override fun switchBubble(index: Int): String {
            lastCall = "bubble:$index"
            return "Switched to bubble $index."
        }
    }

    private fun engine(): Pair<CommandEngine, FakeActions> {
        val fake = FakeActions()
        return CommandEngine(fake) to fake
    }

    @Test
    fun bareOpenOpensBella() {
        val (engine, fake) = engine()
        assertEquals("Opening Bella.", engine.handle("Open"))
        assertEquals("openBella", fake.lastCall)
    }

    @Test
    fun openAppRoutesToPlatform() {
        val (engine, fake) = engine()
        assertEquals("Opening calculator.", engine.handle("open calculator"))
        assertEquals("openApp:calculator", fake.lastCall)
    }

    @Test
    fun openUrlRoutesWhenTargetIsUrl() {
        val (engine, fake) = engine()
        engine.handle("open https://example.com")
        assertEquals("openUrl:https://example.com", fake.lastCall)
    }

    @Test
    fun playSongParsesPlatform() {
        val (engine, fake) = engine()
        engine.handle("play Blue Monday on YouTube")
        assertEquals("playSong:Blue Monday:youtube", fake.lastCall)
    }

    @Test
    fun playSongDefaultsToSpotify() {
        val (engine, fake) = engine()
        engine.handle("play Blue Monday")
        assertEquals("playSong:Blue Monday:spotify", fake.lastCall)
    }

    @Test
    fun skipAliasesToNext() {
        val (engine, fake) = engine()
        engine.handle("skip song")
        assertEquals("media:next", fake.lastCall)
    }

    @Test
    fun changeAliasesToNext() {
        val (engine, fake) = engine()
        engine.handle("change the song")
        assertEquals("media:next", fake.lastCall)
    }

    @Test
    fun previousTrack() {
        val (engine, fake) = engine()
        engine.handle("previous track")
        assertEquals("media:previous", fake.lastCall)
    }

    @Test
    fun volumeLevel() {
        val (engine, fake) = engine()
        engine.handle("set volume to 40")
        assertEquals("volume:40", fake.lastCall)
    }

    @Test
    fun volumeOutOfRangeIsRejected() {
        val (engine, fake) = engine()
        assertEquals(
            "Choose a system volume between 0 and 100 percent.",
            engine.handle("volume 150"),
        )
        assertNull(fake.lastCall)
    }

    @Test
    fun volumeUp() {
        val (engine, fake) = engine()
        engine.handle("volume up")
        assertEquals("adjust:up", fake.lastCall)
    }

    @Test
    fun nonCommandReturnsNull() {
        val (engine, _) = engine()
        assertNull(engine.handle("what's the weather like"))
    }

    @Test
    fun opensLatestMessages() {
        val (engine, fake) = engine()
        engine.handle("check my messages")
        assertEquals("openMessages:latest", fake.lastCall)
    }

    @Test
    fun opensChatWithPerson() {
        val (engine, fake) = engine()
        engine.handle("open my chat with Sam")
        assertEquals("openMessages:Sam", fake.lastCall)
    }

    @Test
    fun switchesChatBubble() {
        val (engine, fake) = engine()
        engine.handle("switch to chat bubble 2")
        assertEquals("bubble:2", fake.lastCall)
    }

    @Test
    fun bareOpenStillOpensBella() {
        val (engine, fake) = engine()
        engine.handle("open messenger")
        assertEquals("openApp:messenger", fake.lastCall)
    }
}
