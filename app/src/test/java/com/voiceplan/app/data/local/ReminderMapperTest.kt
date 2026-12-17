package com.voiceplan.app.data.local

import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.ReminderJournal
import com.voiceplan.app.domain.ReminderJournalEvent
import com.voiceplan.app.domain.ReminderMethod
import com.voiceplan.app.domain.ReminderState
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderMapperTest {

    @Test
    fun `известные значения enum напоминания разбираются в домен`() {
        val entity = ReminderEntity(
            id = "rem-1",
            recordingId = "r-1",
            text = "Позвонить маме",
            dueAt = 1_800_000_000_000L,
            timeZone = "Europe/Moscow",
            method = "CRITICAL",
            state = "SET",
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_001_000L
        )
        val reminder = entity.toDomain()
        assertEquals("rem-1", reminder.id)
        assertEquals("r-1", reminder.recordingId)
        assertEquals("Позвонить маме", reminder.text)
        assertEquals(1_800_000_000_000L, reminder.dueAtMillisZoned)
        assertEquals("Europe/Moscow", reminder.timeZone)
        assertEquals(ReminderMethod.CRITICAL, reminder.method)
        assertEquals(ReminderState.SET, reminder.state)
        assertEquals(1_700_000_000_000L, reminder.createdAt)
        assertEquals(1_700_000_001_000L, reminder.updatedAt)
        assertEquals(emptyList<ReminderJournalEvent>(), reminder.journal)
    }

    @Test
    fun `неизвестные значения enum дают fallback ROUTINE и SUGGESTED без потери текста`() {
        val entity = ReminderEntity(
            id = "rem-2",
            recordingId = null,
            text = "Странное напоминание",
            dueAt = 1_800_000_000_000L,
            timeZone = "UTC",
            method = "UNKNOWN_METHOD",
            state = "UNKNOWN_STATE",
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_000_000L
        )
        val reminder = entity.toDomain()
        assertEquals(ReminderMethod.ROUTINE, reminder.method)
        assertEquals(ReminderState.SUGGESTED, reminder.state)
        assertEquals("Странное напоминание", reminder.text)
        assertEquals(1_800_000_000_000L, reminder.dueAtMillisZoned)
    }

    @Test
    fun `round-trip напоминания сохраняет все поля`() {
        val reminder = Reminder(
            id = "rem-3",
            recordingId = "r-9",
            text = "Забрать детей",
            dueAtMillisZoned = 1_900_000_000_000L,
            timeZone = "Asia/Yekaterinburg",
            method = ReminderMethod.CRITICAL,
            state = ReminderState.FIRED,
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_002_000L
        )
        val roundTrip = reminder.toEntity().toDomain()
        assertEquals(reminder, roundTrip)
    }

    @Test
    fun `журнал напоминания round-trip через строку сущности`() {
        val journal = listOf(
            ReminderJournal.scheduled(100L),
            ReminderJournal.fired(200L),
            ReminderJournal.discrepancy(200L)
        )
        val reminder = Reminder(
            id = "rem-4",
            text = "Проверить журнал",
            dueAtMillisZoned = 1_900_000_000_000L,
            timeZone = "UTC",
            createdAt = 100L,
            updatedAt = 200L,
            journal = journal
        )
        val entity = reminder.toEntity()
        assertEquals(
            """[{"event":"scheduled","at":100},{"event":"fired","at":200},{"event":"discrepancy","at":200}]""",
            entity.journal
        )
        assertEquals(journal, entity.toDomain().journal)
    }

    @Test
    fun `битый или пустой журнал в сущности даёт пустой список без потери текста`() {
        val entity = ReminderEntity(
            id = "rem-5",
            recordingId = null,
            text = "Битый журнал",
            dueAt = 1_900_000_000_000L,
            timeZone = "UTC",
            method = "ROUTINE",
            state = "SET",
            createdAt = 100L,
            updatedAt = 100L,
            journal = "not-json"
        )
        val reminder = entity.toDomain()
        assertEquals(emptyList<ReminderJournalEvent>(), reminder.journal)
        assertEquals("Битый журнал", reminder.text)
    }
}