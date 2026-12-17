package com.voiceplan.app.domain

import java.util.UUID

interface ProposalGenerator {
    fun propose(recording: Recording): List<Proposal>
}

class RuleProposalGenerator(
    private val now: () -> Long = { System.currentTimeMillis() },
    private val newId: () -> String = { UUID.randomUUID().toString() }
) : ProposalGenerator {

    // Явный перечень [иИ] вместо IGNORE_CASE/UNICODE_CASE: на JVM/Android IGNORE_CASE
    // не делает регистр кириллицы независимым, поэтому оба регистра перечислены явно.
    private val delimiter = Regex("[,;\\n]|\\s+[иИ]\\s+")
    private val groceriesMarkers = listOf(
        "купить", "молоко", "хлеб", "продукт", "яйца", "творог", "кофе"
    )

    override fun propose(recording: Recording): List<Proposal> {
        val text = recording.text.trim()
        if (text.isEmpty()) return emptyList()
        val label = LabelingRules.classify(text)
        val colonIndex = text.indexOf(':')
        val header = if (colonIndex >= 0) text.substring(0, colonIndex).trim() else ""
        val body = if (colonIndex >= 0) text.substring(colonIndex + 1) else text
        val parts = splitParts(body)
        return if (label.type == ThoughtType.LIST && parts.size >= 2) {
            val kind = if (hasGroceriesMarkers(text)) ListKind.GROCERIES else ListKind.TASKS
            val name = header.ifEmpty { ProposalDefaults.defaultListName(kind) }
            listOf(
                Proposal(
                    id = newId(),
                    recordingId = recording.id,
                    type = ProposalType.LIST,
                    name = name,
                    items = parts,
                    status = ProposalStatus.PENDING,
                    listKind = kind,
                    model = MODEL,
                    createdAt = now()
                )
            )
        } else {
            listOf(
                Proposal(
                    id = newId(),
                    recordingId = recording.id,
                    type = ProposalType.TASK,
                    name = text,
                    items = emptyList(),
                    status = ProposalStatus.PENDING,
                    listKind = ListKind.TASKS,
                    model = MODEL,
                    createdAt = now()
                )
            )
        }
    }

    private fun splitParts(body: String): List<String> =
        body.split(delimiter)
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    private fun hasGroceriesMarkers(text: String): Boolean {
        val lower = text.lowercase()
        return groceriesMarkers.any { lower.contains(it) }
    }

    companion object {
        const val MODEL = "rules-v1"
    }
}