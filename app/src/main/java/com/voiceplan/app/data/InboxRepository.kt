package com.voiceplan.app.data

import com.voiceplan.app.domain.LabelProposal
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.Retention

interface InboxRepository {
    suspend fun add(recording: Recording)
    suspend fun all(): List<Recording>
    suspend fun getById(id: String): Recording?
    suspend fun confirm(id: String)
    suspend fun delete(id: String)
    suspend fun updateLabel(id: String, label: LabelProposal) {
        throw UnsupportedOperationException()
    }
}

class InMemoryInboxRepository : InboxRepository {
    private val items = mutableListOf<Recording>()

    override suspend fun add(recording: Recording) {
        items.add(0, recording)
    }

    override suspend fun all(): List<Recording> = items.toList()

    override suspend fun getById(id: String): Recording? = items.firstOrNull { it.id == id }

    override suspend fun confirm(id: String) {
        val index = items.indexOfFirst { it.id == id }
        if (index != -1) {
            items[index] = items[index].copy(confirmed = true, retention = Retention.RETAINED)
        }
    }

    override suspend fun delete(id: String) {
        items.removeAll { it.id == id }
    }

    override suspend fun updateLabel(id: String, label: LabelProposal) {
        val index = items.indexOfFirst { it.id == id }
        if (index != -1) items[index] = items[index].copy(label = label)
    }
}
