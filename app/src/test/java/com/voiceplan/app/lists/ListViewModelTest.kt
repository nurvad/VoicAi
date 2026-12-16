package com.voiceplan.app.lists

import com.voiceplan.app.data.InMemoryListRepository
import com.voiceplan.app.data.ListRepository
import com.voiceplan.app.domain.ListItem
import com.voiceplan.app.domain.ListItemState
import com.voiceplan.app.domain.ListKind
import com.voiceplan.app.domain.ListSource
import com.voiceplan.app.domain.VoicePlanList
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListViewModelTest {

    @Test
    fun `вкладки переключаются`() = runTest {
        val viewModel = ListViewModel(InMemoryListRepository(), this)
        advanceUntilIdle()
        assertEquals(ListViewModel.Tab.GROCERIES, viewModel.state.value.tab)
        viewModel.selectTab(ListViewModel.Tab.TASKS)
        assertEquals(ListViewModel.Tab.TASKS, viewModel.state.value.tab)
        viewModel.selectTab(ListViewModel.Tab.GROCERIES)
        assertEquals(ListViewModel.Tab.GROCERIES, viewModel.state.value.tab)
    }

    @Test
    fun `новый список на вкладке Дела получает kind TASKS`() = runTest {
        val viewModel = ListViewModel(InMemoryListRepository(), this)
        advanceUntilIdle()
        viewModel.selectTab(ListViewModel.Tab.TASKS)
        viewModel.createList("Дела")
        advanceUntilIdle()
        val list = viewModel.state.value.taskLists.single()
        assertEquals("Дела", list.name)
        assertEquals(ListKind.TASKS, list.kind)
        assertEquals(ListSource.MANUAL, list.source)
    }

    @Test
    fun `новый список на вкладке Покупки получает kind GROCERIES`() = runTest {
        val viewModel = ListViewModel(InMemoryListRepository(), this)
        advanceUntilIdle()
        viewModel.createList("Продукты")
        advanceUntilIdle()
        val list = viewModel.state.value.lists.single()
        assertEquals("Продукты", list.name)
        assertEquals(ListKind.GROCERIES, list.kind)
        viewModel.addItem(list.id, "Молоко")
        advanceUntilIdle()
        assertEquals(1, viewModel.state.value.groceryGroups.size)
    }

    @Test
    fun `пустое название списка не создаёт список`() = runTest {
        val viewModel = ListViewModel(InMemoryListRepository(), this)
        advanceUntilIdle()
        viewModel.createList("   ")
        advanceUntilIdle()
        assertTrue(viewModel.state.value.lists.isEmpty())
    }

    @Test
    fun `добавление пункта и подпункта в список дел`() = runTest {
        val viewModel = ListViewModel(InMemoryListRepository(), this)
        advanceUntilIdle()
        viewModel.selectTab(ListViewModel.Tab.TASKS)
        viewModel.createList("Дела")
        advanceUntilIdle()
        val list = viewModel.state.value.taskLists.single()
        viewModel.addItem(list.id, "Собраться")
        advanceUntilIdle()
        val parent = viewModel.state.value.itemsByList[list.id]!!.single()
        assertNull(parent.parentId)

        viewModel.addSubItem(parent.id, "Взять документы")
        advanceUntilIdle()
        val items = viewModel.state.value.itemsByList[list.id]!!
        assertEquals(2, items.size)
        val child = items.first { it.parentId == parent.id }
        assertEquals("Взять документы", child.text)

        viewModel.addSubItem(child.id, "Третий уровень")
        advanceUntilIdle()
        assertEquals(2, viewModel.state.value.itemsByList[list.id]!!.size)
    }

    @Test
    fun `пустой текст пункта не добавляется`() = runTest {
        val viewModel = ListViewModel(InMemoryListRepository(), this)
        advanceUntilIdle()
        viewModel.selectTab(ListViewModel.Tab.TASKS)
        viewModel.createList("Дела")
        advanceUntilIdle()
        val list = viewModel.state.value.taskLists.single()
        viewModel.addItem(list.id, "  ")
        advanceUntilIdle()
        assertTrue(viewModel.state.value.itemsByList[list.id].orEmpty().isEmpty())
    }

    @Test
    fun `переключение пункта меняет его состояние`() = runTest {
        val viewModel = ListViewModel(InMemoryListRepository(), this)
        advanceUntilIdle()
        viewModel.selectTab(ListViewModel.Tab.TASKS)
        viewModel.createList("Дела")
        advanceUntilIdle()
        val list = viewModel.state.value.taskLists.single()
        viewModel.addItem(list.id, "Пункт")
        advanceUntilIdle()
        val item = viewModel.state.value.itemsByList[list.id]!!.single()
        assertEquals(ListItemState.OPEN, item.state)

        viewModel.toggleItem(item.id)
        advanceUntilIdle()
        assertEquals(ListItemState.DONE, viewModel.state.value.itemsByList[list.id]!!.single().state)
    }

    @Test
    fun `покупки агрегируются по источникам с прогрессом`() = runTest {
        val manualList = VoicePlanList(
            id = "l1",
            name = "Продукты",
            kind = ListKind.GROCERIES,
            source = ListSource.MANUAL
        )
        val recordedList = VoicePlanList(
            id = "l2",
            name = "К ужину",
            kind = ListKind.GROCERIES,
            source = ListSource.RECORDING,
            recordingId = "r-1"
        )
        val items = listOf(
            ListItem("i1", "l1", null, "Молоко", ListItemState.OPEN, ListSource.MANUAL, 0),
            ListItem("i2", "l1", null, "Хлеб", ListItemState.DONE, ListSource.MANUAL, 1),
            ListItem("i3", "l2", null, "Сыр", ListItemState.OPEN, ListSource.RECORDING, 0, "r-1"),
            ListItem("i4", "l2", null, "Масло", ListItemState.DONE, ListSource.RECORDING, 1, "r-1")
        )
        val repository = SeededListRepository(listOf(manualList, recordedList), items)
        val viewModel = ListViewModel(repository, this)
        advanceUntilIdle()

        val groups = viewModel.state.value.groceryGroups
        assertEquals(2, groups.size)
        val manual = groups.first { it.key == ListViewModel.MANUAL_GROUP_KEY }
        assertEquals(ListSource.MANUAL, manual.source)
        assertNull(manual.title)
        assertEquals(2, manual.totalCount)
        assertEquals(1, manual.openCount)
        assertEquals(1, manual.doneCount)

        val recorded = groups.first { it.listId == "l2" }
        assertEquals(ListSource.RECORDING, recorded.source)
        assertEquals("К ужину", recorded.title)
        assertEquals(2, recorded.totalCount)
        assertEquals(1, recorded.openCount)
        assertEquals(1, recorded.doneCount)
    }

    @Test
    fun `списки TASKS не попадают в покупки`() = runTest {
        val grocery = VoicePlanList("l1", "Продукты", ListKind.GROCERIES, ListSource.MANUAL)
        val tasks = VoicePlanList("l2", "Дела", ListKind.TASKS, ListSource.MANUAL)
        val items = listOf(
            ListItem("i1", "l1", null, "Молоко", ListItemState.OPEN, ListSource.MANUAL, 0),
            ListItem("i2", "l2", null, "Позвонить", ListItemState.OPEN, ListSource.MANUAL, 0)
        )
        val repository = SeededListRepository(listOf(grocery, tasks), items)
        val viewModel = ListViewModel(repository, this)
        advanceUntilIdle()

        val groups = viewModel.state.value.groceryGroups
        assertEquals(1, groups.size)
        assertEquals(listOf("Молоко"), groups.single().items.map { it.text })
        assertEquals(listOf("Дела"), viewModel.state.value.taskLists.map { it.name })
    }

    @Test
    fun `прогресс покупок обновляется после переключения пункта`() = runTest {
        val viewModel = ListViewModel(InMemoryListRepository(), this)
        advanceUntilIdle()
        viewModel.createList("Продукты")
        advanceUntilIdle()
        val list = viewModel.state.value.lists.single()
        viewModel.addItem(list.id, "Молоко")
        viewModel.addItem(list.id, "Хлеб")
        advanceUntilIdle()
        val group = viewModel.state.value.groceryGroups.single()
        assertEquals(2, group.openCount)
        assertEquals(0, group.doneCount)

        val first = viewModel.state.value.itemsByList[list.id]!!.first()
        viewModel.toggleItem(first.id)
        advanceUntilIdle()
        val updated = viewModel.state.value.groceryGroups.single()
        assertEquals(1, updated.openCount)
        assertEquals(1, updated.doneCount)
        assertEquals(2, updated.totalCount)
    }

    @Test
    fun `сворачивание подпунктов переключается`() = runTest {
        val viewModel = ListViewModel(InMemoryListRepository(), this)
        advanceUntilIdle()
        viewModel.toggleCollapse("i1")
        assertTrue("i1" in viewModel.state.value.collapsedItemIds)
        viewModel.toggleCollapse("i1")
        assertTrue(viewModel.state.value.collapsedItemIds.isEmpty())
    }

    @Test
    fun `ошибка загрузки не роняет ViewModel и позволяет повторить`() = runTest {
        val repository = FailingListRepository()
        val viewModel = ListViewModel(repository, this)
        advanceUntilIdle()
        assertEquals(ListViewModel.UiError.LOAD_FAILED, viewModel.state.value.error)

        repository.fail = false
        viewModel.retry()
        advanceUntilIdle()
        assertNull(viewModel.state.value.error)
    }
}

private class SeededListRepository(
    private val seedLists: List<VoicePlanList>,
    seedItems: List<ListItem>
) : ListRepository {
    private val items = seedItems.toMutableList()

    override suspend fun addList(name: String, kind: ListKind): VoicePlanList =
        throw UnsupportedOperationException()

    override suspend fun addItem(listId: String, text: String): ListItem? = null

    override suspend fun addSubItem(parentItemId: String, text: String): ListItem? = null

    override suspend fun toggleItem(itemId: String) {
        val index = items.indexOfFirst { it.id == itemId }
        if (index != -1) {
            val item = items[index]
            items[index] = item.copy(
                state = if (item.state == ListItemState.OPEN) ListItemState.DONE else ListItemState.OPEN
            )
        }
    }

    override suspend fun lists(): List<VoicePlanList> = seedLists

    override suspend fun itemsOf(listId: String): List<ListItem> =
        items.filter { it.listId == listId }.sortedWith(compareBy({ it.position }, { it.id }))
}

private class FailingListRepository : ListRepository {
    var fail = true

    override suspend fun addList(name: String, kind: ListKind): VoicePlanList =
        throw UnsupportedOperationException()

    override suspend fun addItem(listId: String, text: String): ListItem? = null

    override suspend fun addSubItem(parentItemId: String, text: String): ListItem? = null

    override suspend fun toggleItem(itemId: String) {
    }

    override suspend fun lists(): List<VoicePlanList> {
        if (fail) throw IllegalStateException("db down")
        return emptyList()
    }

    override suspend fun itemsOf(listId: String): List<ListItem> = emptyList()
}