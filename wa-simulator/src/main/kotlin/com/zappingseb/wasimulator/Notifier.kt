package com.zappingseb.wasimulator

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.Person

/**
 * Posts the notifications in the shape a messenger uses: one MessagingStyle notification per chat
 * with the unread messages, all in one group, plus a group summary.
 */
object Notifier {
    const val CHANNEL_ID = "messages"
    const val GROUP_KEY = "com.zappingseb.wasimulator.MESSAGES"
    const val SUMMARY_ID = 1

    private fun manager(context: Context) =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    /** Stable notification id of a chat. Never equal to [SUMMARY_ID]. */
    fun idFor(key: String): Int = key.hashCode().let { if (it == SUMMARY_ID) SUMMARY_ID + 1 else it }

    private fun ensureChannel(context: Context) {
        manager(context).createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.channel_messages),
                NotificationManager.IMPORTANCE_HIGH,
            ),
        )
    }

    fun postChat(context: Context, chat: Chat) {
        val unread = chat.unread
        if (unread.isEmpty()) {
            cancelChat(context, chat.key)
            return
        }
        ensureChannel(context)
        val sender = Person.Builder().setName(chat.name).setKey(chat.key).build()
        val me = Person.Builder().setName(context.getString(R.string.me)).build()
        val style = NotificationCompat.MessagingStyle(me)
        unread.forEach { style.addMessage(it.text, it.ts, sender) }
        val last = unread.last()
        val open = PendingIntent.getActivity(
            context,
            idFor(chat.key),
            ChatActivity.intent(context, chat.key),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_message)
            .setColor(context.getColor(R.color.notification_accent))
            .setContentTitle(chat.name)
            .setContentText(last.text)
            .setStyle(style)
            .setCategory(Notification.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setGroup(GROUP_KEY)
            .setWhen(last.ts)
            .setShowWhen(true)
            .setNumber(unread.size)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        manager(context).notify(idFor(chat.key), notification)
    }

    fun cancelChat(context: Context, key: String) {
        manager(context).cancel(idFor(key))
    }

    /** Posts the group summary, or removes it when no chat has unread messages. */
    fun updateSummary(context: Context, chats: List<Chat>) {
        val unreadChats = chats.filter { it.unread.isNotEmpty() }
        if (unreadChats.isEmpty()) {
            manager(context).cancel(SUMMARY_ID)
            return
        }
        ensureChannel(context)
        val count = unreadChats.sumOf { it.unread.size }
        val text = context.resources.getQuantityString(R.plurals.summary_new_messages, count, count)
        val inbox = NotificationCompat.InboxStyle().setSummaryText(text)
        unreadChats.forEach { inbox.addLine("${it.name}: ${it.unread.last().text}") }
        val open = PendingIntent.getActivity(
            context,
            SUMMARY_ID,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_message)
            .setColor(context.getColor(R.color.notification_accent))
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(text)
            .setStyle(inbox)
            .setCategory(Notification.CATEGORY_MESSAGE)
            .setGroup(GROUP_KEY)
            .setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .setWhen(unreadChats.maxOf { it.unread.last().ts })
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        manager(context).notify(SUMMARY_ID, notification)
    }

    fun cancelAll(context: Context) {
        manager(context).cancelAll()
    }
}
