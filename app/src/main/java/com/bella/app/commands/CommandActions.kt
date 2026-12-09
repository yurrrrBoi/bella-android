package com.bella.app.commands

/**
 * Platform actions the command engine can invoke. The Android implementation
 * wires these to intents, media controls and volume; tests provide a fake.
 */
interface CommandActions {
    fun openApp(name: String): String
    fun openUrl(target: String): String
    fun playSong(query: String, platform: String): String
    fun mediaControl(action: String): String
    fun setVolume(level: Int): String
    fun adjustVolume(direction: String): String
    fun openBella(): String
    fun openMessages(person: String?): String
    fun switchBubble(index: Int): String
}
