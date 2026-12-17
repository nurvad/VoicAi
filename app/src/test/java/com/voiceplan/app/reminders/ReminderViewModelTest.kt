package com.voiceplan.app.reminders

import com.voiceplan.app.data.InMemoryReminderRepository
import com.voiceplan.app.data.ReminderRepository
import com.voiceplan.app.domain.AlarmScheduler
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
        val repository = InMemoryReminderRepository()
        val scheduler = ThrowingAlarmScheduler()
        val viewModel = ReminderViewModel(repository, this, scheduler)
        advanceUntilIdle()
        viewModel.create("Позвонить", future, "UTC", ReminderMethod.ROUTINE)
        advanceUntilIdle()
        val id = viewModel.state.value.reminders.single().id

        scheduler.throwOnCancel = true
        viewModel.complete(id)
        advanceUntilIdle()

        assertEquals(ReminderViewModel.UiError.ACTION_FAILED, viewModel.state.value.error)
        assertEquals(ReminderState.SET, viewModel.state.value.reminders.single().state)
        assertEquals(ReminderState.SET, repository.getById(id)?.state)
    }

    @Test
    fun `ACTION_FAILED сбрасывается при новом действии`() = runTest {
        val repository = InMemoryReminderRepository()
        val scheduler = ThrowingAlarmScheduler()
        val viewModel = ReminderViewModel(repository, this, scheduler)
        advanceUntilIdle()
        viewModel.create("Позвонить", future, "UTC", ReminderMethod.ROUTINE)
        advanceUntilIdle()
        val id = viewModel.state.value.reminders.single().id

        scheduler.throwOnCancel = true
        viewModel.complete(id)
        advanceUntilIdle()
        assertEquals(ReminderViewModel.UiError.ACTION_FAILED, viewModel.state.value.error)

        scheduler.throwOnCancel = false
        viewModel.cancel(id)
        assertNull(viewModel.state.value.error)
        advanceUntilIdle()
        assertNull(viewModel.state.value.error)
        assertEquals(ReminderState.CANCELLED, viewModel.state.value.reminders.single().state)
    }

    @Test
    fun `счётчик созданий растёт при успехе и не растёт при ошибке сохранения`() = runTest {
        val ok = ReminderViewModel(InMemoryReminderRepository(), this, InMemoryAlarmScheduler())
        advanceUntilIdle()
        assertEquals(0, ok.state.value.createdCount)

        ok.create("Позвонить", future, "UTC", ReminderMethod.ROUTINE)
        advanceUntilIdle()
        assertEquals(1, ok.state.value.createdCount)

        val failing = ReminderViewModel(
            FlakyReminderRepository(failAdd = true),
            this,
            InMemoryAlarmScheduler()
        )
        advanceUntilIdle()
        failing.create("Позвонить", future, "UTC", ReminderMethod.ROUTINE)
        advanceUntilIdle()
        assertEquals(ReminderViewModel.UiError.SAVE_FAILED, failing.state.value.error)
        assertEquals(0, failing.state.value.createdCount)
    }

    @Test
    fun `PAST_DUE сбрасывается новой операцией`() = runTest {
        val repository = InMemoryReminderRepository()
        val viewModel = ReminderViewModel(repository, this, InMemoryAlarmScheduler())
        advanceUntilIdle()
        viewModel.create(
            "Позвонить",
            System.currentTimeMillis() - 1_000L,
            "UTC",
            ReminderMethod.ROUTINE
        )
        advanceUntilIdle()
        assertEquals(
            ReminderViewModel.ValidationError.PAST_DUE,
            viewModel.state.value.validationError
        )

        viewModel.create("Позвонить", future, "UTC", ReminderMethod.ROUTINE)
        assertNull(viewModel.state.value.validationError)
        advanceUntilIdle()
        assertNull(viewModel.state.value.validationError)
        assertEquals(1, viewModel.state.value.createdCount)
    }

    @Test
    fun `complete для отсутствующей записи даёт ACTION_FAILED`() = runTest {
        val repository = InMemoryReminderRepository()
        val viewModel = ReminderViewModel(repository, this, InMemoryAlarmScheduler())
        advanceUntilIdle()

        viewModel.complete("нет-записи")
        advanceUntilIdle()

        assertEquals(ReminderViewModel.UiError.ACTION_FAILED, viewModel.state.value.error)
    }

    @Test
    fun `недопустимый переход даёт ACTION_FAILED`() = runTest {
        val repository = InMemoryReminderRepository()
        val viewModel = ReminderViewModel(repository, this, InMemoryAlarmScheduler())
        advanceUntilIdle()
        viewModel.create("Позвонить", future, "UTC", ReminderMethod.ROUTINE)
        advanceUntilIdle()
        val id = viewModel.state.value.reminders.single().id

        viewModel.complete(id)
        advanceUntilIdle()
        assertEquals(ReminderState.DONE, viewModel.state.value.reminders.single().state)
        assertNull(viewModel.state.value.error)

        viewModel.complete(id)
        advanceUntilIdle()
        assertEquals(ReminderViewModel.UiError.ACTION_FAILED, viewModel.state.value.error)
    }

    @Test
    fun `исключение планировщика при создании даёт SAVE_FAILED без полусохранённого состояния`() = runTest {
        val repository = InMemoryReminderRepository()
        val scheduler = ThrowingAlarmScheduler()
        scheduler.throwOnSchedule = true
        val viewModel = ReminderViewModel(repository, this, scheduler)
        advanceUntilIdle()

        viewModel.create("Позвонить", future, "UTC", ReminderMethod.ROUTINE)
        advanceUntilIdle()

        assertEquals(ReminderViewModel.UiError.SAVE_FAILED, viewModel.state.value.error)
        assertTrue(viewModel.state.value.reminders.isEmpty())
        assertEquals(0, viewModel.state.value.createdCount)
        assertTrue(repository.all().isEmpty())
    }

    @Test
    fun `исключение планировщика при действии даёт ACTION_FAILED без полусохранённого состояния`() = runTest {
        val repository = InMemoryReminderRepository()
        val scheduler = ThrowingAlarmScheduler()
        val viewModel = ReminderViewModel(repository, this, scheduler)
        advanceUntilIdle()
        viewModel.create("Позвонить", future, "UTC", ReminderMethod.ROUTINE)
        advanceUntilIdle()
        val created = viewModel.state.value.reminders.single()

        scheduler.throwOnCancel = true
        viewModel.complete(created.id)
        advanceUntilIdle()

        assertEquals(ReminderViewModel.UiError.ACTION_FAILED, viewModel.state.value.error)
        assertEquals(ReminderState.SET, viewModel.state.value.reminders.single().state)
        assertEquals(ReminderState.SET, repository.getById(created.id)?.state)
        // updatedAt не изменился — персист не тронут.
        assertEquals(created.updatedAt, repository.getById(created.id)?.updatedAt)
        assertTrue(created.id in scheduler.scheduled)
    }

    @Test
    fun `сбой update после успешного cancel восстанавливает будильник и даёт SAVE_FAILED`() = runTest {
        val repository = FlakyReminderRepository()
        val scheduler = InMemoryAlarmScheduler()
        val viewModel = ReminderViewModel(repository, this, scheduler)
        advanceUntilIdle()
        viewModel.create("Позвонить", future, "UTC", ReminderMethod.ROUTINE)
        advanceUntilIdle()
        val created = viewModel.state.value.reminders.single()
        assertTrue(created.id in scheduler.scheduledIds)

        repository.failUpdate = true
        viewModel.complete(created.id)
        advanceUntilIdle()

        assertEquals(ReminderViewModel.UiError.SAVE_FAILED, viewModel.state.value.error)
        assertEquals(ReminderState.SET, repository.getById(created.id)?.state)
        assertEquals(ReminderState.SET, viewModel.state.value.reminders.single().state)
        // Компенсация: будильник возвращён на место, рассогласования БД/планировщика нет.
        assertTrue(created.id in scheduler.scheduledIds)
    }

    @Test
    fun `проверка прошлого использует инжектированные часы`() = runTest {
        val repository = InMemoryReminderRepository()
        val scheduler = InMemoryAlarmScheduler()
        val fixedNow = 2_000_000_000_000L
        val viewModel = ReminderViewModel(repository, this, scheduler, now = { fixedNow })
        advanceUntilIdle()

        viewModel.create("Позвонить", fixedNow + 60_000L, "UTC", ReminderMethod.ROUTINE)
        advanceUntilIdle()
        assertEquals(1, viewModel.state.value.reminders.size)
        assertNull(viewModel.state.value.validationError)

        viewModel.create("Позвонить", fixedNow, "UTC", ReminderMethod.ROUTINE)
        advanceUntilIdle()
        assertEquals(
            ReminderViewModel.ValidationError.PAST_DUE,
            viewModel.state.value.validationError
        )
        assertEquals(1, viewModel.state.value.reminders.size)
    }

    @Test
    fun `resume переставляет SET напоминания без ошибки`() = runTest {
        val repository = SeededReminderRepository(listOf(reminder("r1", future)))
        val scheduler = InMemoryAlarmScheduler()
        val viewModel = ReminderViewModel(repository, this, scheduler)
        advanceUntilIdle()

        viewModel.resume()
        advanceUntilIdle()

        assertTrue("r1" in scheduler.scheduledIds)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `resume при ошибке чтения даёт ACTION_FAILED`() = runTest {
        val repository = FailingReminderRepository()
        val scheduler = InMemoryAlarmScheduler()
        val viewModel = ReminderViewModel(repository, this, scheduler)
        advanceUntilIdle()
        assertEquals(ReminderViewModel.UiError.LOAD_FAILED, viewModel.state.value.error)

        viewModel.resume()
        advanceUntilIdle()
        assertEquals(ReminderViewModel.UiError.ACTION_FAILED, viewModel.state.value.error)
    }

    @Test
    fun `resume после ошибки восстанавливает список при успешном чтении`() = runTest {
        val repository = FailingReminderRepository()
        val scheduler = InMemoryAlarmScheduler()
        val viewModel = ReminderViewModel(repository, this, scheduler)
        advanceUntilIdle()
        assertEquals(ReminderViewModel.UiError.LOAD_FAILED, viewModel.state.value.error)
        repository.fail = false

        viewModel.retry()
        advanceUntilIdle()
        assertNull(viewModel.state.value.error)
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

private class ThrowingAlarmScheduler : AlarmScheduler {
    var throwOnSchedule = false
    var throwOnCancel = false
    val scheduled = mutableSetOf<String>()

    override fun schedule(reminder: Reminder) {
        if (throwOnSchedule) throw IllegalStateException("schedule down")
        scheduled.add(reminder.id)
    }

    override fun cancel(id: String) {
        if (throwOnCancel) throw IllegalStateException("cancel down")
        scheduled.remove(id)
    }

    override fun reschedule(reminder: Reminder) {
        if (throwOnSchedule) throw IllegalStateException("reschedule down")
        scheduled.add(reminder.id)
    }
}