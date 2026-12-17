package com.zappingseb.grandmashelper.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.RemoteViews
import com.zappingseb.grandmashelper.BuildConfig
import com.zappingseb.grandmashelper.R
import com.zappingseb.grandmashelper.actions.CallActivity
import com.zappingseb.grandmashelper.actions.ChatActivity
import com.zappingseb.grandmashelper.actions.EXTRA_APP
import com.zappingseb.grandmashelper.actions.EXTRA_CONTACT_ID
import com.zappingseb.grandmashelper.actions.EXTRA_CONVERSATION
import com.zappingseb.grandmashelper.actions.HelpActivity
import com.zappingseb.grandmashelper.core.ChatMessage
import com.zappingseb.grandmashelper.actions.Launchers
import com.zappingseb.grandmashelper.core.HelpTarget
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
    private const val TAG = "WidgetUpdater"

    /** Debug builds only: width and height in dp to lay the family widget out for, see [debugFamilySize]. */
    @Volatile
    private var debugFamilySize: Pair<Int, Int>? = null

    @Volatile
    private var debugFamilyContacts = 0

    /**
     * Debug builds only: draws the family widget as if the launcher had given it [widthDp] x
     * [heightDp] and only the first [contacts] people (0: all), to check the small sizes without
     * resizing it by hand. A size of 0 restores the real one.
     */
    fun debugFamilySize(context: Context, widthDp: Int, heightDp: Int, contacts: Int) {
        if (!BuildConfig.DEBUG) return
        debugFamilyContacts = contacts.coerceIn(0, SettingsStore.MAX_CONTACTS)
        debugFamilySize = if (widthDp > 0 && heightDp > 0) widthDp to heightDp else null
        val manager = AppWidgetManager.getInstance(context) ?: return
        for (id in manager.getAppWidgetIds(ComponentName(context, FamilyWidgetReceiver::class.java))) {
            val views = family(context, manager.getAppWidgetOptions(id))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val forced = debugFamilySize
                if (forced != null) {
                    views.setViewLayoutWidth(R.id.widget_root, forced.first.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
                    views.setViewLayoutHeight(R.id.widget_root, forced.second.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
                } else {
                    val fill = ViewGroup.LayoutParams.MATCH_PARENT.toFloat()
                    views.setViewLayoutWidth(R.id.widget_root, fill, TypedValue.COMPLEX_UNIT_PX)
                    views.setViewLayoutHeight(R.id.widget_root, fill, TypedValue.COMPLEX_UNIT_PX)
                }
            }
            manager.updateAppWidget(id, views)
        }
    }

    enum class Kind { VOICE, HELP, FAMILY, MESSAGES }

    /** Called after every widget update, on any thread; the app's own home screen redraws then. */
    @Volatile
    var onChange: (() -> Unit)? = null

    /** The views of one widget for a place of [widthDp] x [heightDp], to show outside a launcher. */
    fun build(context: Context, kind: Kind, widthDp: Int, heightDp: Int): RemoteViews {
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, widthDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, widthDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, heightDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, heightDp)
        }
        return when (kind) {
            Kind.VOICE -> voice(context, options)
            Kind.HELP -> help(context, options)
            Kind.FAMILY -> family(context, options)
            Kind.MESSAGES -> messages(context, options)
        }
    }

    fun updateAll(context: Context) {
        update(context, VoiceWidgetReceiver::class.java)
        update(context, FamilyWidgetReceiver::class.java)
        update(context, MessagesWidgetReceiver::class.java)
        update(context, HelpWidgetReceiver::class.java)
    }

    fun updateMessages(context: Context) = update(context, MessagesWidgetReceiver::class.java)

    fun update(context: Context, provider: Class<out AppWidgetProvider>) {
        onChange?.invoke()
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
        val ready = Launchers.helpTarget(context, settings) != HelpTarget.None
        val title =
            if (name.isEmpty()) context.getString(R.string.widget_help_title_generic)
            else context.getString(R.string.widget_help_title, name)
        val subtitle = when {
            !ready -> context.getString(R.string.widget_help_setup)
            name.isEmpty() -> context.getString(R.string.widget_help_subtitle_generic)
            else -> context.getString(R.string.widget_help_subtitle, name)
        }
        val fontScale = context.resources.configuration.fontScale
        val layout = WidgetSizes.help(
            widthDp = widthDp(context, options),
            heightDp = heightDp(context, options),
            title = title,
            subtitle = subtitle,
            fontScale = fontScale,
            measure = textMeasure(fontScale),
        )
        return RemoteViews(context.packageName, R.layout.widget_help).apply {
            limitBarHeight(context, this, options)
            setTextViewText(R.id.help_title, title)
            setTextViewTextSize(R.id.help_title, TypedValue.COMPLEX_UNIT_SP, layout.titleSp.toFloat())
            setInt(R.id.help_title, "setMaxLines", layout.titleLines)
            setTextViewText(R.id.help_subtitle, subtitle)
            setViewVisibility(R.id.help_subtitle, if (layout.showSubtitle) View.VISIBLE else View.GONE)
            setOnClickPendingIntent(R.id.widget_root, activity(context, Intent(context, HelpActivity::class.java), "help"))
        }
    }

    /** Measures like the widget's TextViews: text size 1 px per dp, so widths come out in dp. */
    private fun textMeasure(fontScale: Float): WidgetSizes.TextMeasure {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        return WidgetSizes.TextMeasure { text, sp, isMedium ->
            paint.typeface = if (isMedium) medium else Typeface.DEFAULT
            paint.textSize = sp * fontScale
            paint.measureText(text)
        }
    }

    private fun family(context: Context, options: Bundle): RemoteViews {
        val limit = if (debugFamilyContacts > 0) debugFamilyContacts else SettingsStore.MAX_CONTACTS
        val contacts = SettingsStore(context).load().contacts.take(limit)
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

        val forced = debugFamilySize
        val widthDp = forced?.first ?: widthDp(context, options)
        val heightDp = forced?.second ?: heightDp(context, options)
        val layout = WidgetSizes.family(widthDp, heightDp, contacts.size)
        if (BuildConfig.DEBUG) Log.d(TAG, "family ${widthDp}x$heightDp dp, ${contacts.size} contacts: $layout")
        views.setViewVisibility(R.id.family_title, if (layout.showTitle) View.VISIBLE else View.GONE)
        val padding = dp(context, if (layout.showTitle) WidgetSizes.FAMILY_PADDING else WidgetSizes.FAMILY_PADDING_NO_TITLE)
        views.setViewPadding(R.id.widget_root, padding, padding, padding, padding)
        contacts.chunked(layout.columns).take(layout.rows).forEach { cells ->
            val row = RemoteViews(context.packageName, R.layout.widget_family_row)
            cells.forEach { contact -> row.addView(R.id.family_row, card(context, contact, layout)) }
            repeat(layout.columns - cells.size) {
                row.addView(R.id.family_row, RemoteViews(context.packageName, R.layout.widget_family_spacer))
            }
            views.addView(R.id.family_rows, row)
        }
        return views
    }

    private fun card(context: Context, contact: FamilyContact, layout: WidgetSizes.FamilyLayout): RemoteViews {
        val resource = when (layout.tier) {
            WidgetSizes.CardTier.FULL -> R.layout.widget_family_card
            WidgetSizes.CardTier.COMPACT -> R.layout.widget_family_card_compact
            WidgetSizes.CardTier.STACKED -> R.layout.widget_family_card_stacked
            WidgetSizes.CardTier.SLIM -> R.layout.widget_family_card_slim
            WidgetSizes.CardTier.MINI -> R.layout.widget_family_card_mini
        }
        return RemoteViews(context.packageName, resource).apply {
            setTextViewText(R.id.card_name, contact.displayName)
            when {
                layout.tier == WidgetSizes.CardTier.SLIM -> Unit // has no photo
                layout.showPhoto ->
                    setImageViewBitmap(R.id.card_photo, Avatars.forContact(context, contact, dp(context, layout.tier.photo)))
                else -> setViewVisibility(R.id.card_photo, View.GONE)
            }
            // A button without label keeps its icon and its content description.
            if (layout.buttons == WidgetSizes.ButtonStyle.ICONS) setViewVisibility(R.id.card_call_label, View.GONE)
            if (layout.buttons != WidgetSizes.ButtonStyle.LABELS) setViewVisibility(R.id.card_whatsapp_label, View.GONE)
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && WidgetSizes.limitsBarHeight(heightDp(context, options))) {
            views.setViewLayoutHeight(R.id.widget_root, WidgetSizes.BAR_HEIGHT.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
        }
    }

    private fun heightDp(context: Context, options: Bundle): Int {
        val portrait = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        return options.getInt(
            if (portrait) AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,
            0,
        )
    }

    private fun widthDp(context: Context, options: Bundle): Int {
        val portrait = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        return options.getInt(
            if (portrait) AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,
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
