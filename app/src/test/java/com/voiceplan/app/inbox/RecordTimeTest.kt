package com.voiceplan.app.inbox

import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordTimeTest {

    @Test
    fun `сегодняшняя запись показывает только время HHmm`() {
        val created = utcMillis(2025, 3, 19, 9, 5)
        val now = utcMillis(2025, 3, 19, 20, 0)
        assertEquals("09:05", formatRecordTime(created, now, ZoneOffset.UTC))
    }

    @Test
    fun `запись другого дня показывает дату и время`() {
        val created = utcMillis(2025, 3, 18, 9, 5)
        val now = utcMillis(2025, 3, 19, 20, 0)
        assertEquals("18.03 09:05", formatRecordTime(created, now, ZoneOffset.UTC))
    }

    @Test
    fun `часовой пояс влияет на сравнение дня`() {
        val created = utcMillis(2025, 3, 19, 22, 30)
        val now = utcMillis(2025, 3, 20, 0, 30)
        assertEquals("19.03 22:30", formatRecordTime(created, now, ZoneOffset.UTC))
        assertEquals("01:30", formatRecordTime(created, now, ZoneId.of("Europe/Moscow")))
    }

    private fun utcMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
}