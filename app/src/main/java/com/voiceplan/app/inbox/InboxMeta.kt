package com.voiceplan.app.inbox

import com.voiceplan.app.domain.Proposal
import com.voiceplan.app.domain.ProposalStatus
import com.voiceplan.app.domain.Recording

// Чистые хелперы меты карточки инбокса (без Android и русских строк).
// Мета «будильник» отложена (задача #27-E) и здесь не вычисляется.

fun pendingProposalCount(proposals: List<Proposal>, recordingId: String): Int =
    proposals.count { it.recordingId == recordingId && it.status == ProposalStatus.PENDING }

fun hasAnyProposals(proposals: List<Proposal>, recordingId: String): Boolean =
    proposals.any { it.recordingId == recordingId }

fun isWaitingForAnalysis(record: Recording, proposals: List<Proposal>): Boolean =
    !record.confirmed && !hasAnyProposals(proposals, record.id)

fun waitingCount(records: List<Recording>, proposals: List<Proposal>): Int =
    records.count { isWaitingForAnalysis(it, proposals) }