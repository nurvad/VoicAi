package com.voiceplan.app.inbox

import com.voiceplan.app.data.InboxRepository
import com.voiceplan.app.data.ReminderRepository
import com.voiceplan.app.domain.LabelingRules
import com.voiceplan.app.domain.NoOpenLinksCounter
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.RecordingLifecycle
import com.voiceplan.app.domain.RecordingLinkCounter
import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.Retention
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

class InboxViewModel(
    private val repository: InboxRepository,
    private val scope: CoroutineScope,
    private val linkCounter: RecordingLinkCounter = NoOpenLinksCounter(),
    private val onRecorded: (Recording) -> Unit = {},
    private val reminderRepository: ReminderRepository? = null
) {
    enum class UiError {
        SAVE_FAILED,
        LOAD_FAILED,
        ACTION_FAILED
    }

    data class UiState(
        val input: String = "",
        val records: List<Recording> = emptyList(),
        val error: UiError? = null,
        val selectedConfirmId: String? = null,
        val selectedOpenLinks: Int = 0,
        val filter: InboxFilter = InboxFilter.ALL,
        val detailId: String? = null,
        val reminders: List<Reminder> = emptyList()
    ) {
        val visibleRecords: List<Recording>
            get() = filterRecords(records, filter)
    }

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state
    private val labelMutex = Mutex()

    init {
        load()
    }

    fun onInputChange(value: String) {
        _state.update {
            it.copy(
                input = value,
                error = if (it.error == UiError.SAVE_FAILED) null else it.error
            )
        }
    }

    fun retry() {
        load()
    }

    fun setFilter(filter: InboxFilter) {
        _state.update { it.copy(filter = filter) }
    }

    fun openDetail(id: String) {
        if (_state.value.records.none { it.id == id }) return
        _state.update { it.copy(detailId = id) }
    }

    fun closeDetail() {
        _state.update { it.copy(detailId = null) }
    }

    /*
     * Ручная смена типа метки свайпом по чипу: меняется только label.type
     * по кругу ThoughtType.entries; confidence и source не пересчитываются,
     * LabelSource не вводится, текст/confirmed/retention не трогаются.
     * Серия свайпов берёт актуальную метку через getById под labelMutex:
     * критическая секция (чтение → вычисление → updateLabel → локальное
     * обновление/ошибка) выполняется последовательно, шаги не теряются.
     */
    fun cycleLabel(recordId: String, forward: Boolean) {
        scope.launch {
            labelMutex.withLock {
                val recording = try {
                    repository.getById(recordId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _state.update { it.copy(error = UiError.ACTION_FAILED) }
                    reloadRecords()
                    return@withLock
                }
                if (recording == null) {
                    reloadRecords()
                    return@withLock
                }
                val newLabel = recording.label.copy(
                    type = nextThoughtType(recording.label.type, forward)
                )
                try {
                    repository.updateLabel(recordId, newLabel)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _state.update { it.copy(error = UiError.ACTION_FAILED) }
                    reloadRecords()
                    return@withLock
                }
                _state.update {
                    it.copy(
                        records = it.records.map { r ->
                            if (r.id == recordId) r.copy(label = newLabel) else r
                        },
                        error = null
                    )
                }
                reloadRecords()
            }
        }
    }

    private fun load() {
        scope.launch {
            try {
                val records = repository.all()
                _state.update { it.copy(records = records, error = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = UiError.LOAD_FAILED) }
            }
            loadReminders()
        }
    }

    private suspend fun loadReminders() {
        val repo = reminderRepository ?: return
        val reminders = try {
            repo.all()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
        _state.update { it.copy(reminders = reminders) }
    }

    fun capture() {
        val text = _state.value.input.trim()
        if (text.isEmpty()) return
        val label = LabelingRules.classify(text)
        val recording = Recording(
            id = UUID.randomUUID().toString(),
            text = text,
            label = label,
            createdAt = System.currentTimeMillis()
        )
        scope.launch {
            try {
                repository.add(recording)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = UiError.SAVE_FAILED) }
                return@launch
            }
            try {
                onRecorded(recording)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
            _state.update { it.copy(input = "", error = null) }
            reloadRecords()
        }
    }

    fun requestConfirm(id: String) {
        scope.launch {
            val openLinks = try {
                linkCounter.openLinks(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = UiError.ACTION_FAILED) }
                return@launch
            }
            _state.update {
                it.copy(selectedConfirmId = id, selectedOpenLinks = openLinks, error = null)
            }
        }
    }

    fun dismissConfirm() {
        _state.update { it.copy(selectedConfirmId = null, selectedOpenLinks = 0) }
    }

    fun confirm(id: String) {
        scope.launch {
            try {
                val recording = repository.getById(id) ?: run {
                    _state.update { it.copy(selectedConfirmId = null, selectedOpenLinks = 0) }
                    return@launch
                }
                val openLinks = linkCounter.openLinks(id)
                val blockReason = RecordingLifecycle.confirmBlockReason(openLinks)
                if (blockReason != null) {
                    _state.update { it.copy(selectedOpenLinks = openLinks) }
                    return@launch
                }
                repository.confirm(id)
                _state.update {
                    it.copy(
                        records = it.records.map { r ->
                            if (r.id == id) r.copy(confirmed = true, retention = Retention.RETAINED) else r
                        },
                        selectedConfirmId = null,
                        selectedOpenLinks = 0,
                        error = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = UiError.ACTION_FAILED) }
                return@launch
            }
            reloadRecords()
        }
    }

    fun delete(id: String) {
        scope.launch {
            try {
                val recording = repository.getById(id) ?: run {
                    _state.update { it.copy(selectedConfirmId = null, selectedOpenLinks = 0) }
                    return@launch
                }
                val openLinks = linkCounter.openLinks(id)
                val blockReason = RecordingLifecycle.deleteBlockReason(recording, openLinks)
                if (blockReason != null) {
                    _state.update { it.copy(selectedOpenLinks = openLinks) }
                    return@launch
                }
                repository.delete(id)
                _state.update {
                    it.copy(
                        records = it.records.filterNot { r -> r.id == id },
                        selectedConfirmId = null,
                        selectedOpenLinks = 0,
                        error = null,
                        detailId = if (it.detailId == id) null else it.detailId
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = UiError.ACTION_FAILED) }
                return@launch
            }
            reloadRecords()
        }
    }

    private suspend fun reloadRecords() {
        try {
            val records = repository.all()
            _state.update { it.copy(records = records) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(error = UiError.LOAD_FAILED) }
        }
        loadReminders()
    }
}