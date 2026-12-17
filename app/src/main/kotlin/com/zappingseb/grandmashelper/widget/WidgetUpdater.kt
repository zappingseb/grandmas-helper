package com.zappingseb.grandmashelper.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.zappingseb.grandmashelper.R
import com.zappingseb.grandmashelper.actions.CallActivity
import com.zappingseb.grandmashelper.actions.ChatActivity
import com.zappingseb.grandmashelper.actions.EXTRA_APP
import com.zappingseb.grandmashelper.actions.EXTRA_CONTACT_ID
import com.zappingseb.grandmashelper.actions.EXTRA_CONVERSATION
import com.zappingseb.grandmashelper.actions.HelpActivity
import com.zappingseb.grandmashelper.core.ChatMessage
import com.zappingseb.grandmashelper.core.MeetLink
import com.zappingseb.grandmashelper.core.MessageTimeFormatter
import com.zappingseb.grandmashelper.core.WidgetSizes
import com.zappingseb.grandmashelper.data.FamilyContact
import com.zappingseb.grandmashelper.data.MessageStore
import com.zappingseb.grandmashelper.data.SettingsStore
import com.zappingseb.grandmashelper.notifications.WhatsAppNotificationListener
import com.zappingseb.grandmashelper.settings.SettingsActivity
import com.zappingseb.grandmashelper.voice.VoiceActivity

/** Builds the RemoteViews of all four widgets and pushes them to the home screen. */
object WidgetUpdater {
    fun updateAll(context: Context) {
        update(context, VoiceWidgetReceiver::class.java)
        update(context, FamilyWidgetReceiver::class.java)
        update(context, MessagesWidgetReceiver::class.java)
        update(context, HelpWidgetReceiver::class.java)
    }

    fun updateMessages(context: Context) = update(context, MessagesWidgetReceiver::class.java)

    fun update(context: Context, provider: Class<out AppWidgetProvider>) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val ids = manager.getAppWidgetIds(ComponentName(context, provider))
        for (id in ids) {
            val options = manager.getAppWidgetOptions(id)
            val views = when (provider) {
                VoiceWidgetReceiver::class.java -> voice(context, options)
                FamilyWidgetReceiver::class.java -> family(context, options)
                MessagesWidgetReceiver::class.java -> messages(context, options)
                else -> help(context, options)
            }
            manager.updateAppWidget(id, views)
        }
    }

    fun hasWidget(context: Context, provider: Class<out AppWidgetProvider>): Boolean {
        val manager = AppWidgetManager.getInstance(context) ?: return false
        return manager.getAppWidgetIds(ComponentName(context, provider)).isNotEmpty()
    }

    // --- builders -------------------------------------------------------------------------

    private fun voice(context: Context, options: Bundle): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_voice).apply {
            limitBarHeight(context, this, options)
            setOnClickPendingIntent(R.id.widget_root, activity(context, Intent(context, VoiceActivity::class.java), "voice"))
        }

    private fun help(context: Context, options: Bundle): RemoteViews {
        val settings = SettingsStore(context).load()
        val name = settings.helperName.trim()
        val ready = MeetLink.isValid(settings.meetLink)
        return RemoteViews(context.packageName, R.layout.widget_help).apply {
            limitBarHeight(context, this, options)
            setTextViewText(
                R.id.help_title,
                if (name.isEmpty()) context.getString(R.string.widget_help_title_generic)
                else context.getString(R.string.widget_help_title, name),
            )
            setTextViewText(
                R.id.help_subtitle,
                when {
                    !ready -> context.getString(R.string.widget_help_setup)
                    name.isEmpty() -> context.getString(R.string.widget_help_subtitle_generic)
                    else -> context.getString(R.string.widget_help_subtitle, name)
                },
            )
            setOnClickPendingIntent(R.id.widget_root, activity(context, Intent(context, HelpActivity::class.java), "help"))
        }
    }

    private fun family(context: Context, options: Bundle): RemoteViews {
        val contacts = SettingsStore(context).load().contacts.take(SettingsStore.MAX_CONTACTS)
        val views = RemoteViews(context.packageName, R.layout.widget_family)
        views.removeAllViews(R.id.family_rows)
        if (contacts.isEmpty()) {
            views.setViewVisibility(R.id.family_rows, View.GONE)
            views.setViewVisibility(R.id.family_empty, View.VISIBLE)
            views.setOnClickPendingIntent(R.id.family_empty, settingsIntent(context))
            return views
        }
        views.setViewVisibility(R.id.family_rows, View.VISIBLE)
        views.setViewVisibility(R.id.family_empty, View.GONE)

        val layout = WidgetSizes.family(heightDp(context, options), contacts.size)
        val cardLayout = if (layout.compact) R.layout.widget_family_card_compact else R.layout.widget_family_card
        val photoPx = dp(context, if (layout.compact) 64 else 104)
        contacts.chunked(2).take(layout.rows).forEach { pair ->
            val row = RemoteViews(context.packageName, R.layout.widget_family_row)
            pair.forEach { contact -> row.addView(R.id.family_row, card(context, contact, cardLayout, photoPx)) }
            if (pair.size == 1 && contacts.size > 1) {
                row.addView(R.id.family_row, RemoteViews(context.packageName, R.layout.widget_family_spacer))
            }
            views.addView(R.id.family_rows, row)
        }
        return views
    }

    private fun card(context: Context, contact: FamilyContact, layout: Int, photoPx: Int): RemoteViews =
        RemoteViews(context.packageName, layout).apply {
            setTextViewText(R.id.card_name, contact.displayName)
            setImageViewBitmap(R.id.card_photo, Avatars.forContact(context, contact, photoPx))
            setOnClickPendingIntent(
                R.id.card_call,
                activity(
                    context,
                    Intent(context, CallActivity::class.java).putExtra(EXTRA_CONTACT_ID, contact.id),
                    "call/${contact.id}",
                ),
            )
            setOnClickPendingIntent(
                R.id.card_whatsapp,
                activity(
                    context,
                    Intent(context, ChatActivity::class.java).putExtra(EXTRA_CONTACT_ID, contact.id),
                    "chat/${contact.id}",
                ),
            )
            setContentDescription(R.id.card_call, "${context.getString(R.string.widget_call)}: ${contact.displayName}")
            setContentDescription(R.id.card_whatsapp, "${context.getString(R.string.widget_whatsapp)}: ${contact.displayName}")
        }

    private fun messages(context: Context, options: Bundle): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_messages)
        views.removeAllViews(R.id.messages_rows)
        val enabled = WhatsAppNotificationListener.isEnabled(context)
        val rows = WidgetSizes.messageRows(heightDp(context, options))
        val list = if (enabled) MessageStore.load(context).take(rows) else emptyList()
        if (list.isEmpty()) {
            views.setViewVisibility(R.id.messages_rows, View.GONE)
            views.setViewVisibility(R.id.messages_empty, View.VISIBLE)
            views.setTextViewText(
                R.id.messages_empty,
                context.getString(if (enabled) R.string.widget_messages_empty else R.string.widget_messages_setup),
            )
            views.setOnClickPendingIntent(
                R.id.messages_empty,
                if (enabled) activity(context, Intent(context, ChatActivity::class.java), "messenger") else settingsIntent(context),
            )
            return views
        }
        views.setViewVisibility(R.id.messages_rows, View.VISIBLE)
        views.setViewVisibility(R.id.messages_empty, View.GONE)

        val contacts = SettingsStore(context).load().contacts
        val formatter = MessageTimeFormatter(
            yesterdayLabel = context.getString(R.string.yesterday),
            locale = context.resources.configuration.locales[0],
        )
        val now = System.currentTimeMillis()
        val avatarPx = dp(context, 52)
        list.forEachIndexed { index, message ->
            views.addView(R.id.messages_rows, messageRow(context, message, contacts, formatter, now, avatarPx, index))
        }
        return views
    }

    private fun messageRow(
        context: Context,
        message: ChatMessage,
        contacts: List<FamilyContact>,
        formatter: MessageTimeFormatter,
        now: Long,
        avatarPx: Int,
        index: Int,
    ): RemoteViews {
        val contact = SettingsStore.findBySenderName(contacts, message.sender)
        val intent = Intent(context, ChatActivity::class.java)
            .putExtra(EXTRA_CONVERSATION, message.conversation)
            .putExtra(EXTRA_APP, message.app)
        // A group message opens the messenger; a personal one opens the chat with that person.
        if (contact != null && message.group == null) intent.putExtra(EXTRA_CONTACT_ID, contact.id)
        return RemoteViews(context.packageName, R.layout.widget_message_row).apply {
            setTextViewText(R.id.message_sender, message.displaySender)
            setTextViewText(R.id.message_text, message.text)
            setTextViewText(R.id.message_time, formatter.format(message.timestamp, now))
            setViewVisibility(R.id.message_unread, if (message.unread) View.VISIBLE else View.GONE)
            setImageViewBitmap(
                R.id.message_avatar,
                if (contact != null) Avatars.forContact(context, contact, avatarPx) else Avatars.initial(message.sender, avatarPx),
            )
            setOnClickPendingIntent(R.id.message_row, activity(context, intent, "message/$index/${message.timestamp}"))
        }
    }

    // --- helpers --------------------------------------------------------------------------

    /** The two bar widgets keep the designed height of 106 dp when the launcher cell is taller. */
    private fun limitBarHeight(context: Context, views: RemoteViews, options: Bundle) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && heightDp(context, options) > 122) {
            views.setViewLayoutHeight(R.id.widget_root, 106f, TypedValue.COMPLEX_UNIT_DIP)
        }
    }

    private fun heightDp(context: Context, options: Bundle): Int {
        val portrait = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        return options.getInt(
            if (portrait) AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,
            0,
        )
    }

    private fun dp(context: Context, value: Int): Int = (value * context.resources.displayMetrics.density).toInt()

    private fun settingsIntent(context: Context): PendingIntent =
        activity(context, Intent(context, SettingsActivity::class.java), "settings")

    /** The data URI makes every PendingIntent distinct; extras alone would be shared. */
    private fun activity(context: Context, intent: Intent, key: String): PendingIntent {
        intent.data = Uri.parse("grandmashelper://widget/$key")
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
