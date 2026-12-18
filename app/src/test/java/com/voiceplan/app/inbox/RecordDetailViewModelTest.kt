package com.voiceplan.app.inbox

import com.voiceplan.app.data.InMemoryListRepository
import com.voiceplan.app.data.InMemoryReminderRepository
import com.voiceplan.app.data.ListRepository
import com.voiceplan.app.data.ReminderRepository
import com.voiceplan.app.domain.ListItem
import com.voiceplan.app.domain.ListItemState
import com.voiceplan.app.domain.ListKind
import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.ReminderState
import com.voiceplan.app.domain.VoicePlanList
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordDetailViewModelTest {

    @Test
    fun `load отдаёт только списки этой записи и их пункты`() = runTest {
        val lists = InMemoryListRepository()
        val own = lists.addRecordingList("Продукты", ListKind.GROCERIES, "r-1")
        lists.addRecordingItem(own.id, "Молоко", "r-1", 0)
        lists.addRecordingItem(own.id, "Хлеб", "r-1", 1)
        val other = lists.addRecordingList("Дела", ListKind.TASKS, "r-2")
        lists.addRecordingItem(other.id, "Позвонить", "r-2", 0)
        lists.addList("Ручной", ListKind.TASKS)
        val vm = RecordDetailViewModel(lists, InMemoryReminderRepository(), this)

        vm.load("r-1")
        advanceUntilIdle()

        val state = vm.state.value
        assertEquals("r-1", state.recordingId)
        assertEquals(listOf(own.id), state.lists.map { it.id })
        assertEquals(listOf("Молоко", "Хлеб"), state.itemsByList[own.id]!!.map { it.text })
        assertNull(state.error)
    }

    @Test
    fun `load без списков даёт пустые коллекции без ошибки`() = runTest {
        val vm = RecordDetailViewModel(InMemoryListRepository(), InMemoryReminderRepository(), this)

        vm.load("r-none")
        advanceUntilIdle()

        val state = vm.state.value
        assertEquals("r-none", state.recordingId)
        assertTrue(state.lists.isEmpty())
        assertTrue(state.itemsByList.isEmpty())
        assertNull(state.error)
    }

    @Test
    fun `повторный load с другим recordingId заменяет данные`() = runTest {
        val lists = InMemoryListRepository()
        val first = lists.addRecordingList("Первая", ListKind.TASKS, "r-1")
        lists.addRecordingItem(first.id, "A", "r-1", 0)
        val second = lists.addRecordingList("Вторая", ListKind.GROCERIES, "r-2")
        lists.addRecordingItem(second.id, "B", "r-2", 0)
        val vm = RecordDetailViewModel(lists, InMemoryReminderRepository(), this)

        vm.load("r-1")
        advanceUntilIdle()
        vm.load("r-2")
        advanceUntilIdle()

        val state = vm.state.value
        assertEquals("r-2", state.recordingId)
        assertEquals(listOf(second.id), state.lists.map { it.id })
        assertEquals(listOf("B"), state.itemsByList[second.id]!!.map { it.text })
        assertNull(state.itemsByList[first.id])
    }

    @Test
    fun `toggleItem переключает OPEN и DONE в состоянии и в репозитории`() = runTest {
        val lists = InMemoryListRepository()
        val list = lists.addRecordingList("Продукты", ListKind.GROCERIES, "r-1")
        val item = lists.addRecordingItem(list.id, "Молоко", "r-1", 0)!!
        val vm = RecordDetailViewModel(lists, InMemoryReminderRepository(), this)
        vm.load("r-1")
        advanceUntilIdle()
        assertEquals(ListItemState.OPEN, vm.state.value.itemsByList[list.id]!!.single().state)

        vm.toggleItem(item.id)
        advanceUntilIdle()
        assertEquals(ListItemState.DONE, vm.state.value.itemsByList[list.id]!!.single().state)
        assertEquals(ListItemState.DONE, lists.itemsOf(list.id).single().state)

        vm.toggleItem(item.id)
        advanceUntilIdle()
        assertEquals(ListItemState.OPEN, vm.state.value.itemsByList[list.id]!!.single().state)
        assertEquals(ListItemState.OPEN, lists.itemsOf(list.id).single().state)
        assertNull(vm.state.value.error)
    }

    @Test
    fun `toggleItem до load ничего не делает`() = runTest {
        val lists = FlakyListRepository()
        val vm = RecordDetailViewModel(lists, InMemoryReminderRepository(), this)

        vm.toggleItem("любой")
        advanceUntilIdle()

        assertEquals(0, lists.toggleCalls)
        assertNull(vm.state.value.error)
    }

    @Test
    fun `сбой toggleItem даёт ACTION_FAILED и состояние перечитано`() = runTest {
        val lists = FlakyListRepository()
        val list = lists.addRecordingList("Продукты", ListKind.GROCERIES, "r-1")
        val item = lists.addRecordingItem(list.id, "Молоко", "r-1", 0)!!
        val vm = RecordDetailViewModel(lists, InMemoryReminderRepository(), this)
        vm.load("r-1")
        advanceUntilIdle()
        lists.failToggle = true

        vm.toggleItem(item.id)
        advanceUntilIdle()

        assertEquals(RecordDetailViewModel.UiError.ACTION_FAILED, vm.state.value.error)
        assertEquals(ListItemState.OPEN, vm.state.value.itemsByList[list.id]!!.single().state)
        assertEquals(listOf(item.id), vm.state.value.lists.flatMap { l ->
            vm.state.value.itemsByList[l.id].orEmpty().map { it.id }
        })
    }

    @Test
    fun `сбой load при уже показанных данных ставит LOAD_FAILED и не обнуляет списки`() = runTest {
        val lists = FlakyListRepository()
        val list = lists.addRecordingList("Продукты", ListKind.GROCERIES, "r-1")
        lists.addRecordingItem(list.id, "Молоко", "r-1", 0)
        val vm = RecordDetailViewModel(lists, InMemoryReminderRepository(), this)
        vm.load("r-1")
        advanceUntilIdle()
        assertEquals(listOf(list.id), vm.state.value.lists.map { it.id })

        lists.failLists = true
        vm.retry()
        advanceUntilIdle()

        assertEquals(RecordDetailViewModel.UiError.LOAD_FAILED, vm.state.value.error)
        assertEquals(listOf(list.id), vm.state.value.lists.map { it.id })
        assertEquals(1, vm.state.value.itemsByList[list.id]!!.size)
    }

    @Test
    fun `сбой load до первых данных даёт LOAD_FAILED и пустые списки`() = runTest {
        val lists = FlakyListRepository()
        val list = lists.addRecordingList("Продукты", ListKind.GROCERIES, "r-1")
        lists.addRecordingItem(list.id, "Молоко", "r-1", 0)
        lists.failLists = true
        val vm = RecordDetailViewModel(lists, InMemoryReminderRepository(), this)

        vm.load("r-1")
        advanceUntilIdle()
        assertEquals(RecordDetailViewModel.UiError.LOAD_FAILED, vm.state.value.error)
        assertTrue(vm.state.value.lists.isEmpty())
        assertTrue(vm.state.value.itemsByList.isEmpty())
        assertEquals("r-1", vm.state.value.recordingId)

        lists.failLists = false
        vm.retry()
        advanceUntilIdle()
        assertNull(vm.state.value.error)
        assertEquals(listOf(list.id), vm.state.value.lists.map { it.id })
        assertEquals(1, vm.state.value.itemsByList[list.id]!!.size)
    }

    @Test
    fun `load отдаёт напоминания только этой записи`() = runTest {
        val reminders = InMemoryReminderRepository()
        reminders.add(reminder("rem-1", "r-1"))
        reminders.add(reminder("rem-2", "r-2"))
        val vm = RecordDetailViewModel(InMemoryListRepository(), reminders, this)

        vm.load("r-1")
        advanceUntilIdle()

        assertEquals(listOf("rem-1"), vm.state.value.reminders.map { it.id })
        assertNull(vm.state.value.error)
    }

    @Test
    fun `сбой reminderRepository не валит списки и не ставит ошибку`() = runTest {
        val lists = InMemoryListRepository()
        val list = lists.addRecordingList("Продукты", ListKind.GROCERIES, "r-1")
        lists.addRecordingItem(list.id, "Молоко", "r-1", 0)
        val vm = RecordDetailViewModel(lists, FailingReminderRepository(), this)

        vm.load("r-1")
        advanceUntilIdle()

        assertNull(vm.state.value.error)
        assertEquals(listOf(list.id), vm.state.value.lists.map { it.id })
        assertTrue(vm.state.value.reminders.isEmpty())
    }

    @Test
    fun `сбой перечитывания при toggleItem сохраняет прежние данные и ставит LOAD_FAILED`() = runTest {
        val lists = FlakyListRepository()
        val list = lists.addRecordingList("Продукты", ListKind.GROCERIES, "r-1")
        val item = lists.addRecordingItem(list.id, "Молоко", "r-1", 0)!!
        val vm = RecordDetailViewModel(lists, InMemoryReminderRepository(), this)
        vm.load("r-1")
        advanceUntilIdle()

        lists.failItemsOf = true
        vm.toggleItem(item.id)
        advanceUntilIdle()

        assertEquals(RecordDetailViewModel.UiError.LOAD_FAILED, vm.state.value.error)
        assertEquals(listOf(list.id), vm.state.value.lists.map { it.id })
        assertEquals(listOf(item.id), vm.state.value.itemsByList[list.id]!!.map { it.id })
        assertTrue(vm.state.value.reminders.isEmpty())
    }

    @Test
    fun `сбой itemsOf при retry сохраняет прежние данные, повторный retry восстанавливает`() = runTest {
        val lists = FlakyListRepository()
        val list = lists.addRecordingList("Продукты", ListKind.GROCERIES, "r-1")
        lists.addRecordingItem(list.id, "Молоко", "r-1", 0)
        val vm = RecordDetailViewModel(lists, InMemoryReminderRepository(), this)
        vm.load("r-1")
        advanceUntilIdle()
        assertEquals(listOf(list.id), vm.state.value.lists.map { it.id })

        lists.failItemsOf = true
        vm.retry()
        advanceUntilIdle()
        assertEquals(RecordDetailViewModel.UiError.LOAD_FAILED, vm.state.value.error)
        assertEquals(listOf(list.id), vm.state.value.lists.map { it.id })
        assertEquals(1, vm.state.value.itemsByList[list.id]!!.size)

        lists.failItemsOf = false
        vm.retry()
        advanceUntilIdle()
        assertNull(vm.state.value.error)
        assertEquals(listOf(list.id), vm.state.value.lists.map { it.id })
        assertEquals(1, vm.state.value.itemsByList[list.id]!!.size)
    }

    @Test
    fun `сбой itemsOf на первичном load даёт пустые коллекции и LOAD_FAILED, retry восстанавливает`() = runTest {
        val lists = FlakyListRepository()
        val list = lists.addRecordingList("Продукты", ListKind.GROCERIES, "r-1")
        lists.addRecordingItem(list.id, "Молоко", "r-1", 0)
        lists.failItemsOf = true
        val vm = RecordDetailViewModel(lists, InMemoryReminderRepository(), this)

        vm.load("r-1")
        advanceUntilIdle()

        assertEquals(RecordDetailViewModel.UiError.LOAD_FAILED, vm.state.value.error)
        assertTrue(vm.state.value.lists.isEmpty())
        assertTrue(vm.state.value.itemsByList.isEmpty())
        assertEquals("r-1", vm.state.value.recordingId)

        lists.failItemsOf = false
        vm.retry()
        advanceUntilIdle()
        assertNull(vm.state.value.error)
        assertEquals(listOf(list.id), vm.state.value.lists.map { it.id })
        assertEquals(1, vm.state.value.itemsByList[list.id]!!.size)
    }

    private fun reminder(id: String, recordingId: String) = Reminder(
        id = id,
        recordingId = recordingId,
        text = "Напоминание",
        dueAtMillisZoned = 1_800_000_000_000L,
        timeZone = "UTC",
        state = ReminderState.SET,
        createdAt = 1_000L,
        updatedAt = 1_000L
    )
}

private class FailingReminderRepository : ReminderRepository {
    override suspend fun add(reminder: Reminder) = Unit
    override suspend fun update(reminder: Reminder) = Unit
    override suspend fun delete(id: String) = Unit
    override suspend fun all(): List<Reminder> = throw IllegalStateException("reminders down")
    override suspend fun getById(id: String): Reminder? = null
}

private class FlakyListRepository : ListRepository {
    private val delegate = InMemoryListRepository()
    var failLists = false
    var failItemsOf = false
    var failToggle = false
    var toggleCalls = 0

    override suspend fun addList(name: String, kind: ListKind): VoicePlanList =
        delegate.addList(name, kind)

    override suspend fun addItem(listId: String, text: String): ListItem? =
        delegate.addItem(listId, text)

    override suspend fun addSubItem(parentItemId: String, text: String): ListItem? =
        delegate.addSubItem(parentItemId, text)

    override suspend fun toggleItem(itemId: String) {
        toggleCalls++
        if (failToggle) {
            failToggle = false
            throw IllegalStateException("toggle failed")
        }
        delegate.toggleItem(itemId)
    }

    override suspend fun lists(): List<VoicePlanList> {
        if (failLists) throw IllegalStateException("lists failed")
        return delegate.lists()
    }

    override suspend fun itemsOf(listId: String): List<ListItem> {
        if (failItemsOf) throw IllegalStateException("itemsOf failed")
        return delegate.itemsOf(listId)
    }

    override suspend fun addRecordingList(
        name: String,
        kind: ListKind,
        recordingId: String
    ): VoicePlanList = delegate.addRecordingList(name, kind, recordingId)

    override suspend fun addRecordingItem(
        listId: String,
        text: String,
        recordingId: String,
        position: Int
    ): ListItem? = delegate.addRecordingItem(listId, text, recordingId, position)
}