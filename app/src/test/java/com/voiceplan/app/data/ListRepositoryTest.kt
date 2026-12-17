package com.voiceplan.app.data

import com.voiceplan.app.domain.ListItem
import com.voiceplan.app.domain.ListItemState
import com.voiceplan.app.domain.ListKind
import com.voiceplan.app.domain.ListSource
import com.voiceplan.app.domain.VoicePlanList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

class ListRepositoryTest {

    @Test
    fun `addList создаёт ручной список`() = runTest {
        val repository = InMemoryListRepository()
        val list = repository.addList("Продукты", ListKind.GROCERIES)
        assertEquals("Продукты", list.name)
        assertEquals(ListKind.GROCERIES, list.kind)
        assertEquals(ListSource.MANUAL, list.source)
        assertNull(list.recordingId)
        assertEquals(listOf(list), repository.lists())
    }

    @Test
    fun `addItem создаёт пункт первого уровня`() = runTest {
        val repository = InMemoryListRepository()
        val list = repository.addList("Дела", ListKind.TASKS)
        val item = repository.addItem(list.id, "Позвонить маме")!!
        assertEquals(list.id, item.listId)
        assertNull(item.parentId)
        assertEquals("Позвонить маме", item.text)
        assertEquals(ListItemState.OPEN, item.state)
        assertEquals(ListSource.MANUAL, item.source)
        assertNull(item.recordingId)
        assertEquals(listOf(item), repository.itemsOf(list.id))
    }

    @Test
    fun `itemsOf возвращает только пункты своего списка`() = runTest {
        val repository = InMemoryListRepository()
        val first = repository.addList("Продукты", ListKind.GROCERIES)
        val second = repository.addList("Дела", ListKind.TASKS)
        repository.addItem(first.id, "Хлеб")
        repository.addItem(second.id, "Позвонить")
        assertEquals(listOf("Хлеб"), repository.itemsOf(first.id).map { it.text })
        assertEquals(listOf("Позвонить"), repository.itemsOf(second.id).map { it.text })
    }

    @Test
    fun `addSubItem создаёт подпункт под пунктом первого уровня`() = runTest {
        val repository = InMemoryListRepository()
        val list = repository.addList("Дела", ListKind.TASKS)
        val parent = repository.addItem(list.id, "Собраться")!!
        val child = repository.addSubItem(parent.id, "Взять документы")!!
        assertEquals(parent.id, child.parentId)
        assertEquals(list.id, child.listId)
        assertEquals("Взять документы", child.text)
        assertEquals(ListItemState.OPEN, child.state)
        assertEquals(2, repository.itemsOf(list.id).size)
    }

    @Test
    fun `addSubItem под пунктом второго уровня не создаёт третий уровень`() = runTest {
        val repository = InMemoryListRepository()
        val list = repository.addList("Дела", ListKind.TASKS)
        val parent = repository.addItem(list.id, "Собраться")!!
        val child = repository.addSubItem(parent.id, "Взять документы")!!
        val nested = repository.addSubItem(child.id, "Третий уровень")
        assertNull(nested)
        assertEquals(2, repository.itemsOf(list.id).size)
    }

    @Test
    fun `addSubItem с несуществующим родителем возвращает null`() = runTest {
        val repository = InMemoryListRepository()
        val list = repository.addList("Дела", ListKind.TASKS)
        repository.addItem(list.id, "Пункт")
        assertNull(repository.addSubItem("нет-такого", "Подпункт"))
        assertEquals(1, repository.itemsOf(list.id).size)
    }

    @Test
    fun `addItem в несуществующий список возвращает null`() = runTest {
        val repository = InMemoryListRepository()
        assertNull(repository.addItem("нет-списка", "Пункт"))
    }

    @Test
    fun `toggleItem переключает OPEN и DONE`() = runTest {
        val repository = InMemoryListRepository()
        val list = repository.addList("Дела", ListKind.TASKS)
        val item = repository.addItem(list.id, "Пункт")!!
        repository.toggleItem(item.id)
        assertEquals(ListItemState.DONE, repository.itemsOf(list.id).single().state)
        repository.toggleItem(item.id)
        assertEquals(ListItemState.OPEN, repository.itemsOf(list.id).single().state)
    }

    @Test
    fun `toggleItem переключает подпункт`() = runTest {
        val repository = InMemoryListRepository()
        val list = repository.addList("Дела", ListKind.TASKS)
        val parent = repository.addItem(list.id, "Пункт")!!
        val child = repository.addSubItem(parent.id, "Подпункт")!!
        repository.toggleItem(child.id)
        assertEquals(ListItemState.DONE, repository.itemsOf(list.id).first { it.id == child.id }.state)
        assertEquals(ListItemState.OPEN, repository.itemsOf(list.id).first { it.id == parent.id }.state)
    }

    @Test
    fun `itemsOf возвращает пункты в порядке position и id`() = runTest {
        val repository = InMemoryListRepository()
        val list = repository.addList("Продукты", ListKind.GROCERIES)
        val first = repository.addItem(list.id, "Молоко")!!
        val second = repository.addItem(list.id, "Хлеб")!!
        val third = repository.addItem(list.id, "Сыр")!!
        val items = repository.itemsOf(list.id)
        assertEquals(listOf(first.id, second.id, third.id), items.map { it.id })
        assertEquals(listOf(0, 1, 2), items.map { it.position })
    }

    @Test
    fun `position продолжает расти после подпункта`() = runTest {
        val repository = InMemoryListRepository()
        val list = repository.addList("Дела", ListKind.TASKS)
        val parent = repository.addItem(list.id, "Пункт")!!
        val child = repository.addSubItem(parent.id, "Подпункт")!!
        val next = repository.addItem(list.id, "Следующий")!!
        assertEquals(0, parent.position)
        assertEquals(1, child.position)
        assertEquals(2, next.position)
    }

    @Test
    fun `updateItemPosition меняет позицию пункта`() = runTest {
        val repository = InMemoryListRepository()
        val list = repository.addList("Продукты", ListKind.GROCERIES)
        val first = repository.addItem(list.id, "Молоко")!!
        val second = repository.addItem(list.id, "Хлеб")!!
        repository.updateItemPosition(second.id, 0)
        repository.updateItemPosition(first.id, 1)
        val items = repository.itemsOf(list.id)
        assertEquals(listOf(second.id, first.id), items.map { it.id })
        assertEquals(listOf(0, 1), items.map { it.position })
    }

    @Test
    fun `updateItemPosition по умолчанию бросает UnsupportedOperationException`() = runTest {
        val repository = object : ListRepository {
            override suspend fun addList(name: String, kind: ListKind): VoicePlanList =
                throw UnsupportedOperationException()

            override suspend fun addItem(listId: String, text: String): ListItem? = null

            override suspend fun addSubItem(parentItemId: String, text: String): ListItem? = null

            override suspend fun toggleItem(itemId: String) = Unit

            override suspend fun lists(): List<VoicePlanList> = emptyList()

            override suspend fun itemsOf(listId: String): List<ListItem> = emptyList()
        }
        try {
            repository.updateItemPosition("i-1", 1)
            fail("ожидалось UnsupportedOperationException")
        } catch (_: UnsupportedOperationException) {
        }
    }
}