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

    @Test
    fun `parse пустого массива и пробелов не бросает`() {
        assertEquals(emptyList<ReminderJournalEvent>(), ReminderJournal.parse("[]"))
        assertEquals(emptyList<ReminderJournalEvent>(), ReminderJournal.parse(" [ ] "))
        assertEquals(emptyList<ReminderJournalEvent>(), ReminderJournal.parse("   "))
    }

    @Test
    fun `parse нескольких событий сохраняет порядок`() {
        val raw = """[{"event":"scheduled","at":100},{"event":"fired","at":200},{"event":"discrepancy","at":200}]"""
        assertEquals(
            listOf(
                ReminderJournal.scheduled(100L),
                ReminderJournal.fired(200L),
                ReminderJournal.discrepancy(200L)
            ),
            ReminderJournal.parse(raw)
        )
    }

    @Test
    fun `parse пропускает элементы без event или at и мусор между объектами`() {
        val raw = """[мусор {"event":"fired"}, {"at":10}, {"event":"scheduled","at":20}]"""
        assertEquals(
            listOf(ReminderJournal.scheduled(20L)),
            ReminderJournal.parse(raw)
        )
    }

    @Test
    fun `parse не падает на незакрытой скобке и лишней закрывающей скобке вне объекта`() {
        assertEquals(emptyList<ReminderJournalEvent>(), ReminderJournal.parse("""[{"event":"fired","at":5"""))
        assertEquals(
            listOf(ReminderJournal.scheduled(7L)),
            ReminderJournal.parse("""[} {"event":"scheduled","at":7}]""")
        )
        assertEquals(emptyList<ReminderJournalEvent>(), ReminderJournal.parse("[}]"))
        assertEquals(emptyList<ReminderJournalEvent>(), ReminderJournal.parse("] } [{" + "\"event\":\"fired\",\"at\":1}]"))
    }

    @Test
    fun `parse не бросает исключений на произвольных строках`() {
        val samples = listOf(null, "", "   ", "[]", "[", "}", "{", """[{"event":"fired","at":1}]""", "не-json", "[{}{}]")
        for (sample in samples) {
            ReminderJournal.parse(sample)
        }
    }
}