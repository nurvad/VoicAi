package com.voiceplan.app.inbox

import com.voiceplan.app.data.InMemoryInboxRepository
import com.voiceplan.app.data.InMemoryListRepository
import com.voiceplan.app.data.InMemoryProposalRepository
import com.voiceplan.app.data.InboxRepository
import com.voiceplan.app.domain.ProposalStatus
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.RuleProposalGenerator
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoProposalIntegrationTest {

    @Test
    fun `авто-предложение создаётся после сохранения записи`() = runTest {
        val inbox = InMemoryInboxRepository()
        val proposals = InMemoryProposalRepository()
        val proposalsVm = ProposalViewModel(
            proposals,
            InMemoryListRepository(),
            inbox,
            RuleProposalGenerator(),
            this
        )
        val inboxVm = InboxViewModel(inbox, this, onRecorded = { proposalsVm.suggest(it.id) })
        advanceUntilIdle()

        inboxVm.onInputChange("Купить молоко, хлеб, творог")
        inboxVm.capture()
        advanceUntilIdle()

        val record = inboxVm.state.value.records.single()
        val saved = proposals.byRecording(record.id)
        assertEquals(1, saved.size)
        assertEquals(ProposalStatus.PENDING, saved.single().status)
        assertEquals(record.id, saved.single().recordingId)
        assertNull(inboxVm.state.value.error)
        assertNull(proposalsVm.state.value.error)
    }

    @Test
    fun `второе сохранение даёт вторую запись со своим предложением без дублей`() = runTest {
        val inbox = InMemoryInboxRepository()
        val proposals = InMemoryProposalRepository()
        val proposalsVm = ProposalViewModel(
            proposals,
            InMemoryListRepository(),
            inbox,
            RuleProposalGenerator(),
            this
        )
        val inboxVm = InboxViewModel(inbox, this, onRecorded = { proposalsVm.suggest(it.id) })
        advanceUntilIdle()

        inboxVm.onInputChange("Купить молоко, хлеб, творог")
        inboxVm.capture()
        advanceUntilIdle()
        inboxVm.onInputChange("Позвонить маме")
        inboxVm.capture()
        advanceUntilIdle()

        val records = inboxVm.state.value.records
        assertEquals(2, records.size)
        records.forEach { record ->
            assertEquals(1, proposals.byRecording(record.id).size)
        }
        assertEquals(2, proposals.all().size)
        assertEquals(2, proposalsVm.state.value.proposals.size)
    }

    @Test
    fun `пустой ввод и сбой сохранения не создают предложений`() = runTest {
        val inbox = InMemoryInboxRepository()
        val proposals = InMemoryProposalRepository()
        val proposalsVm = ProposalViewModel(
            proposals,
            InMemoryListRepository(),
            inbox,
            RuleProposalGenerator(),
            this
        )
        val inboxVm = InboxViewModel(inbox, this, onRecorded = { proposalsVm.suggest(it.id) })
        advanceUntilIdle()

        inboxVm.onInputChange("   ")
        inboxVm.capture()
        advanceUntilIdle()
        assertTrue(proposals.all().isEmpty())

        val failingInbox = FailingInboxRepository()
        val failingProposals = InMemoryProposalRepository()
        val failingProposalsVm = ProposalViewModel(
            failingProposals,
            InMemoryListRepository(),
            failingInbox,
            RuleProposalGenerator(),
            this
        )
        val failingInboxVm = InboxViewModel(
            failingInbox,
            this,
            onRecorded = { failingProposalsVm.suggest(it.id) }
        )
        advanceUntilIdle()
        failingInboxVm.onInputChange("Не сохранится")
        failingInboxVm.capture()
        advanceUntilIdle()

        assertTrue(failingProposals.all().isEmpty())
        assertEquals(InboxViewModel.UiError.SAVE_FAILED, failingInboxVm.state.value.error)
    }
}

private class FailingInboxRepository : InboxRepository {
    override suspend fun add(recording: Recording) {
        throw IllegalStateException("disk full")
    }

    override suspend fun all(): List<Recording> = emptyList()
    override suspend fun getById(id: String): Recording? = null
    override suspend fun confirm(id: String) = Unit
    override suspend fun delete(id: String) = Unit
}