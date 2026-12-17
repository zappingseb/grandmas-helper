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

    @Test fun helpWidgetLayout() {
        // Every character is about half an em wide, a little more in the medium weight.
        val measure = WidgetSizes.TextMeasure { text, sp, medium -> text.length * sp * if (medium) 0.52f else 0.5f }
        fun help(width: Int, height: Int, title: String, subtitle: String, fontScale: Float = 1f) =
            WidgetSizes.help(width, height, title, subtitle, fontScale, measure)
        val longTitle = "Hilfe von Helferperson holen"
        val subtitle = "Helferperson hilft dir aus der Ferne"

        // Wide or unknown width: the designed layout.
        assertEquals(WidgetSizes.HelpLayout(28, 1, true), help(800, 110, longTitle, subtitle))
        assertEquals(WidgetSizes.HelpLayout(28, 1, true), help(0, 0, longTitle, subtitle))
        // Half the tablet width: two lines, smaller type, no cut subtitle.
        assertEquals(WidgetSizes.HelpLayout(22, 2, false), help(337, 119, longTitle, subtitle))
        assertEquals(WidgetSizes.HelpLayout(28, 2, false), help(390, 119, "Hilfe von Max holen", "Max hilft dir aus der Ferne"))
        // Never below the minimum size, even if the title is still too long.
        assertEquals(WidgetSizes.HelpLayout(22, 2, false), help(250, 119, longTitle, subtitle))
        // A short title stays on one line; the subtitle needs width and height.
        assertEquals(WidgetSizes.HelpLayout(28, 1, true), help(337, 119, "Hilfe holen", "Tippen"))
        assertEquals(WidgetSizes.HelpLayout(28, 1, false), help(337, 119, "Hilfe holen", subtitle))
        assertEquals(WidgetSizes.HelpLayout(28, 1, false), help(337, 64, "Hilfe holen", "Tippen"))
        // Two title lines and a subtitle need more height than the bar has with a large font.
        assertEquals(WidgetSizes.HelpLayout(28, 2, true), help(390, 200, "Hilfe von Max holen", "Tippen"))
        assertEquals(WidgetSizes.HelpLayout(28, 2, false), help(390, 200, "Hilfe von Maxi holen", "Tippen", fontScale = 1.15f))

        assertEquals(106, WidgetSizes.barHeight(200))
        assertEquals(119, WidgetSizes.barHeight(119))
        assertEquals(106, WidgetSizes.barHeight(0))
    }
}
