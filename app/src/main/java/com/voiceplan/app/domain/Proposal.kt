package com.voiceplan.app.domain

enum class ProposalType {
    LIST,
    TASK
}

enum class ProposalStatus {
    PENDING,
    ACCEPTED,
    REJECTED
}

data class Proposal(
    val id: String,
    val recordingId: String,
    val type: ProposalType,
    val name: String,
    val items: List<String> = emptyList(),
    val status: ProposalStatus = ProposalStatus.PENDING,
    val listKind: ListKind = ListKind.TASKS,
    val model: String = "rules-v1",
    val createdAt: Long,
    val acceptedListId: String? = null,
    val acceptedItemIds: List<String> = emptyList()
)