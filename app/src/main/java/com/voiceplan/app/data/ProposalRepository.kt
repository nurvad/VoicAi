package com.voiceplan.app.data

import com.voiceplan.app.domain.Proposal
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

interface ProposalRepository {
    suspend fun add(proposal: Proposal)
    suspend fun update(proposal: Proposal)
    suspend fun getById(id: String): Proposal?
    suspend fun all(): List<Proposal>
    suspend fun byRecording(recordingId: String): List<Proposal>
    suspend fun delete(id: String): Unit = throw UnsupportedOperationException()
}

class InMemoryProposalRepository : ProposalRepository {
    private val items = mutableListOf<Proposal>()
    private val mutex = Mutex()

    override suspend fun add(proposal: Proposal) {
        mutex.withLock {
            val index = items.indexOfFirst { it.id == proposal.id }
            if (index != -1) items[index] = proposal else items.add(proposal)
        }
    }

    override suspend fun update(proposal: Proposal) {
        mutex.withLock {
            val index = items.indexOfFirst { it.id == proposal.id }
            if (index != -1) items[index] = proposal
        }
    }

    override suspend fun getById(id: String): Proposal? = mutex.withLock {
        items.firstOrNull { it.id == id }
    }

    override suspend fun all(): List<Proposal> = mutex.withLock {
        items.sortedWith(compareBy({ it.createdAt }, { it.id }))
    }

    override suspend fun byRecording(recordingId: String): List<Proposal> = mutex.withLock {
        items.filter { it.recordingId == recordingId }
            .sortedWith(compareBy({ it.createdAt }, { it.id }))
    }

    override suspend fun delete(id: String) {
        mutex.withLock {
            items.removeAll { it.id == id }
        }
    }
}