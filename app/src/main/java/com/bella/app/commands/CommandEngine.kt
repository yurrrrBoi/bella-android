package com.bella.app.commands

/**
 * Port of the desktop `core/actions.py` command handling.
 *
 * `handle` returns a short spoken reply when the text is a command, or null
 * when it is not a command (so callers can decide what to do next).
 */
class CommandEngine(private val actions: CommandActions) {

    private val playRe = Regex(
        "^(?:hey\\s+\\w+[,\\s]+)?(?:please\\s+)?play\\s+(.+?)" +
            "(?:\\s+on\\s+(?<platform>youtube|spotify))?[\\s.?!]*$",
        RegexOption.IGNORE_CASE,
    )

    private val mediaRe = Regex(
        "^(?:hey\\s+\\w+[,\\s]+)?(?:please\\s+)?" +
            "(?<action>play|resume|unpause|pause|stop|next|previous|skip|back|change)\\b" +
            "(?:\\s+(?:the|this|that|some|a|an|my|our))?" +
            "(?:\\s+(?:music|song|track|playback|media|spotify|one|tune))?" +
            "(?:\\s+on\\s+spotify)?[\\s.?!]*$",
        RegexOption.IGNORE_CASE,
    )

    private val volumeLevelRe = Regex(
        "^(?:please\\s+)?(?:(?:set|turn|change|adjust)\\s+(?:the\\s+)?volume" +
            "(?:\\s+to)?|volume(?:\\s+to)?)\\s*(?<level>\\d+)\\s*" +
            "(?:%|percent)?[.!?]*$",
        RegexOption.IGNORE_CASE,
    )

    private val volumeAdjustRe = Regex(
        "^(?:please\\s+)?(?:(?<verb>turn|increase|raise|decrease|lower)\\s+" +
            "(?:the\\s+)?volume\\s+(?<direction>up|down)|" +
            "turn\\s+(?<reverseDirection>up|down)\\s+(?:the\\s+)?volume|" +
            "volume\\s+(?<simpleDirection>up|down)|" +
            "(?<action>increase|raise|decrease|lower)\\s+(?:the\\s+)?volume)" +
            "[.!?]*$",
        RegexOption.IGNORE_CASE,
    )

    private val bubbleRe = Regex(
        "^(?:please\\s+)?(?:switch|go|open|change|move)\\s+(?:to\\s+)?(?:the\\s+)?" +
            "(?:chat\\s+)?bubble\\s+(?<index>\\d+)[\\s.?!]*$",
        RegexOption.IGNORE_CASE,
    )

    private val messagesRe = Regex(
        "^(?:please\\s+)?(?:open|show|check|read)\\s+(?:my\\s+)?" +
            "(?:messages?|messenger\\s+messages?|chats?|chat\\s+bubbles?)[\\s.?!]*$",
        RegexOption.IGNORE_CASE,
    )

    private val chatWithRe = Regex(
        "^(?:please\\s+)?(?:open|show|check|read)\\s+(?:the\\s+|my\\s+)?" +
            "(?:messages?|chats?)\\s+(?:with|from)\\s+(?<person>.+?)[\\s.?!]*$",
        RegexOption.IGNORE_CASE,
    )

    private val openRe = Regex(
        "^(?:hey\\s+\\w+[,\\s]+)?(?:please\\s+)?(?:open|launch|start)\\s+" +
            "(?:up\\s+)?(?:the\\s+)?(.+?)(?:\\s+app|\\s+application)?[\\s.?!]*$",
        RegexOption.IGNORE_CASE,
    )

    private val mediaAliases = mapOf(
        "skip" to "next",
        "change" to "next",
        "back" to "previous",
        "unpause" to "resume",
    )

    private val openBellaPhrases = setOf(
        "open", "open bella", "open the bella app", "show bella", "show yourself",
    )

    fun handle(text: String): String? {
        val input = text.trim()
        if (input.isEmpty()) return null

        if (input.lowercase().trimEnd('.', '!', '?') in openBellaPhrases) {
            return actions.openBella()
        }

        volumeLevelRe.matchEntire(input)?.let { match ->
            val level = match.groups["level"]!!.value.toInt()
            if (level !in 0..100) {
                return "Choose a system volume between 0 and 100 percent."
            }
            return actions.setVolume(level)
        }

        volumeAdjustRe.matchEntire(input)?.let { match ->
            val direction = match.groups["direction"]?.value
                ?: match.groups["reverseDirection"]?.value
                ?: match.groups["simpleDirection"]?.value
                ?: if (match.groups["action"]?.value in listOf("increase", "raise")) {
                    "up"
                } else {
                    "down"
                }
            return actions.adjustVolume(direction.lowercase())
        }

        mediaRe.matchEntire(input)?.let { match ->
            val raw = match.groups["action"]!!.value.lowercase()
            return actions.mediaControl(mediaAliases[raw] ?: raw)
        }

        playRe.matchEntire(input)?.let { match ->
            val query = match.groups[1]!!.value.trim()
            val platform = (match.groups["platform"]?.value ?: "spotify").lowercase()
            return actions.playSong(query, platform)
        }

        bubbleRe.matchEntire(input)?.let { match ->
            return actions.switchBubble(match.groups["index"]!!.value.toInt())
        }

        messagesRe.matchEntire(input)?.let {
            return actions.openMessages(null)
        }

        chatWithRe.matchEntire(input)?.let { match ->
            return actions.openMessages(match.groups["person"]!!.value.trim())
        }

        openRe.matchEntire(input)?.let { match ->
            val target = match.groups[1]!!.value.trim()
            val lower = target.lowercase()
            if (lower.startsWith("http://") ||
                lower.startsWith("https://") ||
                lower.startsWith("www.")
            ) {
                return actions.openUrl(target)
            }
            return actions.openApp(target)
        }

        return null
    }
}
