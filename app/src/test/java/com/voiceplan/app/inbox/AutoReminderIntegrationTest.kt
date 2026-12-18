package com.voiceplan.app.inbox

import com.voiceplan.app.alarms.ReminderAutoScheduler
import com.voiceplan.app.data.InMemoryInboxRepository
import com.voiceplan.app.data.InMemoryReminderRepository
import com.voiceplan.app.data.InboxRepository
import com.voiceplan.app.domain.InMemoryAlarmScheduler
import com.voiceplan.app.domain.LabelProposal
import com.voiceplan.app.domain.Recording
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoReminderIntegrationTest {

    private val zone = ZoneId.of("Europe/Moscow")
    private val now = LocalDateTime.of(2025, 3, 19, 10, 0)
        .atZone(zone)
        .toInstant()
        .toEpochMilli()

    @Test
    fun `захват с временем создаёт связанное напоминание`() = runTest {
        val inbox = InMemoryInboxRepository()
        val reminders = InMemoryReminderRepository()
        val alarm = InMemoryAlarmScheduler()
        var nextId = 0
        val auto = ReminderAutoScheduler(
            reminders,
            alarm,
            now = { now },
            zone = { zone },
            newId = { "rem-${++nextId}" }
        )
        val viewModel = InboxViewModel(
            inbox,
            this,
            onRecorded = { recording -> launch { auto.onRecorded(recording) } },
            reminderRepository = reminders
        )
        advanceUntilIdle()

        viewModel.onInputChange("купить молоко через 20 минут")
        viewModel.capture()
        advanceUntilIdle()

        val record = viewModel.state.value.records.single()
        val reminder = reminders.all().single()
        assertEquals(record.id, reminder.recordingId)
        assertEquals(now + 20L * 60_000L, reminder.dueAtMillisZoned)
        assertTrue(alarm.scheduledIds.contains(reminder.id))
    }

    @Test
    fun `вторая запись получает своё напоминание`() = runTest {
        val inbox = InMemoryInboxRepository()
        val reminders = InMemoryReminderRepository()
        val alarm = InMemoryAlarmScheduler()
        var nextId = 0
        val auto = ReminderAutoScheduler(
            reminders,
            alarm,
            now = { now },
            zone = { zone },
            newId = { "rem-${++nextId}" }
        )
        val viewModel = InboxViewModel(
            inbox,
            this,
            onRecorded = { recording -> launch { auto.onRecorded(recording) } },
            reminderRepository = reminders
        )
        advanceUntilIdle()

        viewModel.onInputChange("купить молоко через 20 минут")
        viewModel.capture()
        advanceUntilIdle()
        viewModel.onInputChange("позвонить завтра в 9")
        viewModel.capture()
        advanceUntilIdle()

        val records = viewModel.state.value.records
        val all = reminders.all()
        assertEquals(2, records.size)
        assertEquals(2, all.size)
        assertEquals(records.map { it.id }.toSet(), all.map { it.recordingId }.toSet())
        assertNotEquals(all[0].recordingId, all[1].recordingId)
    }

    @Test
    fun `пустой ввод не создаёт напоминание`() = runTest {
        val reminders = InMemoryReminderRepository()
        val auto = ReminderAutoScheduler(
            reminders,
            InMemoryAlarmScheduler(),
            now = { now },
            zone = { zone }
        )
        val viewModel = InboxViewModel(
            InMemoryInboxRepository(),
            this,
            onRecorded = { recording -> launch { auto.onRecorded(recording) } },
            reminderRepository = reminders
        )
        advanceUntilIdle()

        viewModel.onInputChange("   ")
        viewModel.capture()
        advanceUntilIdle()

        assertTrue(reminders.all().isEmpty())
        assertTrue(viewModel.state.value.records.isEmpty())
    }

    @Test
    fun `сбой сохранения не создаёт напоминание`() = runTest {
        val reminders = InMemoryReminderRepository()
        val alarm = InMemoryAlarmScheduler()
        val auto = ReminderAutoScheduler(
            reminders,
            alarm,
            now = { now },
            zone = { zone }
        )
        val viewModel = InboxViewModel(
            FailingSaveInboxRepository(),
            this,
            onRecorded = { recording -> launch { auto.onRecorded(recording) } },
            reminderRepository = reminders
        )
        advanceUntilIdle()

        viewModel.onInputChange("купить молоко через 20 минут")
        viewModel.capture()
        advanceUntilIdle()

        assertEquals(InboxViewModel.UiError.SAVE_FAILED, viewModel.state.value.error)
        assertTrue(reminders.all().isEmpty())
        assertTrue(alarm.scheduledIds.isEmpty())
    }
}

private class FailingSaveInboxRepository : InboxRepository {
    override suspend fun add(recording: Recording) = throw IllegalStateException("save failed")
    override suspend fun all(): List<Recording> = emptyList()
    override suspend fun getById(id: String): Recording? = null
    override suspend fun confirm(id: String) = Unit
    override suspend fun delete(id: String) = Unit
    override suspend fun updateLabel(id: String, label: LabelProposal) = Unit
}