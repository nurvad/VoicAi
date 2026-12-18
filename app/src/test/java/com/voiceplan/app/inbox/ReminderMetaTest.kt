package com.voiceplan.app.inbox

import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.ReminderMethod
import com.voiceplan.app.domain.ReminderState
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderMetaTest {

    @Test
    fun `reminderFor находит напоминание по recordingId`() {
        val reminders = listOf(
            reminder("rem-1", "r-1", 2_000L, ReminderState.SET),
            reminder("rem-2", "r-2", 1_000L, ReminderState.SET)
        )
        assertEquals("rem-1", reminderFor(reminders, "r-1")?.id)
        assertNull(reminderFor(reminders, "r-3"))
        assertNull(reminderFor(emptyList(), "r-1"))
    }

    @Test
    fun `reminderFor выбирает самое раннее не-CANCELLED`() {
        val reminders = listOf(
            reminder("late", "r-1", 3_000L, ReminderState.SET),
            reminder("early", "r-1", 1_000L, ReminderState.FIRED),
            reminder("cancelled", "r-1", 500L, ReminderState.CANCELLED)
        )
        assertEquals("early", reminderFor(reminders, "r-1")?.id)
    }

    @Test
    fun `reminderFor только CANCELLED возвращает null`() {
        val reminders = listOf(
            reminder("cancelled", "r-1", 1_000L, ReminderState.CANCELLED)
        )
        assertNull(reminderFor(reminders, "r-1"))
    }

    @Test
    fun `reminderFor пропускает SUGGESTED`() {
        val reminders = listOf(
            reminder("suggested", "r-1", 1_000L, ReminderState.SUGGESTED)
        )
        assertNull(reminderFor(reminders, "r-1"))
    }

    @Test
    fun `formatReminderTime различает сегодня завтра и дату`() {
        val zone = ZoneOffset.UTC
        val now = millis(2025, 3, 19, 10, 0, zone)
        assertEquals(
            ReminderTimeLabel.Today("18:05"),
            formatReminderTime(millis(2025, 3, 19, 18, 5, zone), now, zone)
        )
        assertEquals(
            ReminderTimeLabel.Tomorrow("09:00"),
            formatReminderTime(millis(2025, 3, 20, 9, 0, zone), now, zone)
        )
        assertEquals(
            ReminderTimeLabel.Date("22.03", "07:30"),
            formatReminderTime(millis(2025, 3, 22, 7, 30, zone), now, zone)
        )
    }

    @Test
    fun `formatReminderTime учитывает зону`() {
        val now = millis(2025, 3, 19, 22, 0, ZoneOffset.UTC)
        val due = millis(2025, 3, 21, 22, 30, ZoneOffset.UTC)
        // Один и тот же момент в разных зонах даёт разные даты/время.
        assertEquals(
            ReminderTimeLabel.Date("21.03", "22:30"),
            formatReminderTime(due, now, ZoneOffset.UTC)
        )
        assertEquals(
            ReminderTimeLabel.Date("22.03", "01:30"),
            formatReminderTime(due, now, ZoneId.of("Europe/Moscow"))
        )
    }

    private fun reminder(
        id: String,
        recordingId: String,
        dueAt: Long,
        state: ReminderState
    ) = Reminder(
        id = id,
        recordingId = recordingId,
        text = "Напоминание",
        dueAtMillisZoned = dueAt,
        timeZone = "UTC",
        method = ReminderMethod.CRITICAL,
        state = state,
        createdAt = 1_000L,
        updatedAt = 1_000L
    )

    private fun millis(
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