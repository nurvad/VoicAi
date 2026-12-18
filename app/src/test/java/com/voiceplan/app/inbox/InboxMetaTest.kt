package com.voiceplan.app.inbox

import com.voiceplan.app.domain.LabelProposal
import com.voiceplan.app.domain.LabelSource
import com.voiceplan.app.domain.Proposal
import com.voiceplan.app.domain.ProposalStatus
import com.voiceplan.app.domain.ProposalType
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.ThoughtType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InboxMetaTest {

    private fun recording(id: String, confirmed: Boolean = false) = Recording(
        id = id,
        text = "Текст",
        label = LabelProposal(ThoughtType.TASK, 81, LabelSource.RULES),
        createdAt = 1_000L,
        confirmed = confirmed
    )

    private fun proposal(
        id: String,
        recordingId: String,
        status: ProposalStatus = ProposalStatus.PENDING
    ) = Proposal(
        id = id,
        recordingId = recordingId,
        type = ProposalType.TASK,
        name = "Задача",
        status = status,
        createdAt = 1L
    )

    @Test
    fun `pendingProposalCount считает только PENDING нужной записи`() {
        val proposals = listOf(
            proposal("p-1", "r-1", ProposalStatus.PENDING),
            proposal("p-2", "r-1", ProposalStatus.ACCEPTED),
            proposal("p-3", "r-1", ProposalStatus.REJECTED),
            proposal("p-4", "r-1", ProposalStatus.PENDING),
            proposal("p-5", "r-2", ProposalStatus.PENDING)
        )
        assertEquals(2, pendingProposalCount(proposals, "r-1"))
        assertEquals(1, pendingProposalCount(proposals, "r-2"))
        assertEquals(0, pendingProposalCount(proposals, "r-3"))
    }

    @Test
    fun `hasAnyProposals учитывает предложения любого статуса`() {
        val proposals = listOf(
            proposal("p-1", "r-1", ProposalStatus.REJECTED),
            proposal("p-2", "r-2", ProposalStatus.PENDING)
        )
        assertTrue(hasAnyProposals(proposals, "r-1"))
        assertTrue(hasAnyProposals(proposals, "r-2"))
        assertFalse(hasAnyProposals(proposals, "r-3"))
    }

    @Test
    fun `isWaitingForAnalysis только для неподтверждённой записи без предложений`() {
        val proposals = listOf(proposal("p-1", "r-with"))
        assertTrue(isWaitingForAnalysis(recording("r-none"), proposals))
        assertFalse(isWaitingForAnalysis(recording("r-with"), proposals))
        assertFalse(isWaitingForAnalysis(recording("r-none", confirmed = true), proposals))
    }

    @Test
    fun `waitingCount считает неподтверждённые записи без предложений`() {
        val records = listOf(
            recording("r-1"),
            recording("r-2"),
            recording("r-3", confirmed = true),
            recording("r-4")
        )
        val proposals = listOf(
            proposal("p-1", "r-2"),
            proposal("p-2", "r-3", ProposalStatus.REJECTED)
        )
        assertEquals(2, waitingCount(records, proposals))
    }
}