package com.voiceplan.app.inbox

import com.voiceplan.app.data.InboxRepository
import com.voiceplan.app.data.ListRepository
import com.voiceplan.app.data.ProposalRepository
import com.voiceplan.app.domain.ListItem
import com.voiceplan.app.domain.ListKind
import com.voiceplan.app.domain.Proposal
import com.voiceplan.app.domain.ProposalDefaults
import com.voiceplan.app.domain.ProposalGenerator
import com.voiceplan.app.domain.ProposalStatus
import com.voiceplan.app.domain.ProposalType
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.VoicePlanList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class ProposalViewModel(
    private val proposalRepository: ProposalRepository,
    private val listRepository: ListRepository,
    private val inboxRepository: InboxRepository,
    private val generator: ProposalGenerator,
    private val scope: CoroutineScope
) {
    enum class UiError {
        SAVE_FAILED,
        LOAD_FAILED,
        ACTION_FAILED
    }

    data class UiState(
        val proposals: List<Proposal> = emptyList(),
        val error: UiError? = null
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    private val suggestMutex = Mutex()

    init {
        load()
    }

    fun retry() {
        load()
    }

    /**
     * Генерирует и сохраняет предложения по записи с контентным top-up: добавляются только
     * Proposal, сигнатура (type, name, items) которых отсутствует в existing. Учитываются
     * предложения любых статусов, включая REJECTED: отклонённое предложение повторным suggest
     * не возвращается — осознанно.
     * Откат при сбое add — best-effort: удаляются только добавленные в этом вызове предложения
     * в NonCancellable, ошибки delete глушатся, поэтому при частичном сбое возможен остаток.
     */
    fun suggest(recordingId: String) {
        clearError()
        scope.launch {
            val addedIds = mutableListOf<String>()
            try {
                suggestMutex.withLock {
                    val recording = inboxRepository.getById(recordingId)
                    if (recording == null) {
                        setError(UiError.ACTION_FAILED)
                        return@launch
                    }
                    try {
                        topUp(recording, addedIds)
                    } catch (e: Exception) {
                        rollbackAdded(addedIds)
                        throw e
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setError(UiError.SAVE_FAILED)
                return@launch
            }
            reload()
        }
    }

    /**
     * Разбор всех неподтверждённых записей без единого Proposal любого статуса
     * (аналог кнопки «Разобрать сейчас»). Под suggestMutex читает inboxRepository.all(),
     * отбирает !confirmed && byRecording(id).isEmpty(), для каждой записи выполняет
     * контентный top-up. При сбое любого add откатывает все добавленные в этом вызове
     * Proposal в NonCancellable (best-effort), затем reload() и SAVE_FAILED.
     * Пустой список — успех без ошибки; двойной тап безопасен (Mutex).
     */
    fun suggestMissing() {
        clearError()
        scope.launch {
            val addedIds = mutableListOf<String>()
            try {
                suggestMutex.withLock {
                    val targets = inboxRepository.all()
                        .filter { !it.confirmed }
                        .filter { proposalRepository.byRecording(it.id).isEmpty() }
                    try {
                        targets.forEach { recording -> topUp(recording, addedIds) }
                    } catch (e: Exception) {
                        rollbackAdded(addedIds)
                        throw e
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                reload()
                setError(UiError.SAVE_FAILED)
                return@launch
            }
            reload()
        }
    }

    private suspend fun topUp(recording: Recording, addedIds: MutableList<String>) {
        val existing = proposalRepository.byRecording(recording.id)
        // Контентное дополнение: добавляем только предложения, которых ещё нет
        // в наборе (нет предложения с тем же type && name && items).
        val existingKeys = existing.map { Triple(it.type, it.name, it.items) }.toSet()
        val missing = generator.propose(recording)
            .filter { p -> Triple(p.type, p.name, p.items) !in existingKeys }
        missing.forEach { proposalRepository.add(it); addedIds.add(it.id) }
    }

    private suspend fun rollbackAdded(addedIds: List<String>) {
        withContext(NonCancellable) {
            addedIds.forEach { id ->
                try {
                    proposalRepository.delete(id)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                }
            }
        }
    }

    fun accept(proposalId: String) {
        clearError()
        scope.launch {
            var listId: String? = null
            val addedItemIds = mutableListOf<String>()
            try {
                val proposal = proposalRepository.getById(proposalId)
                if (proposal == null || proposal.status != ProposalStatus.PENDING) {
                    setError(UiError.ACTION_FAILED)
                    return@launch
                }
                val recording = inboxRepository.getById(proposal.recordingId)
                if (recording == null || recording.confirmed) {
                    setError(UiError.ACTION_FAILED)
                    return@launch
                }
                try {
                    val list = when (proposal.type) {
                        ProposalType.LIST -> listRepository.addRecordingList(
                            proposal.name,
                            proposal.listKind,
                            proposal.recordingId
                        )
                        ProposalType.TASK -> listRepository.addRecordingList(
                            ProposalDefaults.defaultListName(ListKind.TASKS),
                            ListKind.TASKS,
                            proposal.recordingId
                        )
                    }
                    listId = list.id
                    val texts = when (proposal.type) {
                        ProposalType.LIST -> proposal.items
                        ProposalType.TASK -> listOf(proposal.name)
                    }
                    texts.forEachIndexed { index, text ->
                        val item = listRepository.addRecordingItem(
                            list.id,
                            text,
                            proposal.recordingId,
                            index
                        ) ?: throw IllegalStateException("item not created")
                        addedItemIds.add(item.id)
                    }
                } catch (e: Exception) {
                    withContext(NonCancellable) { rollback(addedItemIds, listId) }
                    throw e
                }
                val accepted = proposal.copy(
                    status = ProposalStatus.ACCEPTED,
                    acceptedListId = listId,
                    acceptedItemIds = addedItemIds.toList()
                )
                try {
                    proposalRepository.update(accepted)
                } catch (e: Exception) {
                    withContext(NonCancellable) { rollback(addedItemIds, listId) }
                    throw e
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setError(UiError.SAVE_FAILED)
                return@launch
            }
            reload()
        }
    }

    fun reject(proposalId: String) {
        clearError()
        scope.launch {
            try {
                val proposal = proposalRepository.getById(proposalId)
                if (proposal == null || proposal.status != ProposalStatus.PENDING) {
                    setError(UiError.ACTION_FAILED)
                    return@launch
                }
                proposalRepository.update(proposal.copy(status = ProposalStatus.REJECTED))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setError(UiError.SAVE_FAILED)
                return@launch
            }
            reload()
        }
    }

    /**
     * Откатывает принятое предложение в PENDING до подтверждения записи.
     * Порядок проверок: confirmed (recording) и status == ACCEPTED → несовпадение recordingId
     * у acceptedListId. Несовпадение recordingId проверяется ДО удаления acceptedItemIds:
     * при несовпадении ни один пункт не удаляется, чужой список не изменяется и не удаляется,
     * новый список не создаётся; revert завершается SAVE_FAILED сам, без вызова compensate,
     * Proposal остаётся ACCEPTED (acceptedListId/acceptedItemIds не сбрасываются).
     */
    fun revert(proposalId: String) {
        clearError()
        scope.launch {
            try {
                val proposal = proposalRepository.getById(proposalId)
                if (proposal == null || proposal.status != ProposalStatus.ACCEPTED) {
                    setError(UiError.ACTION_FAILED)
                    return@launch
                }
                val recording = inboxRepository.getById(proposal.recordingId)
                if (recording == null || recording.confirmed) {
                    setError(UiError.ACTION_FAILED)
                    return@launch
                }
                try {
                    val listId = proposal.acceptedListId
                    val list = if (listId != null) listRepository.getList(listId) else null
                    if (list != null && list.recordingId != proposal.recordingId) {
                        setError(UiError.SAVE_FAILED)
                        return@launch
                    }
                    proposal.acceptedItemIds.forEach { listRepository.deleteItem(it) }
                    if (
                        list != null &&
                        list.recordingId == proposal.recordingId &&
                        listRepository.itemsOf(listId!!).isEmpty()
                    ) {
                        listRepository.deleteList(listId)
                    }
                    proposalRepository.update(
                        proposal.copy(
                            status = ProposalStatus.PENDING,
                            acceptedListId = null,
                            acceptedItemIds = emptyList()
                        )
                    )
                } catch (e: CancellationException) {
                    withContext(NonCancellable) { compensate(proposal) }
                    throw e
                } catch (e: Exception) {
                    withContext(NonCancellable) { compensate(proposal) }
                    setError(UiError.SAVE_FAILED)
                    return@launch
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setError(UiError.SAVE_FAILED)
                return@launch
            }
            reload()
        }
    }

    /**
     * Компенсирует сбой revert: удаляет только пункты, отмеченные в acceptedItemIds, затем
     * восстанавливает список и пункты предложения и возвращает Proposal в ACCEPTED.
     * Чужие (MANUAL/инородные) пункты в acceptedListId сохраняются: если список существует и
     * принадлежит той же записи (recordingId), он не удаляется и переиспользуется
     * (acceptedListId остаётся его id). Новый список создаётся только если прежний уже удалён
     * или отсутствует.
     * Свои пункты (уцелевшие + восстановленные) идут строго в порядке proposal.items
     * (для TASK — listOf(proposal.name)): уцелевшие переставляются через updateItemPosition,
     * восстановленные добавляются с позициями basePosition+index; acceptedItemIds — в том же
     * порядке. basePosition = max(позиция чужих пунктов)+1 при переиспользовании списка с чужими
     * пунктами (0, если чужих нет), с 0 — для пустого/пересозданного списка. Коллизий с позициями
     * чужих пунктов нет.
     * Если deleteItem своего пункта снова не удалил его (пункт уцелел), копия текста не добавляется:
     * присутствие своих пунктов проверяется по списку (recordingId/текст), дубля-сироты с recordingId
     * не возникает.
     * Защитная проверка несовпадения recordingId у acceptedListId стоит первой — ДО удаления
     * каких-либо acceptedItemIds (и выполняется в несовпадающем виде и в compensate, где
     * достижима при сбое посреди revert): в этом случае ни один пункт не удаляется, чужой список
     * не изменяется и не удаляется, новый список не создаётся — compensate бросает исключение,
     * revert завершается SAVE_FAILED, Proposal остаётся ACCEPTED.
     * Если deleteList в revert упал, список не удалён, а свои пункты уже удалены — compensate
     * переиспользует существующий список как целевой и восстанавливает свои пункты с позиций 0.. по
     * порядку proposal.items, обновляет Proposal (acceptedListId/acceptedItemIds); новый список не
     * создаётся. Если восстановить не удалось — revert завершается SAVE_FAILED, Proposal ACCEPTED.
     * При сбое getList/itemsOf откат не доводится до конца: исключение пробрасывается наружу,
     * revert завершается SAVE_FAILED, Proposal остаётся ACCEPTED, acceptedItemIds могут ссылаться
     * на удалённые пункты — осознанное ограничение до появления транзакционного API.
     * Уцелевший свой пункт (recordingId == proposal.recordingId), не сматченный ни с одним
     * элементом proposal.items, не переставляется (сохраняет прежнюю позицию), не дублируется и не
     * попадает в acceptedItemIds; из-за него список не удаляется и не пересоздаётся.
     * Ограничение: восстановленные пункты получают новые id и состояние OPEN (DONE-отметки теряются).
     */
    private suspend fun compensate(proposal: Proposal) {
        val existingListId = proposal.acceptedListId
        val existing = if (existingListId != null) listRepository.getList(existingListId) else null
        if (existing != null && existing.recordingId != proposal.recordingId) {
            throw IllegalStateException("acceptedListId belongs to another recording")
        }
        proposal.acceptedItemIds.forEach { id ->
            try {
                listRepository.deleteItem(id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
        val texts = when (proposal.type) {
            ProposalType.LIST -> proposal.items
            ProposalType.TASK -> listOf(proposal.name)
        }
        var targetList: VoicePlanList? = null
        var basePosition = 0
        var survivingOwn: List<ListItem> = emptyList()
        if (existing != null) {
            val remaining = listRepository.itemsOf(existingListId!!)
            val foreign = remaining.filter { it.recordingId != proposal.recordingId }
            survivingOwn = remaining.filter { it.recordingId == proposal.recordingId }
            targetList = existing
            basePosition = (foreign.maxOfOrNull { it.position } ?: -1) + 1
        }
        val target = targetList ?: listRepository.addRecordingList(
            proposal.name,
            proposal.listKind,
            proposal.recordingId
        )
        val unmatchedSurviving = survivingOwn.toMutableList()
        val itemIds = mutableListOf<String>()
        texts.forEachIndexed { index, text ->
            val position = basePosition + index
            val matchIndex = unmatchedSurviving.indexOfFirst { it.text == text.trim() }
            if (matchIndex >= 0) {
                val survivor = unmatchedSurviving.removeAt(matchIndex)
                listRepository.updateItemPosition(survivor.id, position)
                itemIds.add(survivor.id)
            } else {
                val item = listRepository.addRecordingItem(
                    target.id,
                    text,
                    proposal.recordingId,
                    position
                ) ?: throw IllegalStateException("item not created")
                itemIds.add(item.id)
            }
        }
        proposalRepository.update(
            proposal.copy(
                status = ProposalStatus.ACCEPTED,
                acceptedListId = target.id,
                acceptedItemIds = itemIds.toList()
            )
        )
    }

    private suspend fun rollback(itemIds: List<String>, listId: String?) {
        itemIds.forEach { id ->
            try {
                listRepository.deleteItem(id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
        if (listId != null) {
            try {
                listRepository.deleteList(listId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    private fun load() {
        scope.launch {
            try {
                val proposals = proposalRepository.all()
                _state.update { it.copy(proposals = proposals, error = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setError(UiError.LOAD_FAILED)
            }
        }
    }

    private suspend fun reload() {
        try {
            val proposals = proposalRepository.all()
            _state.update { it.copy(proposals = proposals, error = null) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            setError(UiError.LOAD_FAILED)
        }
    }

    private fun clearError() {
        _state.update { it.copy(error = null) }
    }

    private fun setError(error: UiError) {
        _state.update { it.copy(error = error) }
    }
}