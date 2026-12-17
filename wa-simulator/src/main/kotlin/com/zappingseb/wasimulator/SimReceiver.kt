package com.zappingseb.wasimulator

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Scripting entry point for tests:
 *
 * adb shell am broadcast -n com.zappingseb.wasimulator/.SimReceiver \
 *   -a com.zappingseb.wasimulator.RECEIVE --es from "Anna" --es phone "+491515550102" --es text "Hallo Oma"
 *
 * Optional: --el ts <epoch millis>. Action com.zappingseb.wasimulator.CLEAR removes all chats
 * and notifications.
 */
class SimReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_RECEIVE -> {
                val phone = intent.getStringExtra(EXTRA_PHONE)?.trim().orEmpty()
                val from = intent.getStringExtra(EXTRA_FROM)?.trim().orEmpty().ifEmpty { phone }
                val text = intent.getStringExtra(EXTRA_TEXT).orEmpty()
                if (from.isEmpty() || text.isEmpty()) {
                    Log.w(TAG, "RECEIVE ignored: needs --es from <name> (or phone) and --es text <text>")
                    return
                }
                val ts = intent.getLongExtra(EXTRA_TS, 0L).takeIf { it > 0L }
                    ?: intent.getStringExtra(EXTRA_TS)?.toLongOrNull()
                    ?: System.currentTimeMillis()
                val chat = ChatStore.receive(context, from, phone, text, ts)
                Log.i(TAG, "Received message for chat ${chat.key}")
            }
            ACTION_CLEAR -> {
                ChatStore.clear(context)
                Log.i(TAG, "Cleared all chats")
            }
            else -> Log.w(TAG, "Unknown action ${intent.action}")
        }
    }

    companion object {
        private const val TAG = "WaSimReceiver"
        const val ACTION_RECEIVE = "com.zappingseb.wasimulator.RECEIVE"
        const val ACTION_CLEAR = "com.zappingseb.wasimulator.CLEAR"
        const val EXTRA_FROM = "from"
        const val EXTRA_PHONE = "phone"
        const val EXTRA_TEXT = "text"
        const val EXTRA_TS = "ts"
    }
}
