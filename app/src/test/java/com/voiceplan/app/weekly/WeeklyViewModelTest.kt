package com.voiceplan.app.weekly

import com.voiceplan.app.data.InMemoryInboxRepository
import com.voiceplan.app.data.InMemoryListRepository
import com.voiceplan.app.data.InMemoryReminderRepository
import com.voiceplan.app.data.InboxRepository
import com.voiceplan.app.data.ListRepository
import com.voiceplan.app.data.ReminderRepository
import com.voiceplan.app.domain.LabelProposal
import com.voiceplan.app.domain.LabelSource
import com.voiceplan.app.domain.ListItem
import com.voiceplan.app.domain.ListKind
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.ReminderMethod
import com.voiceplan.app.domain.ReminderState
import com.voiceplan.app.domain.ThoughtType
import com.voiceplan.app.domain.VoicePlanList
import com.voiceplan.app.domain.WeekRange
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeeklyViewModelTest {

    private val fixedNow = ZonedDateTime.of(2025, 3, 19, 12, 0, 0, 0, ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()

    @Test
    fun `refresh считает метрики по всем репозиториям и диапазон недели`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r1", confirmed = true))
        inbox.add(recording("r2", confirmed = false))
        val lists = InMemoryListRepository()
        val list = lists.addList("Продукты", ListKind.GROCERIES)
        val done = lists.addItem(list.id, "Молоко")!!
        lists.toggleItem(done.id)
        lists.addItem(list.id, "Хлеб")
        val reminders = InMemoryReminderRepository()
        reminders.add(reminder("rem1", ReminderState.DONE))
        reminders.add(reminder("rem2", ReminderState.SET))

        val viewModel = WeeklyViewModel(
            inbox,
            lists,
            reminders,
            this,
            now = { fixedNow },
            zone = { ZoneOffset.UTC }
        )
        viewModel.refresh()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertNull(state.error)
        val metrics = state.metrics!!
        assertEquals(2, metrics.captured)
        assertEquals(1, metrics.confirmed)
        assertEquals(1, metrics.hanging)
        assertEquals(2, metrics.doneInApp)
        assertEquals(1, metrics.confirmedWithoutReschedule)
        assertEquals(
            WeekRange(LocalDate.of(2025, 3, 17), LocalDate.of(2025, 3, 23)),
            state.weekRange
        )
    }

    @Test
    fun `сбой любого репозитория даёт LOAD_FAILED`() = runTest {
        val failingInbox = object : InboxRepository {
            override suspend fun add(recording: Recording) = Unit
            override suspend fun all(): List<Recording> = throw IllegalStateException("inbox down")
            override suspend fun getById(id: String): Recording? = null
            override suspend fun confirm(id: String) = Unit
            override suspend fun delete(id: String) = Unit
        }
        val failingLists = object : ListRepository {
            override suspend fun addList(name: String, kind: ListKind): VoicePlanList =
                throw IllegalStateException("lists down")
            override suspend fun addItem(listId: String, text: String): ListItem? = null
            override suspend fun addSubItem(parentItemId: String, text: String): ListItem? = null
            override suspend fun toggleItem(itemId: String) = Unit
            override suspend fun lists(): List<VoicePlanList> =
                throw IllegalStateException("lists down")
            override suspend fun itemsOf(listId: String): List<ListItem> =
                throw IllegalStateException("items down")
        }
        val failingReminders = object : ReminderRepository {
            override suspend fun add(reminder: Reminder) = Unit
            override suspend fun update(reminder: Reminder) = Unit
            override suspend fun delete(id: String) = Unit
            override suspend fun all(): List<Reminder> =
                throw IllegalStateException("reminders down")
            override suspend fun getById(id: String): Reminder? = null
        }

        val cases = listOf(
            WeeklyViewModel(failingInbox, InMemoryListRepository(), InMemoryReminderRepository(), this),
            WeeklyViewModel(InMemoryInboxRepository(), failingLists, InMemoryReminderRepository(), this),
            WeeklyViewModel(InMemoryInboxRepository(), InMemoryListRepository(), failingReminders, this)
        )
        for (viewModel in cases) {
            viewModel.refresh()
            advanceUntilIdle()
            assertEquals(WeeklyViewModel.UiError.LOAD_FAILED, viewModel.state.value.error)
        }
    }

    @Test
    fun `retry после восстановления даёт успех и сбрасывает ошибку`() = runTest {
        val inbox = FlakyInboxRepository()
        val viewModel = WeeklyViewModel(
            inbox,
            InMemoryListRepository(),
            InMemoryReminderRepository(),
            this,
            now = { fixedNow },
            zone = { ZoneOffset.UTC }
        )
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(WeeklyViewModel.UiError.LOAD_FAILED, viewModel.state.value.error)

        inbox.fail = false
        viewModel.retry()
        advanceUntilIdle()
        assertNull(viewModel.state.value.error)
        assertEquals(0, viewModel.state.value.metrics!!.captured)
        assertEquals(
            WeekRange(LocalDate.of(2025, 3, 17), LocalDate.of(2025, 3, 23)),
            viewModel.state.value.weekRange
        )
    }

    @Test
    fun `weekRange использует переданную зону`() = runTest {
        val lateUtc = ZonedDateTime.of(2025, 1, 5, 22, 30, 0, 0, ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val viewModel = WeeklyViewModel(
            InMemoryInboxRepository(),
            InMemoryListRepository(),
            InMemoryReminderRepository(),
            this,
            now = { lateUtc },
            zone = { ZoneId.of("Europe/Moscow") }
        )
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(
            WeekRange(LocalDate.of(2025, 1, 6), LocalDate.of(2025, 1, 12)),
            viewModel.state.value.weekRange
        )
    }

    private fun recording(id: String, confirmed: Boolean): Recording = Recording(
        id = id,
        text = "Текст",
        label = LabelProposal(
            type = ThoughtType.TASK,
            confidence = 85,
            source = LabelSource.RULES
        ),
        createdAt = 1_000L,
        confirmed = confirmed
    )

    private fun reminder(id: String, state: ReminderState): Reminder = Reminder(
        id = id,
        recordingId = null,
        text = "Напоминание",
        dueAtMillisZoned = 1_000L,
        timeZone = "UTC",
        method = ReminderMethod.ROUTINE,
        state = state,
        createdAt = 1_000L,
        updatedAt = 1_000L
    )
}

private class FlakyInboxRepository : InboxRepository {
    var fail = true

    override suspend fun add(recording: Recording) = Unit

    override suspend fun all(): List<Recording> {
        if (fail) throw IllegalStateException("inbox down")
        return emptyList()
    }

    override suspend fun getById(id: String): Recording? = null
    override suspend fun confirm(id: String) = Unit
    override suspend fun delete(id: String) = Unit
}