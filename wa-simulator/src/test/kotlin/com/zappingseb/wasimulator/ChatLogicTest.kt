package com.zappingseb.wasimulator

import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatLogicTest {
    private val zone = ZoneId.of("Europe/Berlin")

    private fun at(y: Int, m: Int, d: Int, h: Int = 12): Long =
        LocalDateTime.of(y, m, d, h, 0).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun normalizeIgnoresPlusSpacesAndLeadingZeros() {
        assertEquals("491515550102", PhoneNumbers.normalize("+49 151 5550102"))
        assertEquals("491515550102", PhoneNumbers.normalize("0049 (151) 555-0102"))
        assertEquals("", PhoneNumbers.normalize(null))
        assertEquals("", PhoneNumbers.normalize("abc"))
    }

    @Test
    fun matchesComparesNormalizedNumbers() {
        assertTrue(PhoneNumbers.matches("+491515550102", "491515550102"))
        assertTrue(PhoneNumbers.matches("0151 5550102", "+49 151 5550102"))
        assertFalse(PhoneNumbers.matches("+491515550102", "+491515550103"))
        assertFalse(PhoneNumbers.matches("", ""))
        assertFalse("short suffixes do not match", PhoneNumbers.matches("0102", "+491515550102"))
    }

    @Test
    fun fromLinkReadsBothLinkForms() {
        assertEquals("491515550102", PhoneNumbers.fromLink("https://wa.me/491515550102"))
        assertEquals("491515550102", PhoneNumbers.fromLink("https://wa.me/+491515550102?text=Hi"))
        assertEquals("491515550102", PhoneNumbers.fromLink("whatsapp://send?phone=491515550102"))
        assertEquals("491515550102", PhoneNumbers.fromLink("whatsapp://send?text=Hi&phone=%2B491515550102"))
        assertNull(PhoneNumbers.fromLink("https://example.org/491515550102"))
        assertNull(PhoneNumbers.fromLink("https://wa.me/"))
        assertNull(PhoneNumbers.fromLink(null))
    }

    @Test
    fun receiveAccumulatesUnreadMessagesPerChat() {
        var chats = emptyList<Chat>()
        chats = ChatLogic.receive(chats, "Anna", "+491515550102", "Hallo Oma", 1000).first
        chats = ChatLogic.receive(chats, "Max", "", "Hi", 1500).first
        val (list, chat) = ChatLogic.receive(chats, "Anna", "0049 151 5550102", "Bist du da?", 2000)
        assertEquals(2, list.size)
        assertEquals("491515550102", chat.key)
        assertEquals(listOf("Hallo Oma", "Bist du da?"), chat.unread.map { it.text })
        assertEquals("name:max", list[1].key)
    }

    @Test
    fun markReadClearsUnreadOfThatChatOnly() {
        var chats = ChatLogic.receive(emptyList(), "Anna", "+491515550102", "Hallo", 1000).first
        chats = ChatLogic.receive(chats, "Max", "+491515550199", "Hi", 1500).first
        val read = ChatLogic.markRead(chats, "491515550102")
        assertTrue(read[0].unread.isEmpty())
        assertEquals(1, read[1].unread.size)
    }

    @Test
    fun sendAddsOutgoingMessage() {
        val (chats, chat) = ChatLogic.ensure(emptyList(), "Anna", "+491515550102")
        assertTrue(chat.messages.isEmpty())
        val sent = ChatLogic.send(chats, chat.key, "Hallo Anna", 3000)
        assertEquals(Message("Hallo Anna", 3000, incoming = false), sent.single().messages.single())
        assertTrue(sent.single().unread.isEmpty())
    }

    @Test
    fun jsonRoundTripKeepsEverything() {
        var chats = ChatLogic.receive(emptyList(), "Anna", "+491515550102", "Zeile 1\n\"Zitat\" ä€", 1000).first
        chats = ChatLogic.send(chats, "491515550102", "Antwort", 2000)
        chats = ChatLogic.ensure(chats, "Max", "").first
        assertEquals(chats, ChatJson.decode(ChatJson.encode(chats)))
        assertEquals(emptyList<Chat>(), ChatJson.decode(ChatJson.encode(emptyList())))
    }

    @Test
    fun dayLabels() {
        val now = at(2026, 12, 17, 9) // a Thursday
        fun label(ts: Long, locale: Locale = Locale.GERMAN) =
            DayLabels.label(ts, now, zone, locale, "Heute", "Gestern")
        assertEquals("Heute", label(at(2026, 12, 17, 1)))
        assertEquals("Gestern", label(at(2026, 12, 16, 23)))
        assertEquals("Dienstag", label(at(2026, 12, 15)))
        assertEquals("Tuesday", label(at(2026, 12, 15), Locale.ENGLISH))
        assertEquals("Freitag", label(at(2026, 12, 11)))
        assertEquals("10. Dezember 2026", label(at(2026, 12, 10)))
        assertEquals("18. Dezember 2026", label(at(2026, 12, 18)))
    }
}
