package com.voiceplan.app.data

import com.voiceplan.app.domain.Recording

interface InboxRepository {
    fun add(recording: Recording)
    fun all(): List<Recording>
}

class InMemoryInboxRepository : InboxRepository {
    private val items = mutableListOf<Recording>()

    override fun add(recording: Recording) {
        items.add(0, recording)
    }

    override fun all(): List<Recording> = items.toList()
}
