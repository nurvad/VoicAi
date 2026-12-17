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
            try {
                suggestMutex.withLock {
                    val recording = inboxRepository.getById(recordingId)
                    if (recording == null) {
                        setError(UiError.ACTION_FAILED)
                        return@launch
                    }
                    val existing = proposalRepository.byRecording(recordingId)
                    // Контентное дополнение: добавляем только предложения, которых ещё нет
                    // в наборе (нет предложения с тем же type && name && items).
                    val existingKeys = existing.map { Triple(it.type, it.name, it.items) }.toSet()
                    val missing = generator.propose(recording)
                        .filter { p -> Triple(p.type, p.name, p.items) !in existingKeys }
                    if (missing.isNotEmpty()) {
                        val addedIds = mutableListOf<String>()
                        try {
                            missing.forEach { proposalRepository.add(it); addedIds.add(it.id) }
                        } catch (e: Exception) {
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
                            throw e
                        }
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
                    proposal.acceptedItemIds.forEach { listRepository.deleteItem(it) }
                    val listId = proposal.acceptedListId
                    if (listId != null) {
                        val list = listRepository.getList(listId)
                        if (
                            list != null &&
                            list.recordingId == proposal.recordingId &&
                            listRepository.itemsOf(listId).isEmpty()
                        ) {
                            listRepository.deleteList(listId)
                        }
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
     * Чужие (MANUAL/инородные) пункты в acceptedListId сохраняются: если в списке после удаления
     * своих пунктов остались чужие — список не удаляется и не пересоздаётся, а переиспользуется
     * (свои пункты добавляются обратно в этот же список, acceptedListId остаётся его id).
     * Восстановленные пункты при переиспользовании получают позиции max(текущая позиция)+1, +2, …
     * по порядку proposal.items; список удаляется и создаётся заново только если он после удаления
     * своих пунктов пуст или отсутствует — тогда позиции с 0.
     * Если deleteItem своего пункта снова не удалил его (пункт уцелел), копия текста не добавляется:
     * присутствие своих пунктов проверяется по списку (recordingId/текст), дубля-сироты с recordingId
     * не возникает.
     * При сбое getList/itemsOf/deleteList новый список не создаётся — ошибка пробрасывается наружу,
     * revert завершается SAVE_FAILED, Proposal остаётся ACCEPTED (состояние максимально консистентно).
     * Ограничение: восстановленные пункты получают новые id и состояние OPEN (DONE-отметки теряются) —
     * осознанное ограничение до появления транзакционного API.
     */
    private suspend fun compensate(proposal: Proposal) {
        proposal.acceptedItemIds.forEach { id ->
            try {
                listRepository.deleteItem(id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
        var targetList: VoicePlanList? = null
        var basePosition = 0
        var survivingOwn: List<ListItem> = emptyList()
        val existingListId = proposal.acceptedListId
        if (existingListId != null) {
            val existing = listRepository.getList(existingListId)
            if (existing != null && existing.recordingId == proposal.recordingId) {
                val remaining = listRepository.itemsOf(existingListId)
                if (remaining.isNotEmpty()) {
                    // Остались чужие/уцелевшие пункты — переиспользуем существующий список.
                    targetList = existing
                    basePosition = (remaining.maxOfOrNull { it.position } ?: -1) + 1
                    survivingOwn = remaining.filter { it.recordingId == proposal.recordingId }
                } else {
                    // Список остался пустым — удаляем и пересоздаём ниже.
                    listRepository.deleteList(existingListId)
                }
            }
        }
        // При сбое getList/itemsOf/deleteList выше исключение пробрасывается — новый список не создаётся.
        val target = targetList ?: listRepository.addRecordingList(
            proposal.name,
            proposal.listKind,
            proposal.recordingId
        )
        val texts = when (proposal.type) {
            ProposalType.LIST -> proposal.items
            ProposalType.TASK -> listOf(proposal.name)
        }
        // Пропускаем тексты, которые уже остались в списке как свои (recordingId совпадает) — без дублей.
        val unmatchedSurviving = survivingOwn.toMutableList()
        val textsToAdd = texts.filter { text ->
            val matchIndex = unmatchedSurviving.indexOfFirst { it.text == text.trim() }
            if (matchIndex >= 0) {
                unmatchedSurviving.removeAt(matchIndex)
                false
            } else {
                true
            }
        }
        val itemIds = survivingOwn.map { it.id }.toMutableList()
        textsToAdd.forEachIndexed { index, text ->
            val item = listRepository.addRecordingItem(
                target.id,
                text,
                proposal.recordingId,
                basePosition + index
            ) ?: throw IllegalStateException("item not created")
            itemIds.add(item.id)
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