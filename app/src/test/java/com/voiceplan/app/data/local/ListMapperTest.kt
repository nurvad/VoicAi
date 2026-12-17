package com.voiceplan.app.data.local

import com.voiceplan.app.domain.ListItem
import com.voiceplan.app.domain.ListItemState
import com.voiceplan.app.domain.ListKind
import com.voiceplan.app.domain.ListSource
import com.voiceplan.app.domain.VoicePlanList
import org.junit.Assert.assertEquals
import org.junit.Test

class ListMapperTest {

    @Test
    fun `известные значения enum списка разбираются в домен`() {
        val groceries = ListEntity("l1", "Продукты", "GROCERIES", "RECORDING", "r-1").toDomain()
        assertEquals("l1", groceries.id)
        assertEquals("Продукты", groceries.name)
        assertEquals(ListKind.GROCERIES, groceries.kind)
        assertEquals(ListSource.RECORDING, groceries.source)
        assertEquals("r-1", groceries.recordingId)

        val tasks = ListEntity("l2", "Дела", "TASKS", "MANUAL", null).toDomain()
        assertEquals(ListKind.TASKS, tasks.kind)
        assertEquals(ListSource.MANUAL, tasks.source)
        assertEquals(null, tasks.recordingId)
    }

    @Test
    fun `неизвестные значения enum списка дают fallback TASKS и MANUAL без потери имени`() {
        val entity = ListEntity("l3", "Странный список", "UNKNOWN_KIND", "UNKNOWN_SOURCE", "r-9")
        val list = entity.toDomain()
        assertEquals(ListKind.TASKS, list.kind)
        assertEquals(ListSource.MANUAL, list.source)
        assertEquals("Странный список", list.name)
        assertEquals("r-9", list.recordingId)
    }

    @Test
    fun `известные значения enum пункта разбираются в домен`() {
        val open = ListItemEntity(
            "i1", "l1", null, "Молоко", "OPEN", "MANUAL", 0, null
        ).toDomain()
        assertEquals("i1", open.id)
        assertEquals("l1", open.listId)
        assertEquals(null, open.parentId)
        assertEquals("Молоко", open.text)
        assertEquals(ListItemState.OPEN, open.state)
        assertEquals(ListSource.MANUAL, open.source)
        assertEquals(0, open.position)

        val done = ListItemEntity(
            "i2", "l1", "i1", "Хлеб", "DONE", "RECORDING", 1, "r-1"
        ).toDomain()
        assertEquals("i1", done.parentId)
        assertEquals(ListItemState.DONE, done.state)
        assertEquals(ListSource.RECORDING, done.source)
        assertEquals(1, done.position)
        assertEquals("r-1", done.recordingId)
    }

    @Test
    fun `неизвестные значения enum пункта дают fallback OPEN и MANUAL без потери текста`() {
        val entity = ListItemEntity(
            "i3", "l1", null, "Сыр", "UNKNOWN_STATE", "UNKNOWN_SOURCE", 4, null
        )
        val item = entity.toDomain()
        assertEquals(ListItemState.OPEN, item.state)
        assertEquals(ListSource.MANUAL, item.source)
        assertEquals("Сыр", item.text)
        assertEquals("l1", item.listId)
        assertEquals(4, item.position)
    }

    @Test
    fun `round-trip списка и пункта сохраняет все поля`() {
        val list = ListEntity("l1", "Продукты", "GROCERIES", "RECORDING", "r-1").toDomain()
        assertEquals("l1", list.toEntity().toDomain().id)
        assertEquals(list, list.toEntity().toDomain())

        val item = ListItemEntity(
            "i1", "l1", "p1", "Хлеб", "DONE", "RECORDING", 3, "r-1"
        ).toDomain()
        assertEquals(item, item.toEntity().toDomain())

        val tasks = VoicePlanList(
            id = "l2",
            name = "Дела",
            kind = ListKind.TASKS,
            source = ListSource.MANUAL,
            recordingId = null
        )
        val tasksEntity = tasks.toEntity()
        assertEquals("TASKS", tasksEntity.kind)
        assertEquals("MANUAL", tasksEntity.source)
        assertEquals(tasks, tasksEntity.toDomain())

        val done = ListItem(
            id = "i2",
            listId = "l2",
            parentId = null,
            text = "Позвонить",
            state = ListItemState.DONE,
            source = ListSource.RECORDING,
            position = 2,
            recordingId = "r-2"
        )
        val doneEntity = done.toEntity()
        assertEquals("DONE", doneEntity.state)
        assertEquals("RECORDING", doneEntity.source)
        assertEquals(done, doneEntity.toDomain())
    }
}
