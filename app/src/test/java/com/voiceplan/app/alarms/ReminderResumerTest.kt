package com.voiceplan.app.alarms

import com.voiceplan.app.data.ReminderRepository
import com.voiceplan.app.domain.AlarmScheduler
import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.ReminderJournal
import com.voiceplan.app.domain.ReminderJournalEvent
import com.voiceplan.app.domain.ReminderMethod
import com.voiceplan.app.domain.ReminderState
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderResumerTest {

    @Test
    fun `resume ставит обратно только SET напоминания`() = kotlinx.coroutines.test.runTest {
        val repo = RecordingResumerTestRepository()
        val set = reminder("set", 1_900_000_000_000L, ReminderState.SET)
        val fired = reminder("fired", 1_800_000_000_000L, ReminderState.FIRED)
        val suggested = reminder("sugg", 1_700_000_000_000L, ReminderState.SUGGESTED)
        repo.items.addAll(listOf(set, fired, suggested))
        val scheduler = RecordingScheduler()

        val count = ReminderResumer(repo, scheduler).resume()

        assertEquals(1, count)
        assertEquals(setOf("set"), scheduler.scheduledIds)
        assertTrue("fired" !in scheduler.scheduledIds)
        assertTrue("sugg" !in scheduler.scheduledIds)
    }

    @Test
    fun `resume без SET напоминаний ничего не ставит`() = kotlinx.coroutines.test.runTest {
        val repo = RecordingResumerTestRepository()
        repo.items.add(reminder("done", 1_800_000_000_000L, ReminderState.DONE))
        val scheduler = RecordingScheduler()

        val count = ReminderResumer(repo, scheduler).resume()

        assertEquals(0, count)
        assertTrue(scheduler.scheduledIds.isEmpty())
    }

    @Test
    fun `resume продолжает перестановку остальных при ошибке schedule одного напоминания`() = kotlinx.coroutines.test.runTest {
        val repo = RecordingResumerTestRepository()
        repo.items.add(reminder("bad", 1_900_000_000_000L, ReminderState.SET))
        repo.items.add(reminder("good", 1_900_000_000_001L, ReminderState.SET))
        val scheduler = FailingFirstScheduler(failId = "bad")

        val count = ReminderResumer(repo, scheduler).resume()

        assertEquals(2, count)
        assertEquals(setOf("good"), scheduler.scheduledIds)
    }

    @Test
    fun `просроченное SET напоминание не ставится, а переводится в FIRED с журналом и уведомлением`() = kotlinx.coroutines.test.runTest {
        val repo = RecordingResumerTestRepository()
        val now = 1_800_000_000_000L
        val overdue = reminder(
            "overdue",
            now - 180_000L,
            ReminderState.SET,
            journal = listOf(ReminderJournal.scheduled(1_000L))
        )
        repo.items.add(overdue)
        val scheduler = RecordingScheduler()
        val notified = mutableListOf<String>()
        val fireHandler = ReminderFireHandler(repo, { notified.add(it.id) }, now = { now })

        val count = ReminderResumer(repo, scheduler, fireHandler, now = { now }).resume()

        assertEquals(0, count)
        assertTrue(scheduler.scheduledIds.isEmpty())
        val stored = repo.getById("overdue")!!
        assertEquals(ReminderState.FIRED, stored.state)
        assertEquals(
            listOf(
                ReminderJournal.EVENT_SCHEDULED,
                ReminderJournal.EVENT_FIRED,
                ReminderJournal.EVENT_DISCREPANCY
            ),
            stored.journal.map { it.event }
        )
        assertEquals(listOf("overdue"), notified)
    }

    @Test
    fun `resume ставит будущее SET и догоняет просроченное SET в одном проходе`() = kotlinx.coroutines.test.runTest {
        val repo = RecordingResumerTestRepository()
        val now = 1_800_000_000_000L
        repo.items.add(reminder("future", now + 3_600_000L, ReminderState.SET))
        repo.items.add(reminder("overdue", now - 1_000L, ReminderState.SET))
        repo.items.add(reminder("fired", now - 7_200_000L, ReminderState.FIRED))
        val scheduler = RecordingScheduler()
        val notified = mutableListOf<String>()
        val fireHandler = ReminderFireHandler(repo, { notified.add(it.id) }, now = { now })

        val count = ReminderResumer(repo, scheduler, fireHandler, now = { now }).resume()

        assertEquals(1, count)
        assertEquals(setOf("future"), scheduler.scheduledIds)
        assertEquals(ReminderState.FIRED, repo.getById("overdue")!!.state)
        assertEquals(listOf("overdue"), notified)
        assertFalse("fired" in scheduler.scheduledIds)
        assertEquals(emptyList<ReminderJournalEvent>(), repo.getById("fired")!!.journal)
    }

    @Test
    fun `просроченное SET без fireHandler не ставится и не теряет состояние`() = kotlinx.coroutines.test.runTest {
        val repo = RecordingResumerTestRepository()
        val now = 1_800_000_000_000L
        repo.items.add(reminder("overdue", now - 1_000L, ReminderState.SET))
        val scheduler = RecordingScheduler()

        val count = ReminderResumer(repo, scheduler, now = { now }).resume()

        assertEquals(0, count)
        assertTrue(scheduler.scheduledIds.isEmpty())
        assertEquals(ReminderState.SET, repo.getById("overdue")!!.state)
    }

    private fun reminder(
        id: String,
        dueAt: Long,
        state: ReminderState,
        journal: List<ReminderJournalEvent> = emptyList()
    ): Reminder = Reminder(
        id = id,
        recordingId = null,
        text = "Напоминание",
        dueAtMillisZoned = dueAt,
        timeZone = "UTC",
        method = ReminderMethod.ROUTINE,
        state = state,
        createdAt = 1_000L,
        updatedAt = 1_000L,
        journal = journal
    )
}

private class RecordingResumerTestRepository : ReminderRepository {
    val items = mutableListOf<Reminder>()
    private val mutex = Mutex()

    override suspend fun add(reminder: Reminder) {
        mutex.withLock { items.add(reminder) }
    }

    override suspend fun update(reminder: Reminder) {
        mutex.withLock {
            val i = items.indexOfFirst { it.id == reminder.id }
            if (i != -1) items[i] = reminder
        }
    }

    override suspend fun delete(id: String) {
        mutex.withLock { items.removeAll { it.id == id } }
    }
    override suspend fun all(): List<Reminder> = mutex.withLock { items.toList() }
    override suspend fun getById(id: String): Reminder? = mutex.withLock {
        items.firstOrNull { it.id == id }
    }
}

private class RecordingScheduler : AlarmScheduler {
    private val scheduled = mutableSetOf<String>()
    val scheduledIds: Set<String> get() = scheduled

    override fun schedule(reminder: Reminder) {
        scheduled.add(reminder.id)
    }

    override fun cancel(id: String) {
        scheduled.remove(id)
    }

    override fun reschedule(reminder: Reminder) {
        scheduled.add(reminder.id)
    }
}

private class FailingFirstScheduler(private val failId: String) : AlarmScheduler {
    private val scheduled = mutableSetOf<String>()
    val scheduledIds: Set<String> get() = scheduled

    override fun schedule(reminder: Reminder) {
        if (reminder.id == failId) throw IllegalStateException("schedule down")
        scheduled.add(reminder.id)
    }

    override fun cancel(id: String) {
        scheduled.remove(id)
    }

    override fun reschedule(reminder: Reminder) {
        scheduled.add(reminder.id)
    }
}