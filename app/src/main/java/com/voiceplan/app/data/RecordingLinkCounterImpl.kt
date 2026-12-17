package com.voiceplan.app.data

import com.voiceplan.app.domain.ProposalStatus
import com.voiceplan.app.domain.RecordingLinkCounter

/**
 * Счётчик открытых ссылок на запись для гвардов §5.2.
 *
 * Осознанное решение: открытой ссылкой считаются ВСЕ [com.voiceplan.app.domain.ListItem]
 * с `recordingId == id` (в том числе в состоянии DONE) и каждый Proposal в статусе
 * [ProposalStatus.PENDING]. Поведение консервативное: пока существует хоть один пункт,
 * порождённый из записи, запись не считается свободной от ссылок.
 */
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