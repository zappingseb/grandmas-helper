package com.zappingseb.grandmashelper.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageLogTest {
    private fun msg(sender: String, text: String, time: Long, key: String? = "k1", group: String? = null, exact: Boolean = true) =
        ChatMessage("com.whatsapp", sender, group, text, time, unread = true, notificationKey = key, exactTime = exact)

    @Test fun repostedNotificationAddsOnlyNewMessages() {
        val first = MessageLog.merge(emptyList(), listOf(msg("Anna", "Hallo", 1000)))
        val second = MessageLog.merge(first, listOf(msg("Anna", "Hallo", 1000), msg("Anna", "Wie geht es dir?", 2000)))
        assertEquals(listOf("Wie geht es dir?", "Hallo"), second.map { it.text })
    }

    @Test fun sameTextAtAnotherTimeIsANewMessage() {
        val list = MessageLog.merge(emptyList(), listOf(msg("Anna", "Ok", 1000), msg("Anna", "Ok", 5000)))
        assertEquals(2, list.size)
    }

    @Test fun sameTextFromAnotherSenderOrChatIsKept() {
        val list = MessageLog.merge(
            emptyList(),
            listOf(msg("Anna", "Hallo", 1000), msg("Max", "Hallo", 1000, key = "k2"), msg("Anna", "Hallo", 1000, key = "k3", group = "Familie")),
        )
        assertEquals(3, list.size)
    }

    @Test fun messagesWithoutExactTimeAreDeduplicatedPerNotification() {
        val first = MessageLog.merge(emptyList(), listOf(msg("Anna", "Hallo", 1000, exact = false)))
        val repost = MessageLog.merge(first, listOf(msg("Anna", "Hallo", 1700, exact = false)))
        assertEquals(1, repost.size)
        val other = MessageLog.merge(repost, listOf(msg("Anna", "Hallo", 9000, key = "k9", exact = false)))
        assertEquals(2, other.size)
    }

    @Test fun readStateSurvivesRepost() {
        var list = MessageLog.merge(emptyList(), listOf(msg("Anna", "Hallo", 1000)))
        list = MessageLog.markNotificationRemoved(list, "k1")
        list = MessageLog.merge(list, listOf(msg("Anna", "Hallo", 1000, key = "k2"), msg("Anna", "Neu", 2000, key = "k2")))
        assertEquals(listOf(true, false), list.map { it.unread })
        assertEquals(listOf("k2", "k2"), list.map { it.notificationKey })
    }

    @Test fun newestFirstAndLimited() {
        val many = (1..60).map { msg("Anna", "Nachricht $it", it * 1000L) }
        val list = MessageLog.merge(emptyList(), many)
        assertEquals(MessageLog.MAX_MESSAGES, list.size)
        assertEquals("Nachricht 60", list.first().text)
        assertEquals("Nachricht 11", list.last().text)
    }

    @Test fun blankMessagesAreSkipped() {
        assertTrue(MessageLog.merge(emptyList(), listOf(msg("Anna", "  ", 1), msg(" ", "Hallo", 2))).isEmpty())
    }

    @Test fun removedNotificationClearsOnlyItsMessages() {
        val list = MessageLog.merge(emptyList(), listOf(msg("Anna", "A", 1000, key = "k1"), msg("Max", "B", 2000, key = "k2")))
        val after = MessageLog.markNotificationRemoved(list, "k1")
        assertEquals(mapOf("A" to false, "B" to true), after.associate { it.text to it.unread })
    }

    @Test fun syncWithActiveNotifications() {
        val list = MessageLog.merge(emptyList(), listOf(msg("Anna", "A", 1000, key = "k1"), msg("Max", "B", 2000, key = "k2")))
        val after = MessageLog.syncWithActiveNotifications(list, setOf("k2"))
        assertEquals(mapOf("A" to false, "B" to true), after.associate { it.text to it.unread })
    }

    @Test fun openingAChatMarksItRead() {
        val list = MessageLog.merge(
            emptyList(),
            listOf(msg("Anna", "A", 1000), msg("Max", "B", 2000, key = "k2"), msg("Anna", "C", 3000, key = "k3", group = "Familie")),
        )
        val after = MessageLog.markConversationRead(list, "com.whatsapp", "anna")
        assertEquals(mapOf("A" to false, "B" to true, "C" to true), after.associate { it.text to it.unread })
    }

    @Test fun displaySender() {
        assertEquals("Anna", msg("Anna", "A", 1).displaySender)
        assertEquals("Anna @ Familie", msg("Anna", "A", 1, group = "Familie").displaySender)
    }

    @Test fun notificationFilter() {
        fun ok(pkg: String = "com.whatsapp", summary: Boolean = false, ongoing: Boolean = false, category: String? = "msg",
               style: Boolean = true, title: String? = "Anna", text: String? = "Hallo") =
            NotificationFilter.isMessageNotification(pkg, summary, ongoing, category, style, title, text)
        assertTrue(ok())
        assertTrue(ok(pkg = "com.zappingseb.wasimulator"))
        assertTrue(ok(style = false))
        assertFalse(ok(pkg = "com.example.other"))
        assertFalse(ok(summary = true))
        assertFalse(ok(ongoing = true))
        assertFalse(ok(category = "call"))
        assertFalse(ok(category = null, style = false))
        assertFalse(ok(style = false, text = null))
    }

    @Test fun widgetSizes() {
        assertEquals(WidgetSizes.FamilyLayout(1, false), WidgetSizes.family(350, 2))
        assertEquals(WidgetSizes.FamilyLayout(2, true), WidgetSizes.family(440, 4))
        assertEquals(WidgetSizes.FamilyLayout(2, false), WidgetSizes.family(520, 4))
        assertEquals(WidgetSizes.FamilyLayout(1, false), WidgetSizes.family(350, 4))
        assertEquals(WidgetSizes.FamilyLayout(1, true), WidgetSizes.family(200, 2))
        assertEquals(WidgetSizes.FamilyLayout(2, false), WidgetSizes.family(0, 3))
        assertEquals(5, WidgetSizes.messageRows(472))
        assertEquals(3, WidgetSizes.messageRows(300))
        assertEquals(1, WidgetSizes.messageRows(100))
        assertEquals(5, WidgetSizes.messageRows(0))
    }
}
