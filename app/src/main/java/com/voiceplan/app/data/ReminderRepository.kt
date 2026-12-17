package com.voiceplan.app.data

import com.voiceplan.app.domain.Reminder
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

interface ReminderRepository {
    suspend fun add(reminder: Reminder)
    suspend fun update(reminder: Reminder)
    suspend fun delete(id: String)
    suspend fun all(): List<Reminder>
    suspend fun getById(id: String): Reminder?
}

class InMemoryReminderRepository : ReminderRepository {
    private val items = mutableListOf<Reminder>()
    private val mutex = Mutex()

    override suspend fun add(reminder: Reminder) {
        mutex.withLock {
            val index = items.indexOfFirst { it.id == reminder.id }
            if (index != -1) items[index] = reminder else items.add(reminder)
        }
    }

    override suspend fun update(reminder: Reminder) {
        mutex.withLock {
            val index = items.indexOfFirst { it.id == reminder.id }
            if (index != -1) items[index] = reminder
        }
    }

    override suspend fun delete(id: String) {
        mutex.withLock { items.removeAll { it.id == id } }
    }

    override suspend fun all(): List<Reminder> = mutex.withLock {
        items.sortedWith(compareBy({ it.dueAtMillisZoned }, { it.id }))
    }

    override suspend fun getById(id: String): Reminder? = mutex.withLock {
        items.firstOrNull { it.id == id }
    }
}