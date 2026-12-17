package com.voiceplan.app.data.local

import com.voiceplan.app.domain.ListKind
import com.voiceplan.app.domain.Proposal
import com.voiceplan.app.domain.ProposalStatus
import com.voiceplan.app.domain.ProposalType

private const val LIST_SEPARATOR = "\n"

private fun parseProposalType(value: String): ProposalType =
    ProposalType.entries.firstOrNull { it.name == value } ?: ProposalType.TASK

private fun parseProposalStatus(value: String): ProposalStatus =
    ProposalStatus.entries.firstOrNull { it.name == value } ?: ProposalStatus.PENDING

private fun parseListKind(value: String): ListKind =
    ListKind.entries.firstOrNull { it.name == value } ?: ListKind.TASKS

private fun encodeList(values: List<String>): String =
    values.joinToString(LIST_SEPARATOR)

private fun decodeList(value: String): List<String> =
    if (value.isEmpty()) emptyList() else value.split(LIST_SEPARATOR)

/*
 * Явные правила fallback для неизвестных значений enum:
 * - ProposalType → TASK (неизвестный тип не создаёт список без явного запроса);
 * - ProposalStatus → PENDING (неизвестный статус не считается принятым/отклонённым);
 * - ListKind → TASKS (неизвестный вид списка не открывает доступ к покупкам).
 */
fun Proposal.toEntity(): ProposalEntity = ProposalEntity(
    id = id,
    recordingId = recordingId,
    type = type.name,
    name = name,
    items = encodeList(items),
    status = status.name,
    listKind = listKind.name,
    model = model,
    createdAt = createdAt,
    acceptedListId = acceptedListId,
    acceptedItemIds = encodeList(acceptedItemIds)
)

fun ProposalEntity.toDomain(): Proposal = Proposal(
    id = id,
    recordingId = recordingId,
    type = parseProposalType(type),
    name = name,
    items = decodeList(items),
    status = parseProposalStatus(status),
    listKind = parseListKind(listKind),
    model = model,
    createdAt = createdAt,
    acceptedListId = acceptedListId,
    acceptedItemIds = decodeList(acceptedItemIds)
)