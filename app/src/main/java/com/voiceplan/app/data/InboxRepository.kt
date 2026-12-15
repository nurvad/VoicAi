package com.voiceplan.app.data

import com.voiceplan.app.domain.Recording

interface InboxRepository {
    suspend fun add(recording: Recording)
    suspend fun all(): List<Recording>
}

class InMemoryInboxRepository : InboxRepository {
    private val items = mutableListOf<Recording>()

    override suspend fun add(recording: Recording) {
        items.add(0, recording)
    }

    override suspend fun all(): List<Recording> = items.toList()
}
