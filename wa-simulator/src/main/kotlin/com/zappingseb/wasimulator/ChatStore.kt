package com.zappingseb.wasimulator

import android.content.Context
import android.util.Log
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONException

/**
 * Process-wide chat state, persisted as JSON in the app's files dir. The file is tiny (test tool),
 * so it is read and written synchronously.
 */
object ChatStore {
    private const val TAG = "WaSimStore"
    private const val FILE_NAME = "chats.json"

    private val state = MutableStateFlow<List<Chat>>(emptyList())
    val chats: StateFlow<List<Chat>> = state.asStateFlow()

    private var file: File? = null

    /** Key of the chat currently visible on screen: its incoming messages count as read at once. */
    @Volatile
    var activeKey: String? = null

    @Synchronized
    fun init(context: Context) {
        if (file != null) return
        val f = File(context.applicationContext.filesDir, FILE_NAME)
        file = f
        if (!f.exists()) return
        try {
            state.value = ChatJson.decode(f.readText())
        } catch (e: JSONException) {
            Log.e(TAG, "Chat file is not readable, starting with no chats", e)
        } catch (e: IOException) {
            Log.e(TAG, "Chat file is not readable, starting with no chats", e)
        }
    }

    private fun commit(chats: List<Chat>) {
        state.value = chats
        try {
            file?.writeText(ChatJson.encode(chats))
        } catch (e: IOException) {
            Log.e(TAG, "Could not save chats", e)
        }
    }

    fun get(key: String): Chat? = state.value.firstOrNull { it.key == key }

    @Synchronized
    fun receive(context: Context, from: String, phone: String?, text: String, ts: Long): Chat {
        init(context)
        val existing = ChatLogic.find(state.value, from, phone)
        val visible = existing != null && existing.key == activeKey
        val (list, chat) = ChatLogic.receive(state.value, from, phone, text, ts, unread = !visible)
        commit(list)
        if (!visible) {
            Notifier.postChat(context, chat)
            Notifier.updateSummary(context, list)
        }
        return chat
    }

    @Synchronized
    fun ensure(context: Context, name: String, phone: String?): Chat {
        init(context)
        val (list, chat) = ChatLogic.ensure(state.value, name, phone)
        if (list !== state.value) commit(list)
        return chat
    }

    @Synchronized
    fun send(context: Context, key: String, text: String) {
        init(context)
        commit(ChatLogic.send(state.value, key, text, System.currentTimeMillis()))
    }

    /** Marks the chat as read and removes its notification (a listener sees the removal). */
    @Synchronized
    fun markRead(context: Context, key: String) {
        init(context)
        val list = ChatLogic.markRead(state.value, key)
        if (list != state.value) commit(list)
        Notifier.cancelChat(context, key)
        Notifier.updateSummary(context, list)
    }

    @Synchronized
    fun clear(context: Context) {
        init(context)
        commit(emptyList())
        Notifier.cancelAll(context)
    }
}
