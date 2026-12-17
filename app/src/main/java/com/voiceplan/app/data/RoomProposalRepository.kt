package com.voiceplan.app.data

import com.voiceplan.app.data.local.ProposalDao
import com.voiceplan.app.data.local.toDomain
import com.voiceplan.app.data.local.toEntity
import com.voiceplan.app.domain.Proposal
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RoomProposalRepository(
    private val dao: ProposalDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : ProposalRepository {
    override suspend fun add(proposal: Proposal) {
        withContext(ioDispatcher) {
            dao.upsert(proposal.toEntity())
        }
    }

    override suspend fun update(proposal: Proposal) {
        withContext(ioDispatcher) {
            dao.upsert(proposal.toEntity())
        }
    }

    override suspend fun getById(id: String): Proposal? = withContext(ioDispatcher) {
        dao.byId(id)?.toDomain()
    }

    override suspend fun all(): List<Proposal> = withContext(ioDispatcher) {
        dao.all().map { it.toDomain() }
    }

    override suspend fun byRecording(recordingId: String): List<Proposal> = withContext(ioDispatcher) {
        dao.byRecording(recordingId).map { it.toDomain() }
    }

    override suspend fun delete(id: String) {
        withContext(ioDispatcher) {
            dao.deleteById(id)
        }
    }
}