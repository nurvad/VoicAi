package com.voiceplan.app.lists

import com.voiceplan.app.data.InMemoryInboxRepository
import com.voiceplan.app.data.InMemoryListRepository
import com.voiceplan.app.data.InboxRepository
import com.voiceplan.app.data.ListRepository
import com.voiceplan.app.domain.LabelProposal
import com.voiceplan.app.domain.LabelSource
import com.voiceplan.app.domain.ListItem
import com.voiceplan.app.domain.ListItemState
import com.voiceplan.app.domain.ListKind
import com.voiceplan.app.domain.ListSource
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.ThoughtType
import com.voiceplan.app.domain.VoicePlanList
import kotlinx.coroutines.delay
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
    fun `покупки группируются по спискам с именем и прогрессом`() = runTest {
        val products = VoicePlanList(
            id = "l1",
            name = "Продукты",
            kind = ListKind.GROCERIES,
            source = ListSource.MANUAL
        )
        val dinner = VoicePlanList(
            id = "l2",
            name = "К ужину",
            kind = ListKind.GROCERIES,
            source = ListSource.MANUAL
        )
        val recorded = VoicePlanList(
            id = "l3",
            name = "Из записи",
            kind = ListKind.GROCERIES,
            source = ListSource.RECORDING
        )
        val items = listOf(
            ListItem("i2", "l1", null, "Хлеб", ListItemState.DONE, ListSource.MANUAL, 1),
            ListItem("i1", "l1", null, "Молоко", ListItemState.OPEN, ListSource.MANUAL, 0),
            ListItem("i3", "l2", null, "Сыр", ListItemState.OPEN, ListSource.MANUAL, 0),
            ListItem("i4", "l3", null, "Йогурт", ListItemState.OPEN, ListSource.RECORDING, 0)
        )
        val repository = SeededListRepository(listOf(products, dinner, recorded), items)
        val viewModel = ListViewModel(repository, this)
        advanceUntilIdle()

        val groups = viewModel.state.value.groceryGroups
        assertEquals(3, groups.size)
        assertTrue(groups.none { it.key == "manual" })

        val first = groups.first { it.listId == "l1" }
        assertEquals("list:l1", first.key)
        assertEquals("Продукты", first.title)
        assertEquals(ListSource.MANUAL, first.source)
        assertEquals(listOf("i1", "i2"), first.items.map { it.id })
        assertEquals(2, first.totalCount)
        assertEquals(1, first.openCount)
        assertEquals(1, first.doneCount)

        val second = groups.first { it.listId == "l2" }
        assertEquals("list:l2", second.key)
        assertEquals("К ужину", second.title)
        assertEquals(ListSource.MANUAL, second.source)
        assertEquals(1, second.totalCount)
        assertEquals(1, second.openCount)
        assertEquals(0, second.doneCount)

        val recordedGroup = groups.first { it.listId == "l3" }
        assertEquals("list:l3", recordedGroup.key)
        assertEquals("Из записи", recordedGroup.title)
        assertEquals(ListSource.RECORDING, recordedGroup.source)
        assertEquals(1, recordedGroup.totalCount)
        assertEquals(1, recordedGroup.openCount)
        assertEquals(0, recordedGroup.doneCount)
    }

    @Test
    fun `список покупок без пунктов даёт группу 0 из 0 и не является пустым состоянием`() = runTest {
        val emptyGrocery = VoicePlanList(
            id = "l1",
            name = "Пустой",
            kind = ListKind.GROCERIES,
            source = ListSource.MANUAL
        )
        val viewModel = ListViewModel(SeededListRepository(listOf(emptyGrocery), emptyList()), this)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(1, state.groceryLists.size)
        val group = state.groceryGroups.single()
        assertEquals("list:l1", group.key)
        assertEquals("Пустой", group.title)
        assertEquals(ListSource.MANUAL, group.source)
        assertEquals(0, group.totalCount)
        assertEquals(0, group.openCount)
        assertEquals(0, group.doneCount)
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

    @Test
    fun `ACTION_FAILED сбрасывается при начале нового действия`() = runTest {
        val repository = FlakyListRepository()
        val viewModel = ListViewModel(repository, this)
        advanceUntilIdle()
        viewModel.createList("Продукты")
        advanceUntilIdle()
        val listId = viewModel.state.value.lists.single().id

        repository.failActions = true
        viewModel.addItem(listId, "Молоко")
        advanceUntilIdle()
        assertEquals(ListViewModel.UiError.ACTION_FAILED, viewModel.state.value.error)

        repository.failActions = false
        viewModel.addItem(listId, "Хлеб")
        assertNull(viewModel.state.value.error)
        advanceUntilIdle()
        assertNull(viewModel.state.value.error)
        assertEquals(1, viewModel.state.value.groceryGroups.single().totalCount)
    }

    @Test
    fun `ACTION_FAILED сбрасывается при успешной перезагрузке`() = runTest {
        val repository = FlakyListRepository()
        val viewModel = ListViewModel(repository, this)
        advanceUntilIdle()
        repository.failActions = true
        viewModel.createList("Продукты")
        advanceUntilIdle()
        assertEquals(ListViewModel.UiError.ACTION_FAILED, viewModel.state.value.error)

        repository.failActions = false
        viewModel.retry()
        advanceUntilIdle()
        assertNull(viewModel.state.value.error)
        assertTrue(viewModel.state.value.lists.isEmpty())
    }

    @Test
    fun `при сбое reload после успешного действия приоритет у LOAD_FAILED`() = runTest {
        val repository = FlakyListRepository()
        val viewModel = ListViewModel(repository, this)
        advanceUntilIdle()
        viewModel.createList("Продукты")
        advanceUntilIdle()
        val listId = viewModel.state.value.lists.single().id

        repository.failLists = true
        viewModel.addItem(listId, "Молоко")
        advanceUntilIdle()
        assertEquals(ListViewModel.UiError.LOAD_FAILED, viewModel.state.value.error)
    }

    @Test
    fun `при LOAD_FAILED неудачное действие не затирает ошибку`() = runTest {
        val repository = FlakyListRepository()
        val viewModel = ListViewModel(repository, this)
        advanceUntilIdle()

        repository.failLists = true
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(ListViewModel.UiError.LOAD_FAILED, viewModel.state.value.error)

        repository.failActions = true
        viewModel.createList("Продукты")
        advanceUntilIdle()
        assertEquals(ListViewModel.UiError.LOAD_FAILED, viewModel.state.value.error)

        repository.failLists = false
        repository.failActions = false
        viewModel.retry()
        advanceUntilIdle()
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `recordingsById заполняется из InboxRepository`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r1", confirmed = false))
        val repo = InMemoryListRepository()
        val list = repo.addRecordingList("Из записи", ListKind.GROCERIES, "r1")
        repo.addRecordingItem(list.id, "Молоко", "r1", 0)
        val viewModel = ListViewModel(repo, this, inbox)
        advanceUntilIdle()

        assertEquals("r1", viewModel.state.value.recordingsById["r1"]?.id)
        assertEquals(1, viewModel.state.value.recordingsById.size)
    }

    @Test
    fun `без inboxRepository карта записей пуста и списки грузятся`() = runTest {
        val viewModel = ListViewModel(InMemoryListRepository(), this)
        advanceUntilIdle()
        assertTrue(viewModel.state.value.recordingsById.isEmpty())
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `сбой inboxRepository не валит списки и не ставит ошибку`() = runTest {
        val repo = InMemoryListRepository()
        repo.addList("Продукты", ListKind.GROCERIES)
        val viewModel = ListViewModel(repo, this, FailingInboxListRepository())
        advanceUntilIdle()

        assertTrue(viewModel.state.value.recordingsById.isEmpty())
        assertNull(viewModel.state.value.error)
        assertEquals(1, viewModel.state.value.lists.size)
        assertEquals(1, viewModel.state.value.groceryLists.size)
    }

    @Test
    fun `добавление пункта в покупки создаёт пункт и обновляет группу`() = runTest {
        val viewModel = ListViewModel(InMemoryListRepository(), this)
        advanceUntilIdle()
        viewModel.createList("Продукты")
        advanceUntilIdle()
        val listId = viewModel.state.value.lists.single().id

        viewModel.addItem(listId, "Молоко")
        viewModel.addItem(listId, "Хлеб")
        advanceUntilIdle()

        val group = viewModel.state.value.groceryGroups.single()
        assertEquals(2, group.totalCount)
        assertEquals(2, group.openCount)
        assertEquals(0, group.doneCount)
        assertEquals(
            listOf("Молоко", "Хлеб"),
            viewModel.state.value.itemsByList[listId]!!.map { it.text }
        )
    }

    @Test
    fun `DONE пункт учитывается в doneCount после переключения`() = runTest {
        val viewModel = ListViewModel(InMemoryListRepository(), this)
        advanceUntilIdle()
        viewModel.createList("Продукты")
        advanceUntilIdle()
        val listId = viewModel.state.value.lists.single().id
        viewModel.addItem(listId, "Молоко")
        advanceUntilIdle()

        val item = viewModel.state.value.itemsByList[listId]!!.single()
        viewModel.toggleItem(item.id)
        advanceUntilIdle()

        val group = viewModel.state.value.groceryGroups.single()
        assertEquals(1, group.doneCount)
        assertEquals(1, group.totalCount)
        assertEquals(0, group.openCount)
    }

    @Test
    fun `успешные addItem и addSubItem инкрементят счётчики успеха`() = runTest {
        val viewModel = ListViewModel(InMemoryListRepository(), this)
        advanceUntilIdle()
        viewModel.selectTab(ListViewModel.Tab.TASKS)
        viewModel.createList("Дела")
        advanceUntilIdle()
        val listId = viewModel.state.value.lists.single().id

        viewModel.addItem(listId, "Пункт")
        advanceUntilIdle()
        val item = viewModel.state.value.itemsByList[listId]!!.single()
        assertEquals(1, viewModel.state.value.addItemSuccessCounts[listId])
        assertTrue(viewModel.state.value.addItemSuccessCounts.keys == setOf(listId))
        assertTrue(viewModel.state.value.addSubItemSuccessCounts.isEmpty())

        viewModel.addSubItem(item.id, "Подпункт")
        advanceUntilIdle()
        assertEquals(1, viewModel.state.value.addSubItemSuccessCounts[item.id])
        assertTrue(viewModel.state.value.addSubItemSuccessCounts.keys == setOf(item.id))
        assertEquals(2, viewModel.state.value.itemsByList[listId]!!.size)
    }

    @Test
    fun `сбой addItem и addSubItem не инкрементит счётчики и даёт ACTION_FAILED`() = runTest {
        val repository = FlakyListRepository()
        val viewModel = ListViewModel(repository, this)
        advanceUntilIdle()
        viewModel.createList("Продукты")
        advanceUntilIdle()
        val listId = viewModel.state.value.lists.single().id
        viewModel.addItem(listId, "Молоко")
        advanceUntilIdle()
        val itemId = viewModel.state.value.itemsByList[listId]!!.single().id
        val listsBefore = viewModel.state.value.lists
        val itemsBefore = viewModel.state.value.itemsByList

        repository.failActions = true
        viewModel.addItem(listId, "Хлеб")
        advanceUntilIdle()
        assertEquals(1, viewModel.state.value.addItemSuccessCounts[listId])
        assertEquals(ListViewModel.UiError.ACTION_FAILED, viewModel.state.value.error)
        assertEquals(listsBefore, viewModel.state.value.lists)
        assertEquals(itemsBefore, viewModel.state.value.itemsByList)
        assertTrue(viewModel.state.value.pendingAddItemTexts.isEmpty())

        viewModel.addSubItem(itemId, "Подпункт")
        advanceUntilIdle()
        assertTrue(viewModel.state.value.addSubItemSuccessCounts.isEmpty())
        assertEquals(ListViewModel.UiError.ACTION_FAILED, viewModel.state.value.error)
        assertEquals(itemsBefore, viewModel.state.value.itemsByList)
        assertTrue(viewModel.state.value.pendingAddSubItemTexts.isEmpty())
    }

    @Test
    fun `refresh подхватывает внешнее изменение репозитория`() = runTest {
        val repo = InMemoryListRepository()
        val viewModel = ListViewModel(repo, this)
        advanceUntilIdle()
        val external = repo.addList("Внешний", ListKind.GROCERIES)

        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(listOf(external.id), viewModel.state.value.lists.map { it.id })
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `refresh не сбрасывает tab collapsedItemIds и счётчики успеха`() = runTest {
        val repo = InMemoryListRepository()
        val viewModel = ListViewModel(repo, this)
        advanceUntilIdle()
        viewModel.createList("Дела")
        advanceUntilIdle()
        val listId = viewModel.state.value.lists.single().id
        viewModel.addItem(listId, "Пункт")
        advanceUntilIdle()
        val itemId = viewModel.state.value.itemsByList[listId]!!.single().id
        viewModel.toggleCollapse(itemId)
        viewModel.selectTab(ListViewModel.Tab.TASKS)

        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(ListViewModel.Tab.TASKS, viewModel.state.value.tab)
        assertEquals(setOf(itemId), viewModel.state.value.collapsedItemIds)
        assertEquals(1, viewModel.state.value.addItemSuccessCounts[listId])
    }

    @Test
    fun `после LOAD_FAILED успешный refresh снимает ошибку`() = runTest {
        val repo = FlakyListRepository()
        val viewModel = ListViewModel(repo, this)
        advanceUntilIdle()
        repo.failLists = true
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(ListViewModel.UiError.LOAD_FAILED, viewModel.state.value.error)

        repo.failLists = false
        viewModel.refresh()
        advanceUntilIdle()

        assertNull(viewModel.state.value.error)
        assertTrue(viewModel.state.value.lists.isEmpty())
    }

    @Test
    fun `сбой репозитория при refresh даёт LOAD_FAILED`() = runTest {
        val repo = FlakyListRepository()
        val viewModel = ListViewModel(repo, this)
        advanceUntilIdle()
        repo.failLists = true

        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(ListViewModel.UiError.LOAD_FAILED, viewModel.state.value.error)
    }

    @Test
    fun `счётчики успеха изолированы по карточкам`() = runTest {
        val repo = InMemoryListRepository()
        val viewModel = ListViewModel(repo, this)
        advanceUntilIdle()
        viewModel.selectTab(ListViewModel.Tab.TASKS)
        viewModel.createList("Дела A")
        advanceUntilIdle()
        viewModel.createList("Дела B")
        advanceUntilIdle()
        val listA = viewModel.state.value.taskLists.first { it.name == "Дела A" }
        val listB = viewModel.state.value.taskLists.first { it.name == "Дела B" }

        viewModel.addItem(listA.id, "Пункт A")
        advanceUntilIdle()
        assertEquals(1, viewModel.state.value.addItemSuccessCounts[listA.id])
        assertNull(viewModel.state.value.addItemSuccessCounts[listB.id])

        viewModel.addItem(listB.id, "Пункт B")
        advanceUntilIdle()
        assertEquals(1, viewModel.state.value.addItemSuccessCounts[listA.id])
        assertEquals(1, viewModel.state.value.addItemSuccessCounts[listB.id])

        val itemA = viewModel.state.value.itemsByList[listA.id]!!.single()
        viewModel.addSubItem(itemA.id, "Подпункт A")
        advanceUntilIdle()
        assertEquals(1, viewModel.state.value.addSubItemSuccessCounts[itemA.id])
        assertEquals(1, viewModel.state.value.addItemSuccessCounts[listA.id])
        assertEquals(1, viewModel.state.value.addItemSuccessCounts[listB.id])
        assertTrue(viewModel.state.value.addSubItemSuccessCounts.keys == setOf(itemA.id))
    }

    @Test
    fun `двойной тап addItem игнорируется пока запрос в полёте`() = runTest {
        val repository = DelayedListRepository()
        val viewModel = ListViewModel(repository, this)
        advanceUntilIdle()
        viewModel.createList("Продукты")
        advanceUntilIdle()
        val listId = viewModel.state.value.lists.single().id

        viewModel.addItem(listId, "Молоко")
        viewModel.addItem(listId, "Молоко")
        assertEquals("Молоко", viewModel.state.value.pendingAddItemTexts[listId])
        advanceUntilIdle()

        assertEquals(1, repository.addItemCalls)
        assertEquals(
            listOf("Молоко"),
            viewModel.state.value.itemsByList[listId]!!.map { it.text }
        )
        assertEquals(1, viewModel.state.value.addItemSuccessCounts[listId])
        assertTrue(viewModel.state.value.pendingAddItemTexts.isEmpty())

        viewModel.addItem(listId, "Хлеб")
        advanceUntilIdle()
        assertEquals(2, repository.addItemCalls)
        assertEquals(2, viewModel.state.value.itemsByList[listId]!!.size)
        assertEquals(2, viewModel.state.value.addItemSuccessCounts[listId])
    }

    @Test
    fun `сбой addItem снимает pending и не инкрементит счётчик по listId`() = runTest {
        val repository = FlakyListRepository()
        val viewModel = ListViewModel(repository, this)
        advanceUntilIdle()
        viewModel.createList("Продукты")
        advanceUntilIdle()
        val listId = viewModel.state.value.lists.single().id
        repository.failActions = true

        viewModel.addItem(listId, "Молоко")
        advanceUntilIdle()

        assertEquals(ListViewModel.UiError.ACTION_FAILED, viewModel.state.value.error)
        assertTrue(viewModel.state.value.pendingAddItemTexts.isEmpty())
        assertNull(viewModel.state.value.addItemSuccessCounts[listId])
        assertTrue(viewModel.state.value.itemsByList[listId].orEmpty().isEmpty())
    }

    @Test
    fun `двойной тап addSubItem игнорируется пока запрос в полёте`() = runTest {
        val repository = DelayedListRepository()
        val viewModel = ListViewModel(repository, this)
        advanceUntilIdle()
        viewModel.selectTab(ListViewModel.Tab.TASKS)
        viewModel.createList("Дела")
        advanceUntilIdle()
        val listId = viewModel.state.value.lists.single().id
        viewModel.addItem(listId, "Пункт")
        advanceUntilIdle()
        val itemId = viewModel.state.value.itemsByList[listId]!!.single().id

        viewModel.addSubItem(itemId, "Подпункт")
        viewModel.addSubItem(itemId, "Подпункт")
        assertEquals("Подпункт", viewModel.state.value.pendingAddSubItemTexts[itemId])
        advanceUntilIdle()

        assertEquals(1, repository.addSubItemCalls)
        val items = viewModel.state.value.itemsByList[listId]!!
        assertEquals(1, items.count { it.parentId == itemId })
        assertEquals(1, viewModel.state.value.addSubItemSuccessCounts[itemId])
        assertTrue(viewModel.state.value.pendingAddSubItemTexts.isEmpty())
    }

    @Test
    fun `сбой addSubItem снимает pending и не инкрементит счётчик по parentItemId`() = runTest {
        val repository = FlakyListRepository()
        val viewModel = ListViewModel(repository, this)
        advanceUntilIdle()
        viewModel.selectTab(ListViewModel.Tab.TASKS)
        viewModel.createList("Дела")
        advanceUntilIdle()
        val listId = viewModel.state.value.lists.single().id
        viewModel.addItem(listId, "Пункт")
        advanceUntilIdle()
        val itemId = viewModel.state.value.itemsByList[listId]!!.single().id

        repository.failActions = true
        viewModel.addSubItem(itemId, "Подпункт")
        advanceUntilIdle()

        assertEquals(ListViewModel.UiError.ACTION_FAILED, viewModel.state.value.error)
        assertTrue(viewModel.state.value.pendingAddSubItemTexts.isEmpty())
        assertNull(viewModel.state.value.addSubItemSuccessCounts[itemId])
        assertEquals(1, viewModel.state.value.itemsByList[listId]!!.size)
    }

    private fun recording(id: String, confirmed: Boolean = false) = Recording(
        id = id,
        text = "Текст записи",
        label = LabelProposal(ThoughtType.LIST, 80, LabelSource.RULES),
        createdAt = 1_000L,
        confirmed = confirmed
    )
}

private class FailingInboxListRepository : InboxRepository {
    override suspend fun add(recording: Recording) = Unit
    override suspend fun all(): List<Recording> = throw IllegalStateException("inbox down")
    override suspend fun getById(id: String): Recording? = null
    override suspend fun confirm(id: String) = Unit
    override suspend fun delete(id: String) = Unit
    override suspend fun updateLabel(id: String, label: LabelProposal) = Unit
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

    override suspend fun getList(id: String): VoicePlanList? =
        seedLists.firstOrNull { it.id == id }

    override suspend fun deleteList(id: String) = throw UnsupportedOperationException()

    override suspend fun deleteItem(id: String) = throw UnsupportedOperationException()

    override suspend fun updateItemPosition(itemId: String, position: Int) {
        val index = items.indexOfFirst { it.id == itemId }
        if (index != -1) {
            items[index] = items[index].copy(position = position)
        }
    }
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

    override suspend fun getList(id: String): VoicePlanList? {
        if (fail) throw IllegalStateException("db down")
        return null
    }

    override suspend fun deleteList(id: String) = throw UnsupportedOperationException()

    override suspend fun deleteItem(id: String) = throw UnsupportedOperationException()

    override suspend fun updateItemPosition(itemId: String, position: Int) {
        throw UnsupportedOperationException()
    }
}

private class FlakyListRepository(
    private val delegate: InMemoryListRepository = InMemoryListRepository()
) : ListRepository {
    var failLists = false
    var failActions = false

    override suspend fun addList(name: String, kind: ListKind): VoicePlanList {
        if (failActions) throw IllegalStateException("action down")
        return delegate.addList(name, kind)
    }

    override suspend fun addItem(listId: String, text: String): ListItem? {
        if (failActions) throw IllegalStateException("action down")
        return delegate.addItem(listId, text)
    }

    override suspend fun addSubItem(parentItemId: String, text: String): ListItem? {
        if (failActions) throw IllegalStateException("action down")
        return delegate.addSubItem(parentItemId, text)
    }

    override suspend fun toggleItem(itemId: String) {
        if (failActions) throw IllegalStateException("action down")
        delegate.toggleItem(itemId)
    }

    override suspend fun lists(): List<VoicePlanList> {
        if (failLists) throw IllegalStateException("load down")
        return delegate.lists()
    }

    override suspend fun itemsOf(listId: String): List<ListItem> {
        if (failLists) throw IllegalStateException("load down")
        return delegate.itemsOf(listId)
    }

    override suspend fun getList(id: String): VoicePlanList? {
        if (failLists) throw IllegalStateException("load down")
        return delegate.getList(id)
    }

    override suspend fun deleteList(id: String) {
        if (failActions) throw IllegalStateException("action down")
        delegate.deleteList(id)
    }

    override suspend fun deleteItem(id: String) {
        if (failActions) throw IllegalStateException("action down")
        delegate.deleteItem(id)
    }

    override suspend fun updateItemPosition(itemId: String, position: Int) {
        if (failActions) throw IllegalStateException("action down")
        delegate.updateItemPosition(itemId, position)
    }
}

private class DelayedListRepository(
    private val delegate: InMemoryListRepository = InMemoryListRepository()
) : ListRepository {
    var addItemCalls = 0
    var addSubItemCalls = 0

    override suspend fun addList(name: String, kind: ListKind): VoicePlanList =
        delegate.addList(name, kind)

    override suspend fun addItem(listId: String, text: String): ListItem? {
        addItemCalls++
        delay(50)
        return delegate.addItem(listId, text)
    }

    override suspend fun addSubItem(parentItemId: String, text: String): ListItem? {
        addSubItemCalls++
        delay(50)
        return delegate.addSubItem(parentItemId, text)
    }

    override suspend fun toggleItem(itemId: String) {
        delegate.toggleItem(itemId)
    }

    override suspend fun lists(): List<VoicePlanList> = delegate.lists()

    override suspend fun itemsOf(listId: String): List<ListItem> = delegate.itemsOf(listId)
}