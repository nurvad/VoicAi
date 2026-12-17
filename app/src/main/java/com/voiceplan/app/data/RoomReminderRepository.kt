package com.voiceplan.app.data

import com.voiceplan.app.data.local.ReminderDao
import com.voiceplan.app.data.local.toDomain
import com.voiceplan.app.data.local.toEntity
import com.voiceplan.app.domain.Reminder
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RoomReminderRepository(
    private val dao: ReminderDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ReminderRepository {
    override suspend fun add(reminder: Reminder) {
        withContext(ioDispatcher) {
            dao.upsert(reminder.toEntity())
        }
    }

    override suspend fun update(reminder: Reminder) {
        withContext(ioDispatcher) {
            dao.upsert(reminder.toEntity())
        }
    }

    override suspend fun delete(id: String) {
        withContext(ioDispatcher) {
            dao.delete(id)
        }
    }

    override suspend fun all(): List<Reminder> = withContext(ioDispatcher) {
        dao.all().map { it.toDomain() }
    }

    override suspend fun getById(id: String): Reminder? = withContext(ioDispatcher) {
        dao.byId(id)?.toDomain()
    }
}