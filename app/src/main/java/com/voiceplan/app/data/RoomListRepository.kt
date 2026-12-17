package com.voiceplan.app.data

import com.voiceplan.app.data.local.ListDao
import com.voiceplan.app.data.local.toDomain
import com.voiceplan.app.data.local.toEntity
import com.voiceplan.app.domain.ListItem
import com.voiceplan.app.domain.ListItemState
import com.voiceplan.app.domain.ListKind
import com.voiceplan.app.domain.ListSource
import com.voiceplan.app.domain.VoicePlanList
import java.util.UUID
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RoomListRepository(
    private val dao: ListDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ListRepository {
    override suspend fun addList(name: String, kind: ListKind): VoicePlanList = withContext(ioDispatcher) {
        val list = VoicePlanList(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            kind = kind,
            source = ListSource.MANUAL,
            recordingId = null
        )
        dao.insertList(list.toEntity())
        list
    }

    override suspend fun addItem(listId: String, text: String): ListItem? = withContext(ioDispatcher) {
        if (dao.getList(listId) == null) return@withContext null
        val item = ListItem(
            id = UUID.randomUUID().toString(),
            listId = listId,
            parentId = null,
            text = text.trim(),
            state = ListItemState.OPEN,
            source = ListSource.MANUAL,
            position = dao.maxPosition(listId) + 1,
            recordingId = null
        )
        dao.insertItem(item.toEntity())
        item
    }

    override suspend fun addSubItem(parentItemId: String, text: String): ListItem? = withContext(ioDispatcher) {
        val parent = dao.getItem(parentItemId) ?: return@withContext null
        if (parent.parentId != null) return@withContext null
        val item = ListItem(
            id = UUID.randomUUID().toString(),
            listId = parent.listId,
            parentId = parent.id,
            text = text.trim(),
            state = ListItemState.OPEN,
            source = ListSource.MANUAL,
            position = dao.maxPosition(parent.listId) + 1,
            recordingId = null
        )
        dao.insertItem(item.toEntity())
        item
    }

    override suspend fun toggleItem(itemId: String) {
        withContext(ioDispatcher) {
            dao.toggleItem(itemId)
        }
    }

    override suspend fun lists(): List<VoicePlanList> = withContext(ioDispatcher) {
        dao.lists().map { it.toDomain() }
    }

    override suspend fun itemsOf(listId: String): List<ListItem> = withContext(ioDispatcher) {
        dao.itemsOf(listId).map { it.toDomain() }
    }

    override suspend fun addRecordingList(
        name: String,
        kind: ListKind,
        recordingId: String
    ): VoicePlanList = withContext(ioDispatcher) {
        val list = VoicePlanList(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            kind = kind,
            source = ListSource.RECORDING,
            recordingId = recordingId
        )
        dao.insertList(list.toEntity())
        list
    }

    override suspend fun addRecordingItem(
        listId: String,
        text: String,
        recordingId: String,
        position: Int
    ): ListItem? = withContext(ioDispatcher) {
        if (dao.getList(listId) == null) return@withContext null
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
        dao.insertItem(item.toEntity())
        item
    }

    override suspend fun getList(id: String): VoicePlanList? = withContext(ioDispatcher) {
        dao.getList(id)?.toDomain()
    }

    override suspend fun deleteList(id: String) {
        withContext(ioDispatcher) {
            dao.deleteList(id)
        }
    }

    override suspend fun deleteItem(id: String) {
        withContext(ioDispatcher) {
            dao.deleteItem(id)
        }
    }

    override suspend fun updateItemPosition(itemId: String, position: Int) {
        withContext(ioDispatcher) {
            dao.updateItemPosition(itemId, position)
        }
    }
}