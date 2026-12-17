package com.zappingseb.wasimulator

import java.net.URLDecoder
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

/** One message of a simulated chat. [unread] is only meaningful for incoming messages. */
data class Message(
    val text: String,
    val ts: Long,
    val incoming: Boolean,
    val unread: Boolean = false,
)

/** A simulated chat. [key] is the normalized phone number, or "name:<lowercase name>" without one. */
data class Chat(
    val key: String,
    val name: String,
    val phone: String,
    val messages: List<Message> = emptyList(),
) {
    val unread: List<Message> get() = messages.filter { it.incoming && it.unread }
    val lastTs: Long get() = messages.lastOrNull()?.ts ?: 0L
}

object PhoneNumbers {
    private const val MIN_SUFFIX_MATCH = 7

    /** Digits only, without leading zeros: "+49 151 555" and "0049151555" both give "49151555". */
    fun normalize(raw: String?): String =
        raw.orEmpty().filter { it in '0'..'9' }.trimStart('0')

    /**
     * True if both numbers are the same after [normalize]. A national number also matches the
     * international form of the same number ("0151 5550102" and "+49 151 5550102").
     */
    fun matches(a: String?, b: String?): Boolean {
        val x = normalize(a)
        val y = normalize(b)
        if (x.isEmpty() || y.isEmpty()) return false
        if (x == y) return true
        val (short, long) = if (x.length <= y.length) x to y else y to x
        return short.length >= MIN_SUFFIX_MATCH && long.endsWith(short)
    }

    /** Extracts the normalized number from "https://wa.me/<digits>" or "whatsapp://send?phone=<digits>". */
    fun fromLink(link: String?): String? {
        val l = link?.trim().orEmpty()
        val raw = when {
            l.startsWith("https://wa.me/", ignoreCase = true) ->
                l.substring("https://wa.me/".length).substringBefore('?').substringBefore('/')
            l.startsWith("whatsapp://send", ignoreCase = true) ->
                l.substringAfter('?', "").substringBefore('#').split('&')
                    .firstOrNull { it.startsWith("phone=") }?.substringAfter('=')
            else -> null
        } ?: return null
        val decoded = try {
            URLDecoder.decode(raw, "UTF-8")
        } catch (_: IllegalArgumentException) {
            raw
        }
        return normalize(decoded).ifEmpty { null }
    }
}

/** Pure state transitions on the chat list. */
object ChatLogic {
    fun keyFor(name: String, phone: String?): String =
        PhoneNumbers.normalize(phone).ifEmpty { "name:" + name.trim().lowercase(Locale.ROOT) }

    fun find(chats: List<Chat>, name: String?, phone: String?): Chat? {
        if (PhoneNumbers.normalize(phone).isNotEmpty()) {
            return chats.firstOrNull { PhoneNumbers.matches(it.phone, phone) }
        }
        val n = name?.trim().orEmpty()
        if (n.isEmpty()) return null
        return chats.firstOrNull { it.name.equals(n, ignoreCase = true) }
    }

    /** Returns the chat for this sender, creating an empty one if needed. */
    fun ensure(chats: List<Chat>, name: String, phone: String?): Pair<List<Chat>, Chat> {
        find(chats, name, phone)?.let { return chats to it }
        val chat = Chat(keyFor(name, phone), name.trim(), phone?.trim().orEmpty())
        return (chats + chat) to chat
    }

    /** Adds an incoming message. The sender name of the message replaces the stored chat name. */
    fun receive(
        chats: List<Chat>,
        from: String,
        phone: String?,
        text: String,
        ts: Long,
        unread: Boolean = true,
    ): Pair<List<Chat>, Chat> {
        val (list, chat) = ensure(chats, from, phone)
        val name = from.trim().ifEmpty { chat.name }
        val updated = chat.copy(
            name = name,
            messages = (chat.messages + Message(text, ts, incoming = true, unread = unread))
                .sortedBy { it.ts },
        )
        return list.map { if (it.key == chat.key) updated else it } to updated
    }

    fun send(chats: List<Chat>, key: String, text: String, ts: Long): List<Chat> =
        chats.map {
            if (it.key == key) it.copy(messages = it.messages + Message(text, ts, incoming = false)) else it
        }

    fun markRead(chats: List<Chat>, key: String): List<Chat> =
        chats.map { c ->
            if (c.key == key && c.unread.isNotEmpty()) {
                c.copy(messages = c.messages.map { it.copy(unread = false) })
            } else {
                c
            }
        }
}

/** JSON persistence format of the chat list. */
object ChatJson {
    fun encode(chats: List<Chat>): String {
        val arr = JSONArray()
        for (c in chats) {
            val msgs = JSONArray()
            for (m in c.messages) {
                msgs.put(
                    JSONObject()
                        .put("text", m.text)
                        .put("ts", m.ts)
                        .put("incoming", m.incoming)
                        .put("unread", m.unread),
                )
            }
            arr.put(
                JSONObject()
                    .put("key", c.key)
                    .put("name", c.name)
                    .put("phone", c.phone)
                    .put("messages", msgs),
            )
        }
        return JSONObject().put("version", 1).put("chats", arr).toString()
    }

    /** @throws org.json.JSONException if [json] is not a valid chat file. */
    fun decode(json: String): List<Chat> {
        val arr = JSONObject(json).getJSONArray("chats")
        return (0 until arr.length()).map { i ->
            val c = arr.getJSONObject(i)
            val msgs = c.getJSONArray("messages")
            Chat(
                key = c.getString("key"),
                name = c.getString("name"),
                phone = c.optString("phone"),
                messages = (0 until msgs.length()).map { j ->
                    val m = msgs.getJSONObject(j)
                    Message(
                        text = m.getString("text"),
                        ts = m.getLong("ts"),
                        incoming = m.getBoolean("incoming"),
                        unread = m.optBoolean("unread"),
                    )
                },
            )
        }
    }
}

/** Labels of the date chips between messages. */
object DayLabels {
    private const val WEEKDAY_RANGE_DAYS = 6L

    fun day(ts: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ts).atZone(zone).toLocalDate()

    /** "Today", "Yesterday", the weekday name for the last six days, otherwise the long date. */
    fun label(
        ts: Long,
        now: Long,
        zone: ZoneId,
        locale: Locale,
        today: String,
        yesterday: String,
    ): String {
        val d = day(ts, zone)
        return when (ChronoUnit.DAYS.between(d, day(now, zone))) {
            0L -> today
            1L -> yesterday
            in 2L..WEEKDAY_RANGE_DAYS ->
                d.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
                    .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
            else -> d.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale))
        }
    }
}
