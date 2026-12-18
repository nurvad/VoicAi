package com.voiceplan.app.domain

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class WeeklyMetricsTest {

    private val now = 1_800_000_000_000L

    @Test
    fun `пустые данные дают нулевые метрики и percent 0`() {
        val metrics = WeeklyMetricsCalculator.compute(
            recordings = emptyList(),
            listItems = emptyList(),
            reminders = emptyList(),
            nowMillis = now
        )
        assertEquals(WeeklyMetrics(0, 0, 0, 0, 0, 0), metrics)
        assertEquals(0, metrics.percent(0))
        assertEquals(0, metrics.percent(10))
    }

    @Test
    fun `captured confirmed и hanging считаются по записям`() {
        val recordings = listOf(
            recording("r1", now, confirmed = true),
            recording("r2", now, confirmed = false),
            recording("r3", now, confirmed = true)
        )
        val metrics = WeeklyMetricsCalculator.compute(recordings, emptyList(), emptyList(), now)
        assertEquals(3, metrics.captured)
        assertEquals(2, metrics.confirmed)
        assertEquals(1, metrics.hanging)
        assertEquals(2, metrics.confirmedWithoutReschedule)
    }

    @Test
    fun `olderThan7Days ровно семь суток не старше, на миллисекунду старше - считается`() {
        val exactly7Days = now - 7L * 24L * 3600L * 1000L
        val recordings = listOf(
            recording("exact", exactly7Days, confirmed = false),
            recording("older", exactly7Days - 1L, confirmed = false),
            recording("confirmed-old", exactly7Days - 1L, confirmed = true)
        )
        val metrics = WeeklyMetricsCalculator.compute(recordings, emptyList(), emptyList(), now)
        assertEquals(1, metrics.olderThan7Days)
        assertEquals(3, metrics.hanging)
    }

    @Test
    fun `doneInApp считает только DONE пункты списков и DONE напоминания`() {
        val items = listOf(
            listItem("i1", "l1", ListItemState.DONE),
            listItem("i2", "l1", ListItemState.OPEN),
            listItem("i3", "l2", ListItemState.DONE)
        )
        val reminders = listOf(
            reminder("rem1", ReminderState.DONE),
            reminder("rem2", ReminderState.SET),
            reminder("rem3", ReminderState.FIRED),
            reminder("rem4", ReminderState.CANCELLED),
            reminder("rem5", ReminderState.SUGGESTED)
        )
        val metrics = WeeklyMetricsCalculator.compute(
            recordings = emptyList(),
            listItems = items,
            reminders = reminders,
            nowMillis = now
        )
        assertEquals(3, metrics.doneInApp)
    }

    @Test
    fun `percent округляет и ограничивает диапазон 0 до 100`() {
        val metrics = WeeklyMetricsCalculator.compute(
            recordings = List(3) { recording("r$it", now, confirmed = false) },
            listItems = emptyList(),
            reminders = emptyList(),
            nowMillis = now
        )
        assertEquals(33, metrics.percent(1))
        assertEquals(67, metrics.percent(2))
        assertEquals(100, metrics.percent(3))
        assertEquals(100, metrics.percent(10))
        assertEquals(0, metrics.percent(0))
        assertEquals(0, metrics.percent(-5))
    }

    @Test
    fun `weekRange понедельник-воскресенье в одном месяце`() {
        val millis = utcMillis(2025, 3, 19, 12)
        val range = WeeklyMetricsCalculator.weekRange(millis, ZoneOffset.UTC)
        assertEquals(LocalDate.of(2025, 3, 17), range.start)
        assertEquals(LocalDate.of(2025, 3, 23), range.end)
    }

    @Test
    fun `weekRange переходит через месяц`() {
        val millis = utcMillis(2025, 4, 30, 9)
        val range = WeeklyMetricsCalculator.weekRange(millis, ZoneOffset.UTC)
        assertEquals(LocalDate.of(2025, 4, 28), range.start)
        assertEquals(LocalDate.of(2025, 5, 4), range.end)
    }

    @Test
    fun `weekRange переходит через год`() {
        val millis = utcMillis(2025, 12, 31, 9)
        val range = WeeklyMetricsCalculator.weekRange(millis, ZoneOffset.UTC)
        assertEquals(LocalDate.of(2025, 12, 29), range.start)
        assertEquals(LocalDate.of(2026, 1, 4), range.end)
    }

    @Test
    fun `неделя учитывает часовой пояс`() {
        val millis = utcMillis(2025, 1, 5, 22, 30)
        val utcRange = WeeklyMetricsCalculator.weekRange(millis, ZoneOffset.UTC)
        assertEquals(LocalDate.of(2024, 12, 30), utcRange.start)
        assertEquals(LocalDate.of(2025, 1, 5), utcRange.end)

        val moscowRange = WeeklyMetricsCalculator.weekRange(
            millis,
            ZoneId.of("Europe/Moscow")
        )
        assertEquals(LocalDate.of(2025, 1, 6), moscowRange.start)
        assertEquals(LocalDate.of(2025, 1, 12), moscowRange.end)
    }

    private fun utcMillis(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int = 0
    ): Long = ZonedDateTime.of(year, month, day, hour, minute, 0, 0, ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()

    private fun recording(id: String, createdAt: Long, confirmed: Boolean): Recording = Recording(
        id = id,
        text = "Текст",
        label = LabelProposal(
            type = ThoughtType.TASK,
            confidence = 85,
            source = LabelSource.RULES
        ),
        createdAt = createdAt,
        confirmed = confirmed
    )

    private fun listItem(id: String, listId: String, state: ListItemState): ListItem = ListItem(
        id = id,
        listId = listId,
        parentId = null,
        text = "Пункт",
        state = state,
        source = ListSource.MANUAL,
        position = 0
    )

    private fun reminder(id: String, state: ReminderState): Reminder = Reminder(
        id = id,
        recordingId = null,
        text = "Напоминание",
        dueAtMillisZoned = now,
        timeZone = "UTC",
        method = ReminderMethod.ROUTINE,
        state = state,
        createdAt = 1_000L,
        updatedAt = 1_000L
    )
}