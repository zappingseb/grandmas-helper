package com.zappingseb.grandmashelper.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

class MessageTimeFormatterTest {
    private val zone = ZoneId.of("Europe/Berlin")
    private val formatter = MessageTimeFormatter("Gestern", Locale.GERMANY, zone)

    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int) =
        LocalDateTime.of(y, m, d, h, min).atZone(zone).toInstant().toEpochMilli()

    // Thursday, 17 December 2026
    private val now = at(2026, 12, 17, 16, 5)

    @Test fun todayShowsTime() {
        assertEquals("14:32", formatter.format(at(2026, 12, 17, 14, 32), now))
        assertEquals("00:01", formatter.format(at(2026, 12, 17, 0, 1), now))
    }

    @Test fun yesterdayEvenIfLessThan24HoursAgo() {
        assertEquals("Gestern", formatter.format(at(2026, 12, 16, 23, 59), now))
        assertEquals("Gestern", formatter.format(at(2026, 12, 16, 0, 0), now))
    }

    @Test fun weekdayForTheLastWeek() {
        assertEquals("Montag", formatter.format(at(2026, 12, 14, 9, 0), now))
        assertEquals("Freitag", formatter.format(at(2026, 12, 11, 9, 0), now))
    }

    @Test fun dateForOlderMessages() = assertEquals("10.12.26", formatter.format(at(2026, 12, 10, 9, 0), now))

    @Test fun futureTimestampShowsTime() = assertEquals("18:00", formatter.format(at(2026, 12, 17, 18, 0), now))

    @Test fun englishWeekday() =
        assertEquals("Monday", MessageTimeFormatter("Yesterday", Locale.UK, zone).format(at(2026, 12, 14, 9, 0), now))
}
