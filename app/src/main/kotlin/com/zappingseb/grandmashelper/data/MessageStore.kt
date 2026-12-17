package com.zappingseb.grandmashelper.data

import android.content.Context
import android.util.Log
import com.zappingseb.grandmashelper.core.ChatMessage
import com.zappingseb.grandmashelper.core.MessageLog
import com.zappingseb.grandmashelper.widget.WidgetUpdater
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException

/** The last received messages, kept in one small JSON file. */
object MessageStore {
    private const val TAG = "MessageStore"
    private val lock = Any()
    private var cache: List<ChatMessage>? = null

    private fun file(context: Context) = File(context.applicationContext.filesDir, "messages.json")

    fun load(context: Context): List<ChatMessage> = synchronized(lock) {
        cache ?: read(context).also { cache = it }
    }

    /** Applies [change]; writes and refreshes the widget only when something changed. */
    fun update(context: Context, change: (List<ChatMessage>) -> List<ChatMessage>) {
        val changed = synchronized(lock) {
            val before = cache ?: read(context)
            val after = change(before)
            cache = after
            if (after != before) {
                write(context, after)
                true
            } else {
                false
            }
        }
        if (changed) WidgetUpdater.updateMessages(context.applicationContext)
    }

    fun add(context: Context, incoming: List<ChatMessage>) {
        if (incoming.isNotEmpty()) update(context) { MessageLog.merge(it, incoming) }
    }

    private fun read(context: Context): List<ChatMessage> {
        val f = file(context)
        if (!f.exists()) return emptyList()
        return try {
            val array = JSONArray(f.readText())
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                ChatMessage(
                    app = o.getString("app"),
                    sender = o.getString("sender"),
                    group = if (o.isNull("group")) null else o.getString("group"),
                    text = o.getString("text"),
                    timestamp = o.getLong("timestamp"),
                    unread = o.optBoolean("unread", false),
                    notificationKey = if (o.isNull("key")) null else o.getString("key"),
                    exactTime = o.optBoolean("exactTime", true),
                )
            }
        } catch (e: JSONException) {
            Log.w(TAG, "Message file is unreadable, starting empty", e)
            emptyList()
        } catch (e: IOException) {
            Log.w(TAG, "Message file cannot be read", e)
            emptyList()
        }
    }

    private fun write(context: Context, messages: List<ChatMessage>) {
        val array = JSONArray()
        messages.forEach { m ->
            array.put(
                JSONObject()
                    .put("app", m.app)
                    .put("sender", m.sender)
                    .put("group", m.group ?: JSONObject.NULL)
                    .put("text", m.text)
                    .put("timestamp", m.timestamp)
                    .put("unread", m.unread)
                    .put("key", m.notificationKey ?: JSONObject.NULL)
                    .put("exactTime", m.exactTime),
            )
        }
        try {
            val target = file(context)
            val tmp = File(target.parentFile, target.name + ".tmp")
            tmp.writeText(array.toString())
            if (!tmp.renameTo(target)) Log.w(TAG, "Could not replace the message file")
        } catch (e: IOException) {
            Log.w(TAG, "Message file cannot be written", e)
        }
    }
}
