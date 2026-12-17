package com.zappingseb.grandmashelper.core

/** One received chat message as shown in the "last messages" widget. */
data class ChatMessage(
    /** Messenger package that posted the notification. */
    val app: String,
    /** Name of the person who wrote the message. */
    val sender: String,
    /** Group chat title, or `null` for a one-to-one chat. */
    val group: String?,
    val text: String,
    val timestamp: Long,
    val unread: Boolean = true,
    /** Key of the status bar notification that carried it; used to clear the unread dot. */
    val notificationKey: String? = null,
    /** False when the messenger gave no per-message time and [timestamp] is only the post time. */
    val exactTime: Boolean = true,
) {
    val displaySender: String get() = if (group.isNullOrBlank()) sender else "$sender @ $group"
    val conversation: String get() = if (group.isNullOrBlank()) sender else group
}

/**
 * Pure list logic for the message history: messengers re-post a notification with all
 * messages collected so far, so the same message arrives many times.
 */
object MessageLog {
    const val MAX_MESSAGES = 50

    private fun norm(s: String?) = s.orEmpty().trim().lowercase()

    fun isSame(a: ChatMessage, b: ChatMessage): Boolean {
        if (a.app != b.app || norm(a.conversation) != norm(b.conversation)) return false
        if (norm(a.sender) != norm(b.sender) || a.text.trim() != b.text.trim()) return false
        if (a.exactTime && b.exactTime) return a.timestamp == b.timestamp
        // Without a reliable time: the same text from the same notification is a re-post.
        return a.notificationKey != null && a.notificationKey == b.notificationKey
    }

    /**
     * Adds [incoming] to [existing] without duplicates.
     * @return newest first, at most [max] entries
     */
    fun merge(existing: List<ChatMessage>, incoming: List<ChatMessage>, max: Int = MAX_MESSAGES): List<ChatMessage> {
        val result = existing.toMutableList()
        for (message in incoming) {
            if (message.text.isBlank() || message.sender.isBlank()) continue
            val index = result.indexOfFirst { isSame(it, message) }
            if (index < 0) {
                result.add(message)
            } else if (result[index].notificationKey != message.notificationKey) {
                // Same message carried by a newer notification: remember the new key, keep read state.
                result[index] = result[index].copy(notificationKey = message.notificationKey)
            }
        }
        return result.sortedByDescending { it.timestamp }.take(max)
    }

    /** The notification is gone (read in the messenger or swiped away). */
    fun markNotificationRemoved(messages: List<ChatMessage>, notificationKey: String): List<ChatMessage> =
        messages.map { if (it.unread && it.notificationKey == notificationKey) it.copy(unread = false) else it }

    /** Clears dots of every message whose notification is no longer shown. */
    fun syncWithActiveNotifications(messages: List<ChatMessage>, activeKeys: Set<String>): List<ChatMessage> =
        messages.map { if (it.unread && it.notificationKey !in activeKeys) it.copy(unread = false) else it }

    /** The chat was opened from the widget. */
    fun markConversationRead(messages: List<ChatMessage>, app: String?, conversation: String): List<ChatMessage> =
        messages.map {
            val sameApp = app == null || it.app == app
            if (it.unread && sameApp && norm(it.conversation) == norm(conversation)) it.copy(unread = false) else it
        }
}

/** Decides which status bar notifications are chat messages at all. */
object NotificationFilter {
    val MESSENGER_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b", "com.zappingseb.wasimulator")

    fun isMessageNotification(
        packageName: String,
        isGroupSummary: Boolean,
        isOngoing: Boolean,
        category: String?,
        hasMessagingStyle: Boolean,
        title: String?,
        text: String?,
    ): Boolean {
        if (packageName !in MESSENGER_PACKAGES) return false
        if (isGroupSummary || isOngoing) return false
        // Calls, backups, "checking for new messages" etc. use other categories or none.
        if (category != null && category != "msg") return false
        if (category == null && !hasMessagingStyle) return false
        return hasMessagingStyle || (!title.isNullOrBlank() && !text.isNullOrBlank())
    }
}
