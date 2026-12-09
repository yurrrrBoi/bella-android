package com.bella.app.commands

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.view.KeyEvent

/**
 * Android implementation of [CommandActions]: apps become launch intents,
 * media commands become media key events, and volume goes through AudioManager.
 */
class AndroidCommandActions(private val context: Context) : CommandActions {

    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    override fun openApp(name: String): String {
        val manager = context.packageManager
        val needle = name.lowercase().trim()
        if (needle.isEmpty()) return "Tell me which app to open."

        val match = manager.getInstalledApplications(0)
            .asSequence()
            .filter { it.packageName != context.packageName }
            .map { it to manager.getApplicationLabel(it).toString() }
            .filter { (_, label) ->
                val lower = label.lowercase()
                lower == needle || lower.startsWith(needle) || lower.contains(needle)
            }
            .minByOrNull { (_, label) -> label.length }
            ?: return "I couldn't find an app called $name."

        val (app, label) = match
        val launch = manager.getLaunchIntentForPackage(app.packageName)
            ?: return "I found $label, but it wouldn't open."

        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(launch)
            "Opening $label."
        } catch (error: Exception) {
            "I found $label, but it wouldn't open: ${error.message}"
        }
    }

    override fun openUrl(target: String): String {
        val url = if (target.startsWith("http", ignoreCase = true)) target else "https://$target"
        return try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            "Opening $target."
        } catch (error: Exception) {
            "I couldn't open $target."
        }
    }

    override fun playSong(query: String, platform: String): String {
        val encoded = Uri.encode(query)
        val (app, url) = when (platform.lowercase()) {
            "spotify" -> "Spotify" to "https://open.spotify.com/search/$encoded"
            else -> "YouTube" to "https://www.youtube.com/results?search_query=$encoded"
        }
        return try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            "Searching $app for $query."
        } catch (error: Exception) {
            "I couldn't open $app."
        }
    }

    override fun mediaControl(action: String): String {
        val key = when (action.lowercase()) {
            "play", "resume" -> KeyEvent.KEYCODE_MEDIA_PLAY
            "pause" -> KeyEvent.KEYCODE_MEDIA_PAUSE
            "stop" -> KeyEvent.KEYCODE_MEDIA_STOP
            "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "previous" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, key))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, key))

        return when (action.lowercase()) {
            "play", "resume" -> "Playing."
            "pause" -> "Paused."
            "stop" -> "Stopped."
            "next" -> "Skipped to the next track."
            "previous" -> "Went back a track."
            else -> "Done."
        }
    }

    override fun setVolume(level: Int): String {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        audio.setStreamVolume(
            AudioManager.STREAM_MUSIC,
            max * level / 100,
            AudioManager.FLAG_SHOW_UI,
        )
        return "System volume set to ${currentVolumePercent()}%."
    }

    override fun adjustVolume(direction: String): String {
        val adjust = if (direction == "up") AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, adjust, AudioManager.FLAG_SHOW_UI)
        return "System volume adjusted to ${currentVolumePercent()}%."
    }

    override fun openBella(): String = "I'm right here."

    private fun currentVolumePercent(): Int {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        return audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max
    }
}
