package com.voiceplan.app.data

import com.voiceplan.app.domain.ProposalStatus
import com.voiceplan.app.domain.RecordingLinkCounter

class RecordingLinkCounterImpl(
    private val listRepository: ListRepository,
    private val proposalRepository: ProposalRepository
) : RecordingLinkCounter {
    override suspend fun openLinks(recordingId: String): Int {
        val openItems = listRepository.lists().sumOf { list ->
            listRepository.itemsOf(list.id).count { it.recordingId == recordingId }
        }
        val openProposals = proposalRepository.byRecording(recordingId)
            .count { it.status == ProposalStatus.PENDING }
        return openItems + openProposals
    }
}