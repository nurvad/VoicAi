package com.voiceplan.app.alarms

import com.voiceplan.app.data.InMemoryReminderRepository
import com.voiceplan.app.data.ReminderRepository
import com.voiceplan.app.domain.AlarmScheduler
import com.voiceplan.app.domain.InMemoryAlarmScheduler
import com.voiceplan.app.domain.LabelProposal
import com.voiceplan.app.domain.LabelSource
import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.ReminderJournal
import com.voiceplan.app.domain.ReminderMethod
import com.voiceplan.app.domain.ReminderState
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.ThoughtType
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderAutoSchedulerTest {

    private val zone = ZoneId.of("Europe/Moscow")
    private val now = millis(2025, 3, 19, 10, 0, zone)

    private fun scheduler(
        repo: ReminderRepository = InMemoryReminderRepository(),
        alarm: AlarmScheduler = InMemoryAlarmScheduler(),
        newId: List<String> = listOf("new-1")
    ): ReminderAutoScheduler {
        val ids = newId.toMutableList()
        return ReminderAutoScheduler(
            repo,
            alarm,
            now = { now },
            zone = { zone },
            newId = { if (ids.isEmpty()) "unused" else ids.removeAt(0) }
        )
    }

    @Test
    fun `запись с завтра в 10 создаёт напоминание и планирует его`() = runTest {
        val repo = InMemoryReminderRepository()
        val alarm = InMemoryAlarmScheduler()
        val auto = scheduler(repo, alarm)

        val reminder = auto.onRecorded(recording("r-1", "купить молоко завтра в 10"))

        assertEquals("new-1", reminder?.id)
        assertEquals("r-1", reminder?.recordingId)
        assertEquals(ReminderMethod.CRITICAL, reminder?.method)
        assertEquals(ReminderState.SET, reminder?.state)
        assertEquals("купить молоко завтра в 10", reminder?.text)
        assertEquals(millis(2025, 3, 20, 10, 0, zone), reminder?.dueAtMillisZoned)
        assertEquals(zone.id, reminder?.timeZone)
        assertEquals(listOf(ReminderJournal.scheduled(now)), reminder?.journal)
        assertEquals(listOf("new-1"), repo.all().map { it.id })
        assertTrue(alarm.scheduledIds.contains("new-1"))
    }

    @Test
    fun `повторный вызов для той же записи не создаёт второй`() = runTest {
        val repo = InMemoryReminderRepository()
        val alarm = InMemoryAlarmScheduler()
        val auto = scheduler(repo, alarm, newId = listOf("a", "b"))

        val first = auto.onRecorded(recording("r-1", "купить молоко завтра в 10"))
        val second = auto.onRecorded(recording("r-1", "купить молоко завтра в 10"))

        assertEquals("a", first?.id)
        assertNull(second)
        assertEquals(1, repo.all().size)
        assertEquals(listOf("a"), alarm.scheduledIds.toList())
    }

    @Test
    fun `существующее CANCELLED или DONE блокирует создание`() = runTest {
        val repo = InMemoryReminderRepository()
        repo.add(reminder("old", "r-1", ReminderState.CANCELLED))
        val alarm = InMemoryAlarmScheduler()
        val auto = scheduler(repo, alarm)

        assertNull(auto.onRecorded(recording("r-1", "купить молоко завтра в 10")))
        assertEquals(1, repo.all().size)
    }

    @Test
    fun `запись без времени не создаёт напоминание`() = runTest {
        val repo = InMemoryReminderRepository()
        val alarm = InMemoryAlarmScheduler()
        val auto = scheduler(repo, alarm)

        assertNull(auto.onRecorded(recording("r-1", "купить молоко")))
        assertTrue(repo.all().isEmpty())
        assertTrue(alarm.scheduledIds.isEmpty())
    }

    @Test
    fun `вчера в 10 не создаёт напоминание`() = runTest {
        val repo = InMemoryReminderRepository()
        val alarm = InMemoryAlarmScheduler()
        val auto = scheduler(repo, alarm)

        assertNull(auto.onRecorded(recording("r-1", "вчера в 10")))
        assertTrue(repo.all().isEmpty())
    }

    @Test
    fun `прошедшее сегодня не создаёт напоминание`() = runTest {
        val repo = InMemoryReminderRepository()
        val alarm = InMemoryAlarmScheduler()
        val auto = scheduler(repo, alarm)

        assertNull(auto.onRecorded(recording("r-1", "сегодня в 09:00")))
        assertTrue(repo.all().isEmpty())
    }

    @Test
    fun `сбой add возвращает null`() = runTest {
        val repo = FailingAddRepository()
        val alarm = InMemoryAlarmScheduler()
        val auto = scheduler(repo, alarm)

        assertNull(auto.onRecorded(recording("r-1", "купить молоко завтра в 10")))
        assertTrue(alarm.scheduledIds.isEmpty())
    }

    @Test
    fun `сбой schedule компенсирует удалением и возвращает null`() = runTest {
        val repo = InMemoryReminderRepository()
        val auto = scheduler(repo, ThrowingScheduler())

        assertNull(auto.onRecorded(recording("r-1", "купить молоко завтра в 10")))
        assertTrue(repo.all().isEmpty())
    }

    @Test
    fun `CancellationException пробрасывается из add`() = runTest {
        val auto = scheduler(CancellingAddRepository(), InMemoryAlarmScheduler())
        var thrown: CancellationException? = null
        try {
            auto.onRecorded(recording("r-1", "купить молоко завтра в 10"))
        } catch (e: CancellationException) {
            thrown = e
        }
        assertEquals("add cancelled", thrown?.message)
    }

    @Test
    fun `CancellationException пробрасывается из schedule`() = runTest {
        val repo = InMemoryReminderRepository()
        val auto = scheduler(repo, CancellingScheduler())
        var thrown: CancellationException? = null
        try {
            auto.onRecorded(recording("r-1", "купить молоко завтра в 10"))
        } catch (e: CancellationException) {
            thrown = e
        }
        assertEquals("schedule cancelled", thrown?.message)
        assertTrue(repo.all().isEmpty())
    }

    @Test
    fun `сбой schedule при отменённой корутине всё равно удаляет напоминание`() = runTest {
        val repo = SlowDeleteRepository()
        val auto = scheduler(repo, ThrowingScheduler())
        val job = launch { auto.onRecorded(recording("r-1", "купить молоко завтра в 10")) }
        runCurrent()
        job.cancel()
        advanceUntilIdle()
        assertTrue(repo.deleteCompleted)
        assertTrue(repo.all().isEmpty())
    }

    @Test
    fun `инжектированные now и zone используются`() = runTest {
        val repo = InMemoryReminderRepository()
        val alarm = InMemoryAlarmScheduler()
        val auto = scheduler(repo, alarm, newId = listOf("x"))

        val reminder = auto.onRecorded(recording("r-1", "завтра в 9"))

        assertEquals(millis(2025, 3, 20, 9, 0, zone), reminder?.dueAtMillisZoned)
        assertEquals(zone.id, reminder?.timeZone)
        assertEquals(now, reminder?.createdAt)
        assertEquals(now, reminder?.updatedAt)
    }

    private fun recording(id: String, text: String) = Recording(
        id = id,
        text = text,
        label = LabelProposal(ThoughtType.TASK, 70, LabelSource.RULES),
        createdAt = now
    )

    private fun reminder(id: String, recordingId: String, state: ReminderState) = Reminder(
        id = id,
        recordingId = recordingId,
        text = "Напоминание",
        dueAtMillisZoned = millis(2025, 3, 20, 10, 0, zone),
        timeZone = zone.id,
        method = ReminderMethod.CRITICAL,
        state = state,
        createdAt = now,
        updatedAt = now,
        journal = emptyList()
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

private class FailingAddRepository : ReminderRepository {
    override suspend fun add(reminder: Reminder) = throw IllegalStateException("add failed")
    override suspend fun update(reminder: Reminder) = Unit
    override suspend fun delete(id: String) = Unit
    override suspend fun all(): List<Reminder> = emptyList()
    override suspend fun getById(id: String): Reminder? = null
}

private class CancellingAddRepository : ReminderRepository {
    override suspend fun add(reminder: Reminder) =
        throw CancellationException("add cancelled")
    override suspend fun update(reminder: Reminder) = Unit
    override suspend fun delete(id: String) = Unit
    override suspend fun all(): List<Reminder> = emptyList()
    override suspend fun getById(id: String): Reminder? = null
}

private class ThrowingScheduler : AlarmScheduler {
    override fun schedule(reminder: Reminder) = throw IllegalStateException("schedule failed")
    override fun cancel(id: String) = Unit
    override fun reschedule(reminder: Reminder) = throw IllegalStateException("reschedule failed")
}

private class CancellingScheduler : AlarmScheduler {
    override fun schedule(reminder: Reminder) = throw CancellationException("schedule cancelled")
    override fun cancel(id: String) = Unit
    override fun reschedule(reminder: Reminder) = throw CancellationException("reschedule cancelled")
}

private class SlowDeleteRepository : ReminderRepository {
    private val delegate = InMemoryReminderRepository()
    var deleteCompleted = false

    override suspend fun add(reminder: Reminder) = delegate.add(reminder)
    override suspend fun update(reminder: Reminder) = delegate.update(reminder)
    override suspend fun delete(id: String) {
        delay(50)
        delegate.delete(id)
        deleteCompleted = true
    }
    override suspend fun all(): List<Reminder> = delegate.all()
    override suspend fun getById(id: String): Reminder? = delegate.getById(id)
}