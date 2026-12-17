package com.zappingseb.grandmashelper.core

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** "14:32" for today, "Gestern" for yesterday, the weekday for the last week, else the date. */
class MessageTimeFormatter(
    private val yesterdayLabel: String,
    private val locale: Locale = Locale.getDefault(),
    private val zone: ZoneId = ZoneId.systemDefault(),
) {
    private val time = DateTimeFormatter.ofPattern("HH:mm", locale)
    private val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale)

    fun format(timestampMillis: Long, nowMillis: Long): String {
        val then = Instant.ofEpochMilli(timestampMillis).atZone(zone)
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val days = ChronoUnit.DAYS.between(then.toLocalDate(), today)
        return when {
            days <= 0L -> time.format(then)
            days == 1L -> yesterdayLabel
            days < 7L -> then.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
            else -> date.format(then)
        }
    }
}
