package com.zappingseb.grandmashelper.notifications

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.zappingseb.grandmashelper.core.ChatMessage
import com.zappingseb.grandmashelper.core.MessageLog
import com.zappingseb.grandmashelper.core.NotificationFilter
import com.zappingseb.grandmashelper.data.MessageStore
import com.zappingseb.grandmashelper.widget.WidgetUpdater

/** Collects incoming WhatsApp messages from their notifications. Nothing leaves the device. */
class WhatsAppNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        val active = try {
            activeNotifications.orEmpty()
        } catch (e: SecurityException) {
            emptyArray()
        }
        val incoming = active.flatMap { extractMessages(it) }
        val keys = active.map { it.key }.toSet()
        MessageStore.update(this) { MessageLog.syncWithActiveNotifications(MessageLog.merge(it, incoming), keys) }
        WidgetUpdater.updateMessages(this)
    }

    override fun onListenerDisconnected() {
        WidgetUpdater.updateMessages(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        MessageStore.add(this, extractMessages(sbn))
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null || sbn.packageName !in NotificationFilter.MESSENGER_PACKAGES) return
        MessageStore.update(this) { MessageLog.markNotificationRemoved(it, sbn.key) }
    }

    companion object {
        fun isEnabled(context: Context): Boolean =
            NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

        fun component(context: Context) = ComponentName(context, WhatsAppNotificationListener::class.java)

        internal fun extractMessages(sbn: StatusBarNotification): List<ChatMessage> {
            val n = sbn.notification ?: return emptyList()
            val extras = n.extras ?: return emptyList()
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
            val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
            val styleMessages = style?.messages.orEmpty()
            val accepted = NotificationFilter.isMessageNotification(
                packageName = sbn.packageName,
                isGroupSummary = n.flags and Notification.FLAG_GROUP_SUMMARY != 0,
                isOngoing = n.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE) != 0,
                category = n.category,
                hasMessagingStyle = styleMessages.isNotEmpty(),
                title = title,
                text = text,
            )
            if (!accepted) return emptyList()

            if (styleMessages.isEmpty()) {
                // Old style notification: one message, the title is the sender ("Anna" or "Anna @ Family").
                return listOf(
                    ChatMessage(
                        app = sbn.packageName,
                        sender = title.orEmpty(),
                        group = null,
                        text = text.orEmpty(),
                        timestamp = if (n.`when` > 0) n.`when` else sbn.postTime,
                        notificationKey = sbn.key,
                        exactTime = false,
                    ),
                )
            }

            val conversationTitle = style?.conversationTitle?.toString()?.trim()
            val isGroup = style?.isGroupConversation == true
            val group = if (isGroup) conversationTitle?.takeIf { it.isNotEmpty() } ?: title else null
            // Messages without a person are the tablet owner's own quick replies - unless the
            // messenger never sets persons, in which case the title names the sender.
            val anyPerson = styleMessages.any { !it.person?.name.isNullOrBlank() }
            return styleMessages.mapNotNull { m ->
                val person = m.person?.name?.toString()?.trim()
                val sender = when {
                    !person.isNullOrEmpty() -> person
                    anyPerson -> return@mapNotNull null
                    isGroup -> return@mapNotNull null
                    else -> conversationTitle?.takeIf { it.isNotEmpty() } ?: title
                }
                val body = m.text?.toString()?.trim()
                if (sender.isNullOrEmpty() || body.isNullOrEmpty()) return@mapNotNull null
                ChatMessage(
                    app = sbn.packageName,
                    sender = sender,
                    group = group?.takeIf { !it.equals(sender, ignoreCase = true) },
                    text = body,
                    timestamp = if (m.timestamp > 0) m.timestamp else sbn.postTime,
                    notificationKey = sbn.key,
                    exactTime = m.timestamp > 0,
                )
            }
        }
    }
}
