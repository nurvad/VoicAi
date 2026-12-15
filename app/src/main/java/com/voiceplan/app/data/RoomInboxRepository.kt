package com.voiceplan.app.data

import com.voiceplan.app.data.local.InboxDao
import com.voiceplan.app.data.local.toDomain
import com.voiceplan.app.data.local.toEntity
import com.voiceplan.app.domain.Recording
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RoomInboxRepository(
    private val dao: InboxDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : InboxRepository {
    override suspend fun add(recording: Recording) {
        withContext(ioDispatcher) {
            dao.insert(recording.toEntity())
        }
    }

    override suspend fun all(): List<Recording> = withContext(ioDispatcher) {
        dao.getAll().map { it.toDomain() }
    }
}
