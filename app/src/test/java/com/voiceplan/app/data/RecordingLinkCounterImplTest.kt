package com.voiceplan.app.data

import com.voiceplan.app.domain.ListKind
import com.voiceplan.app.domain.Proposal
import com.voiceplan.app.domain.ProposalStatus
import com.voiceplan.app.domain.ProposalType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordingLinkCounterImplTest {

    private fun proposal(
        id: String,
        recordingId: String,
        status: ProposalStatus
    ) = Proposal(
        id = id,
        recordingId = recordingId,
        type = ProposalType.TASK,
        name = "Позвонить",
        items = emptyList(),
        status = status,
        listKind = ListKind.TASKS,
        model = "rules-v1",
        createdAt = 1L
    )

    private suspend fun addItem(
        lists: InMemoryListRepository,
        listId: String,
        recordingId: String,
        position: Int
    ) = lists.addRecordingItem(listId, "пункт $position", recordingId, position)!!

    @Test
    fun `ноль ссылок на запись без пунктов и предложений`() = runTest {
        val counter = RecordingLinkCounterImpl(InMemoryListRepository(), InMemoryProposalRepository())
        assertEquals(0, counter.openLinks("r-1"))
    }

    @Test
    fun `пункты OPEN и DONE считаются`() = runTest {
        val lists = InMemoryListRepository()
        val proposals = InMemoryProposalRepository()
        val list = lists.addRecordingList("Продукты", ListKind.GROCERIES, "r-1")
        val open = addItem(lists, list.id, "r-1", 0)
        addItem(lists, list.id, "r-1", 1)
        lists.toggleItem(open.id)

        val counter = RecordingLinkCounterImpl(lists, proposals)
        assertEquals(2, counter.openLinks("r-1"))
    }

    @Test
    fun `пункт другого recordingId не считается`() = runTest {
        val lists = InMemoryListRepository()
        val proposals = InMemoryProposalRepository()
        val list = lists.addRecordingList("Продукты", ListKind.GROCERIES, "r-2")
        addItem(lists, list.id, "r-2", 0)

        val counter = RecordingLinkCounterImpl(lists, proposals)
        assertEquals(0, counter.openLinks("r-1"))
    }

    @Test
    fun `PENDING Proposal считается`() = runTest {
        val proposals = InMemoryProposalRepository()
        proposals.add(proposal("p-1", "r-1", ProposalStatus.PENDING))

        val counter = RecordingLinkCounterImpl(InMemoryListRepository(), proposals)
        assertEquals(1, counter.openLinks("r-1"))
    }

    @Test
    fun `ACCEPTED и REJECTED Proposal не считаются`() = runTest {
        val proposals = InMemoryProposalRepository()
        proposals.add(proposal("p-1", "r-1", ProposalStatus.ACCEPTED))
        proposals.add(proposal("p-2", "r-1", ProposalStatus.REJECTED))

        val counter = RecordingLinkCounterImpl(InMemoryListRepository(), proposals)
        assertEquals(0, counter.openLinks("r-1"))
    }

    @Test
    fun `ссылки суммируются по нескольким спискам и предложениям`() = runTest {
        val lists = InMemoryListRepository()
        val proposals = InMemoryProposalRepository()
        val first = lists.addRecordingList("Продукты", ListKind.GROCERIES, "r-1")
        addItem(lists, first.id, "r-1", 0)
        val second = lists.addRecordingList("Дела", ListKind.TASKS, "r-1")
        addItem(lists, second.id, "r-1", 0)
        addItem(lists, second.id, "r-1", 1)
        proposals.add(proposal("p-1", "r-1", ProposalStatus.PENDING))
        proposals.add(proposal("p-2", "r-1", ProposalStatus.ACCEPTED))

        val counter = RecordingLinkCounterImpl(lists, proposals)
        assertEquals(4, counter.openLinks("r-1"))
    }
}
