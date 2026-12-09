package com.bella.app.messaging

import android.app.PendingIntent

/**
 * Shared state between the notification listener, the accessibility service
 * and the command engine: recent Messenger conversations and bubble access.
 */
object MessengerBridge {

    data class Conversation(
        val person: String,
        val message: String,
        val at: Long,
        val intent: PendingIntent?,
    )

    private val conversations = LinkedHashMap<String, Conversation>()

    @Volatile
    var accessibility: BellaAccessibilityService? = null

    @Synchronized
    fun update(key: String, conversation: Conversation) {
        conversations[key] = conversation
    }

    @Synchronized
    fun remove(key: String) {
        conversations.remove(key)
    }

    @Synchronized
    fun mostRecent(): Conversation? = conversations.values.maxByOrNull { it.at }

    @Synchronized
    fun find(name: String): Conversation? {
        val needle = name.lowercase().trim()
        if (needle.isEmpty()) return mostRecent()
        return conversations.values
            .filter { it.person.lowercase().let { p -> p == needle || p.startsWith(needle) || p.contains(needle) } }
            .maxByOrNull { it.at }
    }

    fun open(conversation: Conversation): Boolean {
        val intent = conversation.intent ?: return false
        return try {
            intent.send()
            true
        } catch (_: PendingIntent.CanceledException) {
            false
        }
    }

    fun clickBubble(index: Int): Boolean = accessibility?.clickBubble(index) ?: false

    fun bubbleCount(): Int = accessibility?.bubbleCount() ?: 0
}
