package com.voiceplan.app.data.local

import com.voiceplan.app.domain.ListKind
import com.voiceplan.app.domain.Proposal
import com.voiceplan.app.domain.ProposalStatus
import com.voiceplan.app.domain.ProposalType
import org.junit.Assert.assertEquals
import org.junit.Test

class ProposalMapperTest {

    @Test
    fun `round trip сохраняет все поля предложения`() {
        val proposal = Proposal(
            id = "p-1",
            recordingId = "r-1",
            type = ProposalType.LIST,
            name = "Продукты",
            items = listOf("молоко", "хлеб", "творог"),
            status = ProposalStatus.ACCEPTED,
            listKind = ListKind.GROCERIES,
            model = "rules-v1",
            createdAt = 1234L,
            acceptedListId = "l-1",
            acceptedItemIds = listOf("i-1", "i-2", "i-3")
        )
        val restored = proposal.toEntity().toDomain()
        assertEquals(proposal, restored)
    }

    @Test
    fun `пустые списки items и acceptedItemIds сохраняются`() {
        val proposal = Proposal(
            id = "p-2",
            recordingId = "r-2",
            type = ProposalType.TASK,
            name = "Позвонить",
            items = emptyList(),
            status = ProposalStatus.PENDING,
            listKind = ListKind.TASKS,
            model = "rules-v1",
            createdAt = 1L
        )
        val restored = proposal.toEntity().toDomain()
        assertEquals(proposal, restored)
        assertEquals(emptyList<String>(), restored.items)
        assertEquals(emptyList<String>(), restored.acceptedItemIds)
    }

    @Test
    fun `неизвестные enum безопасно разбираются с fallback`() {
        val entity = ProposalEntity(
            id = "p-3",
            recordingId = "r-3",
            type = "UNKNOWN_TYPE",
            name = "Текст",
            items = "",
            status = "UNKNOWN_STATUS",
            listKind = "UNKNOWN_KIND",
            model = "rules-v1",
            createdAt = 5L,
            acceptedListId = null,
            acceptedItemIds = ""
        )
        val domain = entity.toDomain()
        assertEquals(ProposalType.TASK, domain.type)
        assertEquals(ProposalStatus.PENDING, domain.status)
        assertEquals(ListKind.TASKS, domain.listKind)
        assertEquals("Текст", domain.name)
    }
}