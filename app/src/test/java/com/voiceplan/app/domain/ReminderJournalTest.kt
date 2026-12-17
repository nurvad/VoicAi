package com.voiceplan.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderJournalTest {

    @Test
    fun `срабатывание в пределах порога пишет только fired`() {
        val dueAt = 1_800_000_000_000L
        val events = ReminderJournal.onFired(dueAt, dueAt + 5_000L)
        assertEquals(listOf(ReminderJournal.fired(dueAt + 5_000L)), events)
    }

    @Test
    fun `срабатывание с отклонением больше 60 секунд добавляет discrepancy после fired`() {
        val dueAt = 1_800_000_000_000L
        val late = dueAt + 61_000L
        val events = ReminderJournal.onFired(dueAt, late)
        assertEquals(
            listOf(ReminderJournal.fired(late), ReminderJournal.discrepancy(late)),
            events
        )
    }

    @Test
    fun `порог discrepancy ровно 60 секунд не расхождение`() {
        val dueAt = 1_800_000_000_000L
        assertTrue(ReminderJournal.onFired(dueAt, dueAt + 60_000L).size == 1)
        assertTrue(ReminderJournal.onFired(dueAt, dueAt - 60_000L).size == 1)
    }

    @Test
    fun `parse читает закодированные события в порядке записи`() {
        val events = listOf(
            ReminderJournal.scheduled(100L),
            ReminderJournal.fired(200L),
            ReminderJournal.discrepancy(200L)
        )
        assertEquals(events, ReminderJournal.parse(ReminderJournal.encode(events)))
    }

    @Test
    fun `пустой журнал кодируется и разбирается в пустой список`() {
        assertEquals("[]", ReminderJournal.encode(emptyList()))
        assertEquals(emptyList<ReminderJournalEvent>(), ReminderJournal.parse("[]"))
        assertEquals(emptyList<ReminderJournalEvent>(), ReminderJournal.parse(null))
        assertEquals(emptyList<ReminderJournalEvent>(), ReminderJournal.parse(""))
    }

    @Test
    fun `битый JSON падает к пустому журналу и пропускает битые записи`() {
        assertEquals(emptyList<ReminderJournalEvent>(), ReminderJournal.parse("не-json"))
        assertEquals(
            listOf(ReminderJournal.fired(5L)),
            ReminderJournal.parse("""[{"event":"fired","at":5},{"at":6}]""")
        )
    }
}