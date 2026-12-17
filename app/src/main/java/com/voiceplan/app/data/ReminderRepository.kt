package com.voiceplan.app.data

import com.voiceplan.app.domain.Reminder

interface ReminderRepository {
    suspend fun add(reminder: Reminder)
    suspend fun update(reminder: Reminder)
    suspend fun delete(id: String)
    suspend fun all(): List<Reminder>
    suspend fun getById(id: String): Reminder?
}

class InMemoryReminderRepository : ReminderRepository {
    private val items = mutableListOf<Reminder>()

    override suspend fun add(reminder: Reminder) {
        items.add(reminder)
    }

    override suspend fun update(reminder: Reminder) {
        val index = items.indexOfFirst { it.id == reminder.id }
        if (index != -1) items[index] = reminder
    }

    override suspend fun delete(id: String) {
        items.removeAll { it.id == id }
    }

    override suspend fun all(): List<Reminder> =
        items.sortedWith(compareBy({ it.dueAtMillisZoned }, { it.id }))

    override suspend fun getById(id: String): Reminder? =
        items.firstOrNull { it.id == id }
}