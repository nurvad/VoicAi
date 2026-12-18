package com.voiceplan.app.domain

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderTextParserTest {

    private val moscow = ZoneId.of("Europe/Moscow")
    private val now = at(2025, 3, 19, 10, 0, moscow)

    @Test
    fun `завтра в 10 даёт завтра 10-00`() {
        assertEquals(at(2025, 3, 20, 10, 0, moscow), parse("завтра в 10"))
    }

    @Test
    fun `завтра в 10-30 и через точку`() {
        assertEquals(at(2025, 3, 20, 10, 30, moscow), parse("завтра в 10:30"))
        assertEquals(at(2025, 3, 20, 10, 30, moscow), parse("завтра в 10.30"))
    }

    @Test
    fun `послезавтра в 9`() {
        assertEquals(at(2025, 3, 21, 9, 0, moscow), parse("послезавтра в 9"))
    }

    @Test
    fun `сегодня в будущем времени`() {
        assertEquals(at(2025, 3, 19, 23, 30, moscow), parse("сегодня в 23:30"))
    }

    @Test
    fun `сегодня в прошедшем времени даёт null`() {
        assertNull(parse("сегодня в 09:00"))
    }

    @Test
    fun `время без дня в будущем даёт сегодня`() {
        assertEquals(at(2025, 3, 19, 18, 0, moscow), parse("в 18:00"))
    }

    @Test
    fun `время без дня в прошлом даёт null`() {
        assertNull(parse("в 09:00"))
    }

    @Test
    fun `через 20 минут`() {
        assertEquals(now + 20L * 60_000L, parse("через 20 минут"))
    }

    @Test
    fun `через часы и дни`() {
        assertEquals(now + 2L * 3_600_000L, parse("через 2 часа"))
        assertEquals(now + 1L * 3_600_000L, parse("через 1 час"))
        assertEquals(now + 3L * 86_400_000L, parse("через 3 дня"))
    }

    @Test
    fun `через час без числа даёт null`() {
        assertNull(parse("через час"))
    }

    @Test
    fun `через 0 минут даёт null`() {
        assertNull(parse("через 0 минут"))
    }

    @Test
    fun `вчера и позавчера дают null`() {
        assertNull(parse("вчера в 10"))
        assertNull(parse("позавчера в 10"))
    }

    @Test
    fun `день без времени даёт null`() {
        assertNull(parse("завтра"))
    }

    @Test
    fun `невалидное время даёт null с днём и без`() {
        assertNull(parse("в 25:00"))
        assertNull(parse("в 10:75"))
        assertNull(parse("завтра в 25:00"))
        assertNull(parse("завтра в 10:75"))
    }

    @Test
    fun `неполные и лишние минуты не считаются временем`() {
        assertNull(parse("в 10:3"))
        assertNull(parse("в 10:"))
        assertNull(parse("в 10:30:00"))
        assertNull(parse("завтра в 10:"))
        assertNull(parse("завтра в 10:30:00"))
    }

    @Test
    fun `в 10.3 и в 10,3 не считаются временем`() {
        assertNull(parse("в 10.3"))
        assertNull(parse("в 10,3"))
        assertNull(parse("завтра в 10.3"))
        assertNull(parse("завтра в 10,3"))
        assertNull(parse("в 10.30.5"))
        assertNull(parse("позвонить в 10.3 км"))
    }

    @Test
    fun `метка часов без минут с точкой и без не мешает времени`() {
        assertEquals(at(2025, 3, 20, 10, 0, moscow), parse("завтра в 10."))
        assertEquals(at(2025, 3, 19, 18, 0, moscow), parse("в 18:00, позвонить"))
    }

    @Test
    fun `текст без времени даёт null`() {
        assertNull(parse("купить молоко"))
    }

    @Test
    fun `порядок слов не важен`() {
        assertEquals(at(2025, 3, 20, 14, 0, moscow), parse("позвонить в 14:00 завтра"))
    }

    @Test
    fun `в 10 часов без через в момент сейчас даёт null`() {
        assertNull(parse("в 10 часов"))
    }

    @Test
    fun `регистр и буква ё нормализуются`() {
        assertEquals(at(2025, 3, 20, 10, 30, moscow), parse("ЗАВТРА В 10:30"))
        assertEquals(now + 2L * 86_400_000L, parse("ЧЕРЕЗ 2 ДНЯ"))
    }

    @Test
    fun `зона влияет на дату`() {
        val instantNow = ZonedDateTime.of(2025, 3, 19, 22, 0, 0, 0, ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val utcDue = ReminderTextParser.parseDue("завтра в 10", instantNow, ZoneOffset.UTC)
        val mskDue = ReminderTextParser.parseDue("завтра в 10", instantNow, moscow)
        assertEquals(at(2025, 3, 20, 10, 0, ZoneOffset.UTC), utcDue)
        assertEquals(at(2025, 3, 21, 10, 0, moscow), mskDue)
        assertNotEquals(utcDue, mskDue)
    }

    private fun parse(text: String): Long? =
        ReminderTextParser.parseDue(text, now, moscow)

    private fun at(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        zone: ZoneId
    ): Long = LocalDateTime.of(year, month, day, hour, minute)
        .atZone(zone)
        .toInstant()
        .toEpochMilli()
}