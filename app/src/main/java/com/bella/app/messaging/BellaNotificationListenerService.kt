package com.bella.app.messaging

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Watches Messenger notifications so Bella knows who messaged you and can
 * reopen a conversation on request.
 */
class BellaNotificationListenerService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null || sbn.packageName !in SUPPORTED_PACKAGES) return
        val notification = sbn.notification ?: return
        val extras = notification.extras ?: return

        val person = extras.getCharSequence(Notification.EXTRA_TITLE)
            ?.toString()
            ?.trim()
            .orEmpty()
        if (person.isEmpty()) return

        val message = extras.getCharSequence(Notification.EXTRA_TEXT)
            ?.toString()
            ?.trim()
            .orEmpty()

        MessengerBridge.update(
            sbn.key,
            MessengerBridge.Conversation(
                person = person,
                message = message,
                at = sbn.postTime,
                intent = notification.contentIntent,
            ),
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn != null) MessengerBridge.remove(sbn.key)
    }

    companion object {
        val SUPPORTED_PACKAGES = setOf("com.facebook.orca")
    }
}
