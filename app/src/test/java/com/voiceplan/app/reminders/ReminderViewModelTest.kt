package com.voiceplan.app.reminders

import com.voiceplan.app.data.InMemoryReminderRepository
import com.voiceplan.app.data.ReminderRepository
import com.voiceplan.app.domain.InMemoryAlarmScheduler
import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.ReminderMethod
import com.voiceplan.app.domain.ReminderState
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderViewModelTest {

    private val future: Long get() = System.currentTimeMillis() + 3_600_000L

    @Test
    fun `загрузка напоминаний при создании`() = runTest {
        val repository = SeededReminderRepository(listOf(reminder("r1", future)))
        val viewModel = ReminderViewModel(repository, this, InMemoryAlarmScheduler())
        advanceUntilIdle()
        assertEquals(1, viewModel.state.value.reminders.size)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `создание добавляет поставленное напоминание и планирует его`() = runTest {
        val repository = InMemoryReminderRepository()
        val scheduler = InMemoryAlarmScheduler()
        val viewModel = ReminderViewModel(repository, this, scheduler)
        advanceUntilIdle()

        viewModel.create("  Позвонить маме  ", future, "Europe/Moscow", ReminderMethod.CRITICAL)
        advanceUntilIdle()

        val created = viewModel.state.value.reminders.single()
        assertEquals("Позвонить маме", created.text)
        assertEquals(ReminderState.SET, created.state)
        assertEquals(ReminderMethod.CRITICAL, created.method)
        assertEquals("Europe/Moscow", created.timeZone)
        assertTrue(created.id in scheduler.scheduledIds)
        assertNull(viewModel.state.value.error)
        assertNull(viewModel.state.value.validationError)
    }

    @Test
    fun `пустой текст не создаёт напоминание`() = runTest {
        val repository = InMemoryReminderRepository()
        val scheduler = InMemoryAlarmScheduler()
        val viewModel = ReminderViewModel(repository, this, scheduler)
        advanceUntilIdle()

        viewModel.create("   ", future, "UTC", ReminderMethod.ROUTINE)
        advanceUntilIdle()

        assertTrue(viewModel.state.value.reminders.isEmpty())
        assertTrue(scheduler.scheduledIds.isEmpty())
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `время в прошлом не создаёт напоминание и даёт ошибку валидации`() = runTest {
        val repository = InMemoryReminderRepository()
        val scheduler = InMemoryAlarmScheduler()
        val viewModel = ReminderViewModel(repository, this, scheduler)
        advanceUntilIdle()

        viewModel.create(
            "Позвонить",
            System.currentTimeMillis() - 1_000L,
            "UTC",
            ReminderMethod.ROUTINE
        )
        advanceUntilIdle()

        assertTrue(viewModel.state.value.reminders.isEmpty())
        assertTrue(scheduler.scheduledIds.isEmpty())
        assertEquals(
            ReminderViewModel.ValidationError.PAST_DUE,
            viewModel.state.value.validationError
        )
    }

    @Test
    fun `complete переводит напоминание в DONE и снимает будильник`() = runTest {
        val repository = InMemoryReminderRepository()
        val scheduler = InMemoryAlarmScheduler()
        val viewModel = ReminderViewModel(repository, this, scheduler)
        advanceUntilIdle()
        viewModel.create("Позвонить", future, "UTC", ReminderMethod.ROUTINE)
        advanceUntilIdle()
        val id = viewModel.state.value.reminders.single().id

        viewModel.complete(id)
        advanceUntilIdle()

        assertEquals(ReminderState.DONE, viewModel.state.value.reminders.single().state)
        assertTrue(id !in scheduler.scheduledIds)
    }

    @Test
    fun `cancel переводит напоминание в CANCELLED и снимает будильник`() = runTest {
        val repository = InMemoryReminderRepository()
        val scheduler = InMemoryAlarmScheduler()
        val viewModel = ReminderViewModel(repository, this, scheduler)
        advanceUntilIdle()
        viewModel.create("Позвонить", future, "UTC", ReminderMethod.ROUTINE)
        advanceUntilIdle()
        val id = viewModel.state.value.reminders.single().id

        viewModel.cancel(id)
        advanceUntilIdle()

        assertEquals(ReminderState.CANCELLED, viewModel.state.value.reminders.single().state)
        assertTrue(id !in scheduler.scheduledIds)
    }

    @Test
    fun `ошибка сохранения даёт SAVE_FAILED`() = runTest {
        val repository = FlakyReminderRepository(failAdd = true)
        val viewModel = ReminderViewModel(repository, this, InMemoryAlarmScheduler())
        advanceUntilIdle()

        viewModel.create("Позвонить", future, "UTC", ReminderMethod.ROUTINE)
        advanceUntilIdle()

        assertEquals(ReminderViewModel.UiError.SAVE_FAILED, viewModel.state.value.error)
        assertTrue(viewModel.state.value.reminders.isEmpty())
    }

    @Test
    fun `ошибка загрузки даёт LOAD_FAILED и позволяет повторить`() = runTest {
        val repository = FailingReminderRepository()
        val viewModel = ReminderViewModel(repository, this, InMemoryAlarmScheduler())
        advanceUntilIdle()
        assertEquals(ReminderViewModel.UiError.LOAD_FAILED, viewModel.state.value.error)

        repository.fail = false
        viewModel.retry()
        advanceUntilIdle()
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `ошибка действия даёт ACTION_FAILED`() = runTest {
        val repository = FlakyReminderRepository()
        val viewModel = ReminderViewModel(repository, this, InMemoryAlarmScheduler())
        advanceUntilIdle()
        viewModel.create("Позвонить", future, "UTC", ReminderMethod.ROUTINE)
        advanceUntilIdle()
        val id = viewModel.state.value.reminders.single().id

        repository.failUpdate = true
        viewModel.complete(id)
        advanceUntilIdle()

        assertEquals(ReminderViewModel.UiError.ACTION_FAILED, viewModel.state.value.error)
    }

    @Test
    fun `ACTION_FAILED сбрасывается при новом действии`() = runTest {
        val repository = FlakyReminderRepository()
        val viewModel = ReminderViewModel(repository, this, InMemoryAlarmScheduler())
        advanceUntilIdle()
        viewModel.create("Позвонить", future, "UTC", ReminderMethod.ROUTINE)
        advanceUntilIdle()
        val id = viewModel.state.value.reminders.single().id

        repository.failUpdate = true
        viewModel.complete(id)
        advanceUntilIdle()
        assertEquals(ReminderViewModel.UiError.ACTION_FAILED, viewModel.state.value.error)

        repository.failUpdate = false
        viewModel.cancel(id)
        assertNull(viewModel.state.value.error)
        advanceUntilIdle()
        assertNull(viewModel.state.value.error)
        assertEquals(ReminderState.CANCELLED, viewModel.state.value.reminders.single().state)
    }

    private fun reminder(id: String, dueAt: Long): Reminder = Reminder(
        id = id,
        recordingId = null,
        text = "Напоминание",
        dueAtMillisZoned = dueAt,
        timeZone = "UTC",
        method = ReminderMethod.ROUTINE,
        state = ReminderState.SET,
        createdAt = 1_000L,
        updatedAt = 1_000L
    )
}

private class SeededReminderRepository(
    private val seed: List<Reminder>
) : ReminderRepository {
    override suspend fun add(reminder: Reminder) = Unit
    override suspend fun update(reminder: Reminder) = Unit
    override suspend fun delete(id: String) = Unit
    override suspend fun all(): List<Reminder> = seed
    override suspend fun getById(id: String): Reminder? = seed.firstOrNull { it.id == id }
}

private class FailingReminderRepository : ReminderRepository {
    var fail = true

    override suspend fun add(reminder: Reminder) = Unit
    override suspend fun update(reminder: Reminder) = Unit
    override suspend fun delete(id: String) = Unit

    override suspend fun all(): List<Reminder> {
        if (fail) throw IllegalStateException("db down")
        return emptyList()
    }

    override suspend fun getById(id: String): Reminder? = null
}

private class FlakyReminderRepository(
    private val failAdd: Boolean = false,
    private val delegate: InMemoryReminderRepository = InMemoryReminderRepository()
) : ReminderRepository {
    var failUpdate = false

    override suspend fun add(reminder: Reminder) {
        if (failAdd) throw IllegalStateException("add down")
        delegate.add(reminder)
    }

    override suspend fun update(reminder: Reminder) {
        if (failUpdate) throw IllegalStateException("update down")
        delegate.update(reminder)
    }

    override suspend fun delete(id: String) {
        delegate.delete(id)
    }

    override suspend fun all(): List<Reminder> = delegate.all()

    override suspend fun getById(id: String): Reminder? = delegate.getById(id)
}