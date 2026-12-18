package com.voiceplan.app.inbox

import com.voiceplan.app.data.InMemoryInboxRepository
import com.voiceplan.app.data.InMemoryProposalRepository
import com.voiceplan.app.data.InboxRepository
import com.voiceplan.app.data.ListRepository
import com.voiceplan.app.data.ProposalRepository
import com.voiceplan.app.domain.LabelProposal
import com.voiceplan.app.domain.LabelSource
import com.voiceplan.app.domain.ListItem
import com.voiceplan.app.domain.ListItemState
import com.voiceplan.app.domain.ListKind
import com.voiceplan.app.domain.ListSource
import com.voiceplan.app.domain.Proposal
import com.voiceplan.app.domain.ProposalDefaults
import com.voiceplan.app.domain.ProposalGenerator
import com.voiceplan.app.domain.ProposalStatus
import com.voiceplan.app.domain.ProposalType
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.RuleProposalGenerator
import com.voiceplan.app.domain.ThoughtType
import com.voiceplan.app.domain.VoicePlanList
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProposalViewModelTest {

    private fun recording(id: String, text: String, confirmed: Boolean = false) = Recording(
        id = id,
        text = text,
        label = LabelProposal(ThoughtType.LIST, 85, LabelSource.RULES),
        createdAt = 1L,
        confirmed = confirmed
    )

    private fun proposal(
        id: String,
        recordingId: String,
        type: ProposalType = ProposalType.LIST,
        name: String = "Продукты",
        items: List<String> = listOf("молоко", "хлеб"),
        status: ProposalStatus = ProposalStatus.PENDING,
        listKind: ListKind = ListKind.GROCERIES
    ) = Proposal(
        id = id,
        recordingId = recordingId,
        type = type,
        name = name,
        items = items,
        status = status,
        listKind = listKind,
        model = "rules-v1",
        createdAt = 1L
    )

    @Test
    fun `suggest генерирует и сохраняет PENDING предложения`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб, творог"))
        val proposals = InMemoryProposalRepository()
        val lists = FakeListRepository()
        val vm = ProposalViewModel(
            proposals, lists, inbox,
            RuleProposalGenerator(now = { 10L }, newId = { "p-1" }),
            this
        )
        advanceUntilIdle()

        vm.suggest("r-1")
        advanceUntilIdle()

        val saved = proposals.byRecording("r-1")
        assertEquals(1, saved.size)
        assertEquals(ProposalStatus.PENDING, saved.single().status)
        assertEquals("r-1", saved.single().recordingId)
        assertEquals(vm.state.value.proposals.size, 1)
    }

    @Test
    fun `повторный suggest не дублирует предложения`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб, творог"))
        val proposals = InMemoryProposalRepository()
        val lists = FakeListRepository()
        var counter = 0
        val vm = ProposalViewModel(
            proposals, lists, inbox,
            RuleProposalGenerator(now = { 10L }, newId = { "p-${counter++}" }),
            this
        )
        advanceUntilIdle()

        vm.suggest("r-1")
        advanceUntilIdle()
        vm.suggest("r-1")
        advanceUntilIdle()
        vm.suggest("r-1")
        advanceUntilIdle()

        assertEquals(1, proposals.byRecording("r-1").size)
        assertEquals(1, vm.state.value.proposals.size)
    }

    @Test
    fun `два suggest параллельно создают предложения один раз`() = runTest {
        val inbox = DelayedInboxRepository(
            InMemoryInboxRepository().apply {
                add(recording("r-1", "Купить молоко, хлеб, творог"))
            }
        )
        val proposals = InMemoryProposalRepository()
        val lists = FakeListRepository()
        val vm = ProposalViewModel(
            proposals, lists, inbox,
            RuleProposalGenerator(now = { 10L }, newId = { "p-1" }),
            this
        )
        advanceUntilIdle()

        vm.suggest("r-1")
        vm.suggest("r-1")
        advanceUntilIdle()

        assertEquals(1, proposals.byRecording("r-1").size)
        assertEquals(1, vm.state.value.proposals.size)
    }

    @Test
    fun `accept LIST создаёт список и пункты с source RECORDING и recordingId`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = InMemoryProposalRepository()
        proposals.add(
            proposal("p-1", "r-1", items = listOf("молоко", "хлеб", "творог"))
        )
        val lists = FakeListRepository()
        val vm = ProposalViewModel(proposals, lists, inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.accept("p-1")
        advanceUntilIdle()

        val list = lists.lists().single()
        assertEquals(ListKind.GROCERIES, list.kind)
        assertEquals(ListSource.RECORDING, list.source)
        assertEquals("r-1", list.recordingId)
        assertEquals("Продукты", list.name)

        val items = lists.itemsOf(list.id)
        assertEquals(listOf("молоко", "хлеб", "творог"), items.map { it.text })
        assertEquals(listOf(0, 1, 2), items.map { it.position })
        assertTrue(items.all { it.source == ListSource.RECORDING })
        assertTrue(items.all { it.recordingId == "r-1" })

        val accepted = proposals.getById("p-1")!!
        assertEquals(ProposalStatus.ACCEPTED, accepted.status)
        assertEquals(list.id, accepted.acceptedListId)
        assertEquals(items.map { it.id }, accepted.acceptedItemIds)
        assertNull(vm.state.value.error)
    }

    @Test
    fun `accept TASK создаёт список Дела и один пункт с текстом записи`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-2", "Позвонить в сервис"))
        val proposals = InMemoryProposalRepository()
        proposals.add(
            proposal(
                "p-2",
                "r-2",
                type = ProposalType.TASK,
                name = "Позвонить в сервис",
                items = emptyList(),
                listKind = ListKind.TASKS
            )
        )
        val lists = FakeListRepository()
        val vm = ProposalViewModel(proposals, lists, inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.accept("p-2")
        advanceUntilIdle()

        val list = lists.lists().single()
        assertEquals(ListKind.TASKS, list.kind)
        assertEquals(ListSource.RECORDING, list.source)
        assertEquals("r-2", list.recordingId)
        assertEquals("Дела", list.name)
        assertEquals(ProposalDefaults.defaultListName(ListKind.TASKS), list.name)
        assertEquals(ProposalDefaults.TASKS_LIST_NAME, list.name)
        val items = lists.itemsOf(list.id)
        assertEquals(1, items.size)
        assertEquals("Позвонить в сервис", items.single().text)
        assertEquals(ListSource.RECORDING, items.single().source)
        assertEquals("r-2", items.single().recordingId)
        assertEquals(ProposalStatus.ACCEPTED, proposals.getById("p-2")!!.status)
    }

    @Test
    fun `reject переводит PENDING в REJECTED`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = InMemoryProposalRepository()
        proposals.add(proposal("p-1", "r-1"))
        val vm = ProposalViewModel(proposals, FakeListRepository(), inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.reject("p-1")
        advanceUntilIdle()

        assertEquals(ProposalStatus.REJECTED, proposals.getById("p-1")!!.status)
        assertNull(vm.state.value.error)
    }

    @Test
    fun `revert до подтверждения удаляет пункты и список и возвращает PENDING`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = InMemoryProposalRepository()
        proposals.add(proposal("p-1", "r-1", items = listOf("молоко", "хлеб")))
        val lists = FakeListRepository()
        val vm = ProposalViewModel(proposals, lists, inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.accept("p-1")
        advanceUntilIdle()
        val listId = lists.lists().single().id
        assertEquals(2, lists.itemsOf(listId).size)

        vm.revert("p-1")
        advanceUntilIdle()

        assertTrue(lists.itemsOf(listId).isEmpty())
        assertTrue(lists.lists().isEmpty())
        val reverted = proposals.getById("p-1")!!
        assertEquals(ProposalStatus.PENDING, reverted.status)
        assertNull(reverted.acceptedListId)
        assertTrue(reverted.acceptedItemIds.isEmpty())
        assertNull(vm.state.value.error)
    }

    @Test
    fun `revert после подтверждения записи даёт ACTION_FAILED и ничего не удаляет`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = InMemoryProposalRepository()
        proposals.add(proposal("p-1", "r-1", items = listOf("молоко", "хлеб")))
        val lists = FakeListRepository()
        val vm = ProposalViewModel(proposals, lists, inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.accept("p-1")
        advanceUntilIdle()
        val listId = lists.lists().single().id

        inbox.confirm("r-1")
        vm.revert("p-1")
        advanceUntilIdle()

        assertEquals(ProposalViewModel.UiError.ACTION_FAILED, vm.state.value.error)
        assertEquals(ProposalStatus.ACCEPTED, proposals.getById("p-1")!!.status)
        assertEquals(2, lists.itemsOf(listId).size)
        assertEquals(listId, lists.lists().single().id)
    }

    @Test
    fun `сбой репозитория при accept даёт SAVE_FAILED без частичного мусора`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = InMemoryProposalRepository()
        proposals.add(proposal("p-1", "r-1", items = listOf("молоко", "хлеб")))
        val lists = FakeListRepository().apply { failOnItemIndex = 1 }
        val vm = ProposalViewModel(proposals, lists, inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.accept("p-1")
        advanceUntilIdle()

        assertEquals(ProposalViewModel.UiError.SAVE_FAILED, vm.state.value.error)
        assertTrue(lists.lists().isEmpty())
        assertTrue(lists.allItems().isEmpty())
        assertEquals(ProposalStatus.PENDING, proposals.getById("p-1")!!.status)
    }

    @Test
    fun `accept не-PENDING предложения даёт ACTION_FAILED`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = InMemoryProposalRepository()
        proposals.add(proposal("p-1", "r-1", status = ProposalStatus.REJECTED))
        val vm = ProposalViewModel(proposals, FakeListRepository(), inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.accept("p-1")
        advanceUntilIdle()

        assertEquals(ProposalViewModel.UiError.ACTION_FAILED, vm.state.value.error)
        assertEquals(ProposalStatus.REJECTED, proposals.getById("p-1")!!.status)
    }

    @Test
    fun `revert не-ACCEPTED предложения даёт ACTION_FAILED`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = InMemoryProposalRepository()
        proposals.add(proposal("p-1", "r-1"))
        val vm = ProposalViewModel(proposals, FakeListRepository(), inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.revert("p-1")
        advanceUntilIdle()

        assertEquals(ProposalViewModel.UiError.ACTION_FAILED, vm.state.value.error)
        assertEquals(ProposalStatus.PENDING, proposals.getById("p-1")!!.status)
    }

    @Test
    fun `ошибка загрузки даёт LOAD_FAILED и позволяет повторить`() = runTest {
        val repository = FailingProposalRepository()
        val vm = ProposalViewModel(
            repository,
            FakeListRepository(),
            InMemoryInboxRepository(),
            RuleProposalGenerator(),
            this
        )
        advanceUntilIdle()
        assertEquals(ProposalViewModel.UiError.LOAD_FAILED, vm.state.value.error)

        repository.fail = false
        vm.retry()
        advanceUntilIdle()
        assertNull(vm.state.value.error)
    }

    @Test
    fun `ошибка сбрасывается при начале нового действия`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = InMemoryProposalRepository()
        proposals.add(proposal("p-1", "r-1", status = ProposalStatus.REJECTED))
        val vm = ProposalViewModel(proposals, FakeListRepository(), inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.accept("p-1")
        advanceUntilIdle()
        assertEquals(ProposalViewModel.UiError.ACTION_FAILED, vm.state.value.error)

        vm.reject("нет-предложения")
        assertNull(vm.state.value.error)
    }

    @Test
    fun `accept подтверждённой записи даёт ACTION_FAILED и ничего не создаёт`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб", confirmed = true))
        val proposals = InMemoryProposalRepository()
        proposals.add(proposal("p-1", "r-1"))
        val lists = FakeListRepository()
        val vm = ProposalViewModel(proposals, lists, inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.accept("p-1")
        advanceUntilIdle()

        assertEquals(ProposalViewModel.UiError.ACTION_FAILED, vm.state.value.error)
        assertTrue(lists.lists().isEmpty())
        assertTrue(lists.allItems().isEmpty())
        assertEquals(ProposalStatus.PENDING, proposals.getById("p-1")!!.status)
    }

    @Test
    fun `accept отсутствующей записи даёт ACTION_FAILED и ничего не создаёт`() = runTest {
        val proposals = InMemoryProposalRepository()
        proposals.add(proposal("p-1", "нет-записи"))
        val lists = FakeListRepository()
        val vm = ProposalViewModel(
            proposals, lists, InMemoryInboxRepository(), RuleProposalGenerator(), this
        )
        advanceUntilIdle()

        vm.accept("p-1")
        advanceUntilIdle()

        assertEquals(ProposalViewModel.UiError.ACTION_FAILED, vm.state.value.error)
        assertTrue(lists.lists().isEmpty())
        assertTrue(lists.allItems().isEmpty())
        assertEquals(ProposalStatus.PENDING, proposals.getById("p-1")!!.status)
    }

    @Test
    fun `сбой deleteItem в revert компенсируется — список и пункты на месте, Proposal ACCEPTED`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = InMemoryProposalRepository()
        proposals.add(proposal("p-1", "r-1", items = listOf("молоко", "хлеб")))
        val lists = FakeListRepository()
        val vm = ProposalViewModel(proposals, lists, inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.accept("p-1")
        advanceUntilIdle()
        val listId = lists.lists().single().id
        lists.failOnDeleteItemId = lists.itemsOf(listId).first().id

        vm.revert("p-1")
        advanceUntilIdle()

        assertEquals(ProposalViewModel.UiError.SAVE_FAILED, vm.state.value.error)
        assertEquals(ProposalStatus.ACCEPTED, proposals.getById("p-1")!!.status)
        assertEquals(1, lists.lists().size)
        assertEquals(2, lists.itemsOf(lists.lists().single().id).size)
        assertEquals(lists.lists().single().id, proposals.getById("p-1")!!.acceptedListId)
    }

    @Test
    fun `сбой deleteList в revert компенсируется — список и пункты на месте, Proposal ACCEPTED`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = InMemoryProposalRepository()
        proposals.add(proposal("p-1", "r-1", items = listOf("молоко", "хлеб")))
        val lists = FakeListRepository()
        val vm = ProposalViewModel(proposals, lists, inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.accept("p-1")
        advanceUntilIdle()
        lists.failOnDeleteList = true

        vm.revert("p-1")
        advanceUntilIdle()

        assertEquals(ProposalViewModel.UiError.SAVE_FAILED, vm.state.value.error)
        assertEquals(ProposalStatus.ACCEPTED, proposals.getById("p-1")!!.status)
        assertEquals(1, lists.lists().size)
        assertEquals(2, lists.itemsOf(lists.lists().single().id).size)
        assertEquals(lists.lists().single().id, proposals.getById("p-1")!!.acceptedListId)
    }

    @Test
    fun `сбой update в revert компенсируется — список и пункты на месте, Proposal ACCEPTED`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = FailingUpdateProposalRepository()
        proposals.add(proposal("p-1", "r-1", items = listOf("молоко", "хлеб")))
        val lists = FakeListRepository()
        val vm = ProposalViewModel(proposals, lists, inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.accept("p-1")
        advanceUntilIdle()
        proposals.failUpdate = true

        vm.revert("p-1")
        advanceUntilIdle()

        assertEquals(ProposalViewModel.UiError.SAVE_FAILED, vm.state.value.error)
        assertEquals(ProposalStatus.ACCEPTED, proposals.getById("p-1")!!.status)
        assertEquals(1, lists.lists().size)
        assertEquals(2, lists.itemsOf(lists.lists().single().id).size)
        assertEquals(lists.lists().single().id, proposals.getById("p-1")!!.acceptedListId)
    }

    @Test
    fun `отмена корутины во время accept откатывает созданное в NonCancellable`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = InMemoryProposalRepository()
        proposals.add(proposal("p-1", "r-1", items = listOf("молоко", "хлеб")))
        val lists = FakeListRepository().apply { cancelOnAddItemPosition = 1 }
        val vm = ProposalViewModel(proposals, lists, inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.accept("p-1")
        advanceUntilIdle()

        assertNull(vm.state.value.error)
        assertTrue(lists.lists().isEmpty())
        assertTrue(lists.allItems().isEmpty())
        assertEquals(ProposalStatus.PENDING, proposals.getById("p-1")!!.status)
    }

    @Test
    fun `отмена корутины во время revert компенсирует удалённое в NonCancellable`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = InMemoryProposalRepository()
        proposals.add(proposal("p-1", "r-1", items = listOf("молоко", "хлеб")))
        val lists = FakeListRepository()
        val vm = ProposalViewModel(proposals, lists, inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.accept("p-1")
        advanceUntilIdle()
        lists.cancelOnDeleteItemIndex = 1

        vm.revert("p-1")
        advanceUntilIdle()

        assertNull(vm.state.value.error)
        val reverted = proposals.getById("p-1")!!
        assertEquals(ProposalStatus.ACCEPTED, reverted.status)
        assertEquals(1, lists.lists().size)
        val restoredListId = lists.lists().single().id
        assertEquals(2, lists.itemsOf(restoredListId).size)
        assertEquals(restoredListId, reverted.acceptedListId)
    }

    @Test
    fun `сбой add на втором предложении откатывает добавленные и повторный suggest дополняет`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = FailingSecondAddProposalRepository().apply { failOnAddId = "g-2" }
        val vm = ProposalViewModel(proposals, FakeListRepository(), inbox, TwoProposalsGenerator(), this)
        advanceUntilIdle()

        vm.suggest("r-1")
        advanceUntilIdle()

        assertEquals(ProposalViewModel.UiError.SAVE_FAILED, vm.state.value.error)
        assertTrue(proposals.byRecording("r-1").isEmpty())

        vm.suggest("r-1")
        advanceUntilIdle()

        assertEquals(2, proposals.byRecording("r-1").size)
        assertNull(vm.state.value.error)
    }

    @Test
    fun `сбой update при revert с чужим ручным пунктом сохраняет его, список и согласует Proposal`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = FailingUpdateProposalRepository()
        proposals.add(proposal("p-1", "r-1", items = listOf("молоко", "хлеб")))
        val lists = FakeListRepository()
        val vm = ProposalViewModel(proposals, lists, inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.accept("p-1")
        advanceUntilIdle()
        val listId = lists.lists().single().id
        val manual = lists.addItem(listId, "Ручной пункт")!!
        proposals.failUpdate = true

        vm.revert("p-1")
        advanceUntilIdle()

        assertEquals(ProposalViewModel.UiError.SAVE_FAILED, vm.state.value.error)
        // Список не удалён и не пересоздан, чужой пункт уцелел.
        assertEquals(1, lists.lists().size)
        assertEquals(listId, lists.lists().single().id)
        assertTrue(lists.allItems().any { it.id == manual.id })
        assertEquals(3, lists.itemsOf(listId).size)

        // Свои пункты восстановлены (новые id), Proposal ACCEPTED, ссылки согласованы.
        val accepted = proposals.getById("p-1")!!
        assertEquals(ProposalStatus.ACCEPTED, accepted.status)
        assertEquals(listId, accepted.acceptedListId)
        assertEquals(2, accepted.acceptedItemIds.size)
        val recordingItems = lists.itemsOf(listId).filter { it.recordingId == "r-1" }
        assertEquals(recordingItems.map { it.id }.toSet(), accepted.acceptedItemIds.toSet())
    }

    @Test
    fun `suggest при частичном наборе добавляет только недостающее и повторно не дублирует`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = InMemoryProposalRepository()
        // Уже есть список с сигнатурой g-1 (LIST/Продукты/[молоко,хлеб]), но иным id.
        proposals.add(
            proposal(
                "p-exist", "r-1",
                type = ProposalType.LIST, name = "Продукты", items = listOf("молоко", "хлеб")
            )
        )
        val vm = ProposalViewModel(proposals, FakeListRepository(), inbox, TwoProposalsGenerator(), this)
        advanceUntilIdle()

        vm.suggest("r-1")
        advanceUntilIdle()

        val saved = proposals.byRecording("r-1")
        // Добавлено только недостающее TASK; LIST уже есть и не продублирован.
        assertEquals(2, saved.size)
        assertTrue(saved.any { it.type == ProposalType.TASK })
        assertEquals(1, saved.count { it.type == ProposalType.LIST && it.name == "Продукты" })

        vm.suggest("r-1")
        advanceUntilIdle()
        assertEquals(2, proposals.byRecording("r-1").size)
        assertEquals(2, vm.state.value.proposals.size)
    }

    @Test
    fun `suggest при несовпадающем наборе восполняет все недостающие без дублей`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = InMemoryProposalRepository()
        proposals.add(
            proposal("p-mismatch", "r-1", type = ProposalType.TASK, name = "Другое", items = emptyList())
        )
        val vm = ProposalViewModel(proposals, FakeListRepository(), inbox, TwoProposalsGenerator(), this)
        advanceUntilIdle()

        vm.suggest("r-1")
        advanceUntilIdle()

        val saved = proposals.byRecording("r-1")
        // Существующий не совпадает ни с одной сгенерированной сигнатурой → восполняются обе.
        assertEquals(3, saved.size)
        assertTrue(saved.any { it.type == ProposalType.LIST && it.name == "Продукты" && it.items == listOf("молоко", "хлеб") })
        assertTrue(saved.any { it.type == ProposalType.TASK && it.name == "Купить хлеб" })

        vm.suggest("r-1")
        advanceUntilIdle()
        assertEquals(3, proposals.byRecording("r-1").size)
        assertEquals(3, vm.state.value.proposals.size)
    }

    @Test
    fun `compensate при переиспользовании списка с чужим пунктом ставит позиции max+1 по порядку`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = FailingUpdateProposalRepository()
        proposals.add(proposal("p-1", "r-1", items = listOf("молоко", "хлеб")))
        val lists = FakeListRepository()
        val vm = ProposalViewModel(proposals, lists, inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.accept("p-1")
        advanceUntilIdle()
        val listId = lists.lists().single().id
        val manual = lists.addItem(listId, "Ручной пункт")!!
        proposals.failUpdate = true

        vm.revert("p-1")
        advanceUntilIdle()

        assertEquals(ProposalViewModel.UiError.SAVE_FAILED, vm.state.value.error)
        assertEquals(ProposalStatus.ACCEPTED, proposals.getById("p-1")!!.status)
        // Список переиспользован (не пересоздан), чужой пункт уцелел.
        assertEquals(1, lists.lists().size)
        assertEquals(listId, lists.lists().single().id)
        assertTrue(lists.allItems().any { it.id == manual.id })

        val items = lists.itemsOf(listId)
        assertEquals(3, items.size)
        // Позиции восстановленных = max(текущая)+1, +2 по порядку, без пересечений с чужим.
        assertEquals(3, items.map { it.position }.toSet().size)
        assertEquals(setOf(2), items.filter { it.id == manual.id }.map { it.position }.toSet())
        val restored = items.filter { it.recordingId == "r-1" }
        assertEquals(listOf("молоко", "хлеб"), restored.map { it.text })
        assertEquals(3, restored.minOf { it.position })
        assertEquals(4, restored.maxOf { it.position })

        val accepted = proposals.getById("p-1")!!
        assertEquals(accepted.acceptedItemIds.toSet(), restored.map { it.id }.toSet())
    }

    @Test
    fun `compensate при пересоздании списка восстанавливает пункты с позиций от 0`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = FailingUpdateProposalRepository()
        proposals.add(proposal("p-1", "r-1", items = listOf("молоко", "хлеб")))
        val lists = FakeListRepository()
        val vm = ProposalViewModel(proposals, lists, inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.accept("p-1")
        advanceUntilIdle()
        proposals.failUpdate = true

        vm.revert("p-1")
        advanceUntilIdle()

        assertEquals(ProposalViewModel.UiError.SAVE_FAILED, vm.state.value.error)
        assertEquals(ProposalStatus.ACCEPTED, proposals.getById("p-1")!!.status)
        // Пустой список удалён и пересоздан — только один список, пункты с позиций 0, 1.
        assertEquals(1, lists.lists().size)
        val newListId = lists.lists().single().id
        val restored = lists.itemsOf(newListId)
        assertEquals(listOf("молоко", "хлеб"), restored.map { it.text })
        assertEquals(listOf(0, 1), restored.map { it.position })
        val accepted = proposals.getById("p-1")!!
        assertEquals(newListId, accepted.acceptedListId)
        assertEquals(accepted.acceptedItemIds.toSet(), restored.map { it.id }.toSet())
    }

    @Test
    fun `повторный сбой deleteItem в compensate не создаёт дубль-сироту с recordingId`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = InMemoryProposalRepository()
        proposals.add(proposal("p-1", "r-1", items = listOf("молоко", "хлеб")))
        val lists = FakeListRepository()
        val vm = ProposalViewModel(proposals, lists, inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.accept("p-1")
        advanceUntilIdle()
        val listId = lists.lists().single().id
        val first = lists.itemsOf(listId).first { it.text == "молоко" }
        lists.failDeleteItemIds.add(first.id)

        vm.revert("p-1")
        advanceUntilIdle()

        assertEquals(ProposalViewModel.UiError.SAVE_FAILED, vm.state.value.error)
        assertEquals(ProposalStatus.ACCEPTED, proposals.getById("p-1")!!.status)
        // Уцелевший пункт не дублируется: в списке ровно один «молоко» и один восстановленный «хлеб».
        assertEquals(1, lists.lists().size)
        assertEquals(listId, lists.lists().single().id)
        assertEquals(2, lists.itemsOf(listId).size)
        assertEquals(1, lists.itemsOf(listId).count { it.text == "молоко" })
        assertEquals(1, lists.itemsOf(listId).count { it.text == "хлеб" })
        val own = lists.itemsOf(listId).filter { it.recordingId == "r-1" }
        assertEquals(2, own.size)
        val accepted = proposals.getById("p-1")!!
        assertEquals(accepted.acceptedItemIds.toSet(), own.map { it.id }.toSet())
    }

    @Test
    fun `compensate при переиспользовании списка с чужим пунктом упорядочивает уцелевший не первый пункт по proposal items`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = FailingUpdateProposalRepository()
        proposals.add(proposal("p-1", "r-1", items = listOf("молоко", "хлеб")))
        val lists = FakeListRepository()
        val vm = ProposalViewModel(proposals, lists, inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.accept("p-1")
        advanceUntilIdle()
        val listId = lists.lists().single().id
        val manual = lists.addItem(listId, "Ручной пункт")!!
        val bread = lists.itemsOf(listId).first { it.text == "хлеб" }
        lists.failDeleteItemIds.add(bread.id)

        vm.revert("p-1")
        advanceUntilIdle()

        assertEquals(ProposalViewModel.UiError.SAVE_FAILED, vm.state.value.error)
        val accepted = proposals.getById("p-1")!!
        assertEquals(ProposalStatus.ACCEPTED, accepted.status)
        assertEquals(1, lists.lists().size)
        assertEquals(listId, lists.lists().single().id)
        assertTrue(lists.allItems().any { it.id == manual.id })

        val items = lists.itemsOf(listId)
        val foreign = items.filter { it.id == manual.id }
        val own = items.filter { it.recordingId == "r-1" }
        assertEquals(listOf("молоко", "хлеб"), own.map { it.text })
        assertTrue(own.zipWithNext().all { (a, b) -> a.position < b.position })
        assertTrue(own.none { o -> foreign.any { f -> f.position == o.position } })
        assertEquals(manual.position + 1, own.first().position)
        assertEquals(manual.position + 2, own.last().position)
        assertEquals(own.map { it.id }, accepted.acceptedItemIds)
    }

    @Test
    fun `compensate при несовпадении recordingId у acceptedListId не создаёт новый список и не трогает чужой`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val lists = FakeListRepository()
        val foreignList = lists.addRecordingList("Чужой", ListKind.GROCERIES, "r-другой")
        val foreignItem = lists.addRecordingItem(foreignList.id, "Чужой пункт", "r-другой", 0)!!
        val proposals = FailingUpdateProposalRepository()
        proposals.add(
            proposal("p-1", "r-1", items = listOf("молоко", "хлеб"), status = ProposalStatus.ACCEPTED)
                .copy(acceptedListId = foreignList.id, acceptedItemIds = emptyList())
        )
        val vm = ProposalViewModel(proposals, lists, inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.revert("p-1")
        advanceUntilIdle()

        assertEquals(ProposalViewModel.UiError.SAVE_FAILED, vm.state.value.error)
        val accepted = proposals.getById("p-1")!!
        assertEquals(ProposalStatus.ACCEPTED, accepted.status)
        assertEquals(1, lists.lists().size)
        assertEquals(foreignList.id, lists.lists().single().id)
        val foreignItems = lists.itemsOf(foreignList.id)
        assertEquals(listOf(foreignItem.id), foreignItems.map { it.id })
        assertEquals("r-другой", foreignItems.single().recordingId)
        assertEquals(foreignList.id, accepted.acceptedListId)
    }

    @Test
    fun `revert при несовпадении recordingId у acceptedListId с непустыми acceptedItemIds не удаляет чужой пункт`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val lists = FakeListRepository()
        val foreignList = lists.addRecordingList("Чужой", ListKind.GROCERIES, "r-другой")
        val foreignItem = lists.addRecordingItem(foreignList.id, "Чужой пункт", "r-другой", 0)!!
        val proposals = InMemoryProposalRepository()
        proposals.add(
            proposal("p-1", "r-1", items = listOf("молоко", "хлеб"), status = ProposalStatus.ACCEPTED)
                .copy(acceptedListId = foreignList.id, acceptedItemIds = listOf(foreignItem.id))
        )
        val vm = ProposalViewModel(proposals, lists, inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.revert("p-1")
        advanceUntilIdle()

        assertEquals(ProposalViewModel.UiError.SAVE_FAILED, vm.state.value.error)
        val accepted = proposals.getById("p-1")!!
        assertEquals(ProposalStatus.ACCEPTED, accepted.status)
        assertEquals(1, lists.lists().size)
        assertEquals(foreignList.id, lists.lists().single().id)
        val foreignItems = lists.itemsOf(foreignList.id)
        assertEquals(listOf(foreignItem.id), foreignItems.map { it.id })
        assertEquals("r-другой", foreignItems.single().recordingId)
        assertEquals(foreignList.id, accepted.acceptedListId)
        assertEquals(listOf(foreignItem.id), accepted.acceptedItemIds)
    }

    @Test
    fun `сбой itemsOf в compensate не создаёт новый список`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-a", "Купить молоко, хлеб"))
        val proposals = InMemoryProposalRepository()
        proposals.add(proposal("p-a", "r-a", items = listOf("молоко", "хлеб")))
        val lists = FakeListRepository()
        val vm = ProposalViewModel(proposals, lists, inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()
        vm.accept("p-a")
        advanceUntilIdle()
        val oldList = lists.lists().single().id
        lists.failItemsOf = true
        vm.revert("p-a")
        advanceUntilIdle()

        assertEquals(ProposalViewModel.UiError.SAVE_FAILED, vm.state.value.error)
        assertEquals(ProposalStatus.ACCEPTED, proposals.getById("p-a")!!.status)
        assertEquals(1, lists.lists().size)
        assertEquals(oldList, lists.lists().single().id)
    }

    @Test
    fun `compensate не переставляет и не включает в acceptedItemIds свой пункт без текста в proposal items`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = FailingUpdateProposalRepository()
        proposals.add(proposal("p-1", "r-1", items = listOf("молоко", "хлеб")))
        val lists = FakeListRepository()
        val vm = ProposalViewModel(proposals, lists, inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()

        vm.accept("p-1")
        advanceUntilIdle()
        val listId = lists.lists().single().id
        val extra = lists.addRecordingItem(listId, "Лишний", "r-1", 5)!!
        val oldPosition = lists.itemsOf(listId).first { it.id == extra.id }.position
        proposals.failUpdate = true

        vm.revert("p-1")
        advanceUntilIdle()

        assertEquals(ProposalViewModel.UiError.SAVE_FAILED, vm.state.value.error)
        val accepted = proposals.getById("p-1")!!
        assertEquals(ProposalStatus.ACCEPTED, accepted.status)
        // Список не удалён и не пересоздан, уцелел с тем же id.
        assertEquals(1, lists.lists().size)
        assertEquals(listId, lists.lists().single().id)
        // Лишний пункт не дублируется (ровно один) и сохраняет прежнюю позицию.
        val items = lists.itemsOf(listId)
        assertEquals(1, items.count { it.id == extra.id })
        assertEquals(oldPosition, items.first { it.id == extra.id }.position)
        assertEquals(oldPosition, 5)
        // Лишний пункт не попал в acceptedItemIds.
        assertTrue(extra.id !in accepted.acceptedItemIds)
        // acceptedItemIds согласованы с восстановленными по proposal.items пунктами (идемпотентно).
        val restored = items.filter { it.id != extra.id && it.recordingId == "r-1" }
        assertEquals(listOf("молоко", "хлеб"), restored.map { it.text })
        assertEquals(restored.map { it.id }.toSet(), accepted.acceptedItemIds.toSet())
        assertEquals(3, items.size)
    }

    @Test
    fun `сбой deleteList в compensate восстанавливает пункты в существующем списке с позиций 0`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-b", "Купить молоко, хлеб"))
        val proposals = InMemoryProposalRepository()
        proposals.add(proposal("p-b", "r-b", items = listOf("молоко", "хлеб")))
        val lists = FakeListRepository()
        val vm = ProposalViewModel(proposals, lists, inbox, RuleProposalGenerator(), this)
        advanceUntilIdle()
        vm.accept("p-b")
        advanceUntilIdle()
        val oldList = lists.lists().single().id
        lists.failDeleteListAlways = true
        vm.revert("p-b")
        advanceUntilIdle()

        assertEquals(ProposalViewModel.UiError.SAVE_FAILED, vm.state.value.error)
        val accepted = proposals.getById("p-b")!!
        assertEquals(ProposalStatus.ACCEPTED, accepted.status)
        assertEquals(1, lists.lists().size)
        assertEquals(oldList, lists.lists().single().id)
        val restored = lists.itemsOf(oldList)
        assertEquals(listOf("молоко", "хлеб"), restored.map { it.text })
        assertEquals(listOf(0, 1), restored.map { it.position })
        assertEquals(oldList, accepted.acceptedListId)
        assertEquals(restored.map { it.id }, accepted.acceptedItemIds)
    }

    @Test
    fun `suggestMissing создаёт предложения для неподтверждённых без Proposal`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        inbox.add(recording("r-2", "Позвонить маме"))
        val proposals = InMemoryProposalRepository()
        val vm = ProposalViewModel(
            proposals,
            FakeListRepository(),
            inbox,
            RuleProposalGenerator(now = { 10L }, newId = { "p-${counter++}" }),
            this
        )
        advanceUntilIdle()

        vm.suggestMissing()
        advanceUntilIdle()

        assertEquals(1, proposals.byRecording("r-1").size)
        assertEquals(1, proposals.byRecording("r-2").size)
        assertEquals(ProposalStatus.PENDING, proposals.byRecording("r-1").single().status)
        assertEquals(ProposalStatus.PENDING, proposals.byRecording("r-2").single().status)
        assertNull(vm.state.value.error)
        assertEquals(2, vm.state.value.proposals.size)
    }

    @Test
    fun `suggestMissing пропускает подтверждённые записи`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб", confirmed = true))
        inbox.add(recording("r-2", "Позвонить маме"))
        val proposals = InMemoryProposalRepository()
        val vm = ProposalViewModel(
            proposals,
            FakeListRepository(),
            inbox,
            RuleProposalGenerator(now = { 10L }, newId = { "p-${counter++}" }),
            this
        )
        advanceUntilIdle()

        vm.suggestMissing()
        advanceUntilIdle()

        assertTrue(proposals.byRecording("r-1").isEmpty())
        assertEquals(1, proposals.byRecording("r-2").size)
    }

    @Test
    fun `suggestMissing пропускает записи с любыми существующими предложениями включая REJECTED`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        inbox.add(recording("r-2", "Позвонить маме"))
        inbox.add(recording("r-3", "Позвонить папе"))
        val proposals = InMemoryProposalRepository()
        proposals.add(proposal("p-1", "r-1", status = ProposalStatus.PENDING))
        proposals.add(proposal("p-2", "r-2", status = ProposalStatus.REJECTED))
        val vm = ProposalViewModel(
            proposals,
            FakeListRepository(),
            inbox,
            RuleProposalGenerator(now = { 10L }, newId = { "p-${counter++}" }),
            this
        )
        advanceUntilIdle()

        vm.suggestMissing()
        advanceUntilIdle()

        assertEquals(1, proposals.byRecording("r-1").size)
        assertEquals(1, proposals.byRecording("r-2").size)
        assertEquals(1, proposals.byRecording("r-3").size)
        assertEquals(ProposalStatus.REJECTED, proposals.byRecording("r-2").single().status)
    }

    @Test
    fun `повторный suggestMissing не дублирует предложения`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        val proposals = InMemoryProposalRepository()
        val vm = ProposalViewModel(
            proposals,
            FakeListRepository(),
            inbox,
            RuleProposalGenerator(now = { 10L }, newId = { "p-${counter++}" }),
            this
        )
        advanceUntilIdle()

        vm.suggestMissing()
        advanceUntilIdle()
        vm.suggestMissing()
        advanceUntilIdle()

        assertEquals(1, proposals.byRecording("r-1").size)
        assertEquals(1, vm.state.value.proposals.size)
    }

    @Test
    fun `сбой add в suggestMissing откатывает добавленное в этом вызове и даёт SAVE_FAILED`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        inbox.add(recording("r-2", "Позвонить маме"))
        val proposals = FailingSecondAddProposalRepository()
        proposals.failOnAddId = "p-1"
        val vm = ProposalViewModel(
            proposals,
            FakeListRepository(),
            inbox,
            RuleProposalGenerator(now = { 10L }, newId = { "p-${counter++}" }),
            this
        )
        advanceUntilIdle()

        vm.suggestMissing()
        advanceUntilIdle()

        assertEquals(ProposalViewModel.UiError.SAVE_FAILED, vm.state.value.error)
        assertTrue(proposals.all().isEmpty())
    }

    @Test
    fun `откат suggestMissing при сбое add не удаляет предсуществующий Proposal`() = runTest {
        val inbox = InMemoryInboxRepository()
        inbox.add(recording("r-1", "Купить молоко, хлеб"))
        inbox.add(recording("r-2", "Позвонить маме"))
        val proposals = FailingSecondAddProposalRepository()
        val existing = proposal("pre-0", "r-other", status = ProposalStatus.REJECTED)
        proposals.add(existing)
        proposals.failOnAddId = "p-1"
        val vm = ProposalViewModel(
            proposals,
            FakeListRepository(),
            inbox,
            RuleProposalGenerator(now = { 10L }, newId = { "p-${counter++}" }),
            this
        )
        advanceUntilIdle()

        vm.suggestMissing()
        advanceUntilIdle()

        assertEquals(ProposalViewModel.UiError.SAVE_FAILED, vm.state.value.error)
        assertEquals(listOf(existing), proposals.all())
        assertEquals(existing, proposals.getById("pre-0"))
    }

    @Test
    fun `пустой инбокс в suggestMissing не даёт ошибок и предложений`() = runTest {
        val inbox = InMemoryInboxRepository()
        val proposals = InMemoryProposalRepository()
        val vm = ProposalViewModel(
            proposals,
            FakeListRepository(),
            inbox,
            RuleProposalGenerator(now = { 10L }, newId = { "p-${counter++}" }),
            this
        )
        advanceUntilIdle()

        vm.suggestMissing()
        advanceUntilIdle()

        assertNull(vm.state.value.error)
        assertTrue(proposals.all().isEmpty())
        assertTrue(vm.state.value.proposals.isEmpty())
    }

    private var counter = 0
}

private class TwoProposalsGenerator : ProposalGenerator {
    override fun propose(recording: Recording): List<Proposal> = listOf(
        Proposal(
            id = "g-1",
            recordingId = recording.id,
            type = ProposalType.LIST,
            name = "Продукты",
            items = listOf("молоко", "хлеб"),
            listKind = ListKind.GROCERIES,
            createdAt = 1L
        ),
        Proposal(
            id = "g-2",
            recordingId = recording.id,
            type = ProposalType.TASK,
            name = "Купить хлеб",
            listKind = ListKind.TASKS,
            createdAt = 2L
        )
    )
}

private class FailingSecondAddProposalRepository : ProposalRepository {
    private val delegate = InMemoryProposalRepository()
    var failOnAddId: String? = null

    override suspend fun add(proposal: Proposal) {
        if (proposal.id == failOnAddId) {
            failOnAddId = null
            throw IllegalStateException("add failed")
        }
        delegate.add(proposal)
    }
    override suspend fun update(proposal: Proposal) = delegate.update(proposal)
    override suspend fun getById(id: String): Proposal? = delegate.getById(id)
    override suspend fun all(): List<Proposal> = delegate.all()
    override suspend fun byRecording(recordingId: String): List<Proposal> =
        delegate.byRecording(recordingId)
    override suspend fun delete(id: String) = delegate.delete(id)
}

private class FakeListRepository : ListRepository {
    private val listsStorage = mutableListOf<VoicePlanList>()
    private val itemsStorage = mutableListOf<ListItem>()
    var failOnItemIndex: Int = -1
    var failOnDeleteItemId: String? = null
    var failOnDeleteList: Boolean = false
    var cancelOnAddItemPosition: Int = -1
    var cancelOnDeleteItemIndex: Int = -1
    var failDeleteItemIds: MutableSet<String> = mutableSetOf()
    var failItemsOf: Boolean = false
    var failDeleteListAlways: Boolean = false
    private var deleteItemCallIndex: Int = 0

    override suspend fun addList(name: String, kind: ListKind): VoicePlanList {
        val list = VoicePlanList(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            kind = kind,
            source = ListSource.MANUAL,
            recordingId = null
        )
        listsStorage.add(list)
        return list
    }

    override suspend fun addItem(listId: String, text: String): ListItem? {
        if (listsStorage.none { it.id == listId }) return null
        val item = ListItem(
            id = UUID.randomUUID().toString(),
            listId = listId,
            parentId = null,
            text = text.trim(),
            state = ListItemState.OPEN,
            source = ListSource.MANUAL,
            position = itemsStorage.count { it.listId == listId },
            recordingId = null
        )
        itemsStorage.add(item)
        return item
    }

    override suspend fun addSubItem(parentItemId: String, text: String): ListItem? = null

    override suspend fun toggleItem(itemId: String) = Unit

    override suspend fun lists(): List<VoicePlanList> =
        listsStorage.sortedWith(compareBy({ it.name }, { it.id }))

    override suspend fun itemsOf(listId: String): List<ListItem> {
        if (failItemsOf) throw IllegalStateException("itemsOf failed")
        return itemsStorage.filter { it.listId == listId }.sortedWith(compareBy({ it.position }, { it.id }))
    }

    override suspend fun addRecordingList(
        name: String,
        kind: ListKind,
        recordingId: String
    ): VoicePlanList {
        yield()
        val list = VoicePlanList(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            kind = kind,
            source = ListSource.RECORDING,
            recordingId = recordingId
        )
        listsStorage.add(list)
        return list
    }

    override suspend fun addRecordingItem(
        listId: String,
        text: String,
        recordingId: String,
        position: Int
    ): ListItem? {
        yield()
        if (cancelOnAddItemPosition >= 0 && position == cancelOnAddItemPosition) {
            cancelOnAddItemPosition = -1
            currentCoroutineContext()[Job]?.cancel()
            throw CancellationException("cancelled in test")
        }
        if (listsStorage.none { it.id == listId }) return null
        if (failOnItemIndex >= 0 && position == failOnItemIndex) {
            throw IllegalStateException("item save failed")
        }
        val item = ListItem(
            id = UUID.randomUUID().toString(),
            listId = listId,
            parentId = null,
            text = text.trim(),
            state = ListItemState.OPEN,
            source = ListSource.RECORDING,
            position = position,
            recordingId = recordingId
        )
        itemsStorage.add(item)
        return item
    }

    override suspend fun getList(id: String): VoicePlanList? =
        listsStorage.firstOrNull { it.id == id }

    override suspend fun deleteList(id: String) {
        yield()
        if (failOnDeleteList) {
            failOnDeleteList = false
            throw IllegalStateException("deleteList failed")
        }
        if (failDeleteListAlways) {
            throw IllegalStateException("deleteList failed")
        }
        listsStorage.removeAll { it.id == id }
        itemsStorage.removeAll { it.listId == id }
    }

    override suspend fun deleteItem(id: String) {
        val callIndex = deleteItemCallIndex++
        if (callIndex == cancelOnDeleteItemIndex) {
            cancelOnDeleteItemIndex = -1
            currentCoroutineContext()[Job]?.cancel()
            throw CancellationException("cancelled in test")
        }
        yield()
        if (id == failOnDeleteItemId) {
            failOnDeleteItemId = null
            throw IllegalStateException("deleteItem failed")
        }
        if (id in failDeleteItemIds) {
            throw IllegalStateException("deleteItem failed")
        }
        itemsStorage.removeAll { it.id == id }
    }

    fun allItems(): List<ListItem> = itemsStorage.toList()

    override suspend fun updateItemPosition(itemId: String, position: Int) {
        val index = itemsStorage.indexOfFirst { it.id == itemId }
        if (index != -1) {
            itemsStorage[index] = itemsStorage[index].copy(position = position)
        }
    }
}

private class DelayedInboxRepository(
    private val delegate: InMemoryInboxRepository
) : InboxRepository {
    override suspend fun add(recording: Recording) = delegate.add(recording)
    override suspend fun all(): List<Recording> = delegate.all()
    override suspend fun getById(id: String): Recording? {
        delay(50)
        return delegate.getById(id)
    }
    override suspend fun confirm(id: String) = delegate.confirm(id)
    override suspend fun delete(id: String) = delegate.delete(id)
}

private class FailingUpdateProposalRepository : ProposalRepository {
    private val delegate = InMemoryProposalRepository()
    var failUpdate = false

    override suspend fun add(proposal: Proposal) = delegate.add(proposal)
    override suspend fun update(proposal: Proposal) {
        if (failUpdate) {
            failUpdate = false
            throw IllegalStateException("update failed")
        }
        delegate.update(proposal)
    }
    override suspend fun getById(id: String): Proposal? = delegate.getById(id)
    override suspend fun all(): List<Proposal> = delegate.all()
    override suspend fun byRecording(recordingId: String): List<Proposal> =
        delegate.byRecording(recordingId)
    override suspend fun delete(id: String) = delegate.delete(id)
}

private class FailingProposalRepository : ProposalRepository {
    var fail = true

    override suspend fun add(proposal: Proposal) = Unit
    override suspend fun update(proposal: Proposal) = Unit
    override suspend fun getById(id: String): Proposal? = null

    override suspend fun all(): List<Proposal> {
        if (fail) throw IllegalStateException("db down")
        return emptyList()
    }

    override suspend fun byRecording(recordingId: String): List<Proposal> = emptyList()
    override suspend fun delete(id: String) = Unit
}