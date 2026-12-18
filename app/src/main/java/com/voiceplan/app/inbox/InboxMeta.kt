package com.voiceplan.app.inbox

import com.voiceplan.app.domain.Proposal
import com.voiceplan.app.domain.ProposalStatus
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.ThoughtType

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

// Следующий тип метки по кругу порядка ThoughtType.entries (TASK, IDEA, FACT, LIST).
fun nextThoughtType(current: ThoughtType, forward: Boolean): ThoughtType {
    val entries = ThoughtType.entries
    val index = entries.indexOf(current)
    if (index < 0) return entries.first()
    val step = if (forward) 1 else entries.size - 1
    return entries[(index + step) % entries.size]
}