package com.voiceplan.app.data

import com.voiceplan.app.domain.ListItem
import com.voiceplan.app.domain.ListItemState
import com.voiceplan.app.domain.ListKind
import com.voiceplan.app.domain.ListSource
import com.voiceplan.app.domain.VoicePlanList
import java.util.UUID

interface ListRepository {
    suspend fun addList(name: String, kind: ListKind): VoicePlanList
    suspend fun addItem(listId: String, text: String): ListItem?
    suspend fun addSubItem(parentItemId: String, text: String): ListItem?
    suspend fun toggleItem(itemId: String)
    suspend fun lists(): List<VoicePlanList>
    suspend fun itemsOf(listId: String): List<ListItem>

    suspend fun addRecordingList(name: String, kind: ListKind, recordingId: String): VoicePlanList =
        throw UnsupportedOperationException()

    suspend fun addRecordingItem(
        listId: String,
        text: String,
        recordingId: String,
        position: Int
    ): ListItem? = throw UnsupportedOperationException()

    suspend fun getList(id: String): VoicePlanList? = throw UnsupportedOperationException()

    suspend fun deleteList(id: String): Unit = throw UnsupportedOperationException()

    suspend fun deleteItem(id: String): Unit = throw UnsupportedOperationException()

    suspend fun updateItemPosition(itemId: String, position: Int): Unit =
        throw UnsupportedOperationException()
}

class InMemoryListRepository : ListRepository {
    private val lists = mutableListOf<VoicePlanList>()
    private val items = mutableListOf<ListItem>()

    override suspend fun addList(name: String, kind: ListKind): VoicePlanList {
        val list = VoicePlanList(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            kind = kind,
            source = ListSource.MANUAL,
            recordingId = null
        )
        lists.add(list)
        return list
    }

    override suspend fun addItem(listId: String, text: String): ListItem? {
        if (lists.none { it.id == listId }) return null
        val item = ListItem(
            id = UUID.randomUUID().toString(),
            listId = listId,
            parentId = null,
            text = text.trim(),
            state = ListItemState.OPEN,
            source = ListSource.MANUAL,
            position = nextPosition(listId),
            recordingId = null
        )
        items.add(item)
        return item
    }

    override suspend fun addSubItem(parentItemId: String, text: String): ListItem? {
        val parent = items.firstOrNull { it.id == parentItemId } ?: return null
        if (parent.parentId != null) return null
        val item = ListItem(
            id = UUID.randomUUID().toString(),
            listId = parent.listId,
            parentId = parent.id,
            text = text.trim(),
            state = ListItemState.OPEN,
            source = ListSource.MANUAL,
            position = nextPosition(parent.listId),
            recordingId = null
        )
        items.add(item)
        return item
    }

    override suspend fun toggleItem(itemId: String) {
        val index = items.indexOfFirst { it.id == itemId }
        if (index != -1) {
            val item = items[index]
            items[index] = item.copy(
                state = if (item.state == ListItemState.OPEN) ListItemState.DONE else ListItemState.OPEN
            )
        }
    }

    override suspend fun lists(): List<VoicePlanList> =
        lists.sortedWith(compareBy({ it.name }, { it.id }))

    override suspend fun itemsOf(listId: String): List<ListItem> =
        items.filter { it.listId == listId }.sortedWith(compareBy({ it.position }, { it.id }))

    override suspend fun addRecordingList(
        name: String,
        kind: ListKind,
        recordingId: String
    ): VoicePlanList {
        val list = VoicePlanList(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            kind = kind,
            source = ListSource.RECORDING,
            recordingId = recordingId
        )
        lists.add(list)
        return list
    }

    override suspend fun addRecordingItem(
        listId: String,
        text: String,
        recordingId: String,
        position: Int
    ): ListItem? {
        if (lists.none { it.id == listId }) return null
        val item = ListItem(
            id = UUID.randomUUID().toString(),
            listId = listId,
            parentId = null,
            text = text.trim(),
            state = ListItemState.OPEN,
            source = ListSource.RECORDING,
            position = position,
            recordingId = recordingId
        )
        items.add(item)
        return item
    }

    override suspend fun getList(id: String): VoicePlanList? =
        lists.firstOrNull { it.id == id }

    override suspend fun deleteList(id: String) {
        lists.removeAll { it.id == id }
        items.removeAll { it.listId == id }
    }

    override suspend fun deleteItem(id: String) {
        items.removeAll { it.id == id }
    }

    override suspend fun updateItemPosition(itemId: String, position: Int) {
        val index = items.indexOfFirst { it.id == itemId }
        if (index != -1) {
            items[index] = items[index].copy(position = position)
        }
    }

    private fun nextPosition(listId: String): Int =
        items.filter { it.listId == listId }.maxOfOrNull { it.position }?.plus(1) ?: 0
}