package com.bella.app.speech

/**
 * Detects the "Bella" wake phrase in recognized speech and strips it so the
 * rest can be handled as a command.
 */
object WakeWord {
    private val pattern = Regex("\\b(?:hey\\s+)?bella\\b[,\\s]*", RegexOption.IGNORE_CASE)

    fun contains(text: String): Boolean = pattern.containsMatchIn(text)

    fun command(text: String): String = pattern.replace(text, "").trim()
}
