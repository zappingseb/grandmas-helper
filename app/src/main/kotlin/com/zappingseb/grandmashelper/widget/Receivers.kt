package com.zappingseb.grandmashelper.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle

/** Shared behaviour: redraw on update, on resize and when the language or time zone changes. */
abstract class BaseWidgetReceiver : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetUpdater.update(context, javaClass)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        WidgetUpdater.update(context, javaClass)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == Intent.ACTION_LOCALE_CHANGED) WidgetUpdater.update(context, javaClass)
    }
}

class VoiceWidgetReceiver : BaseWidgetReceiver()
class FamilyWidgetReceiver : BaseWidgetReceiver()
class MessagesWidgetReceiver : BaseWidgetReceiver()
class HelpWidgetReceiver : BaseWidgetReceiver()
