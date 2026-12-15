package com.voiceplan.app.inbox

import com.voiceplan.app.data.InboxRepository
import com.voiceplan.app.domain.LabelingRules
import com.voiceplan.app.domain.NoOpenLinksCounter
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.RecordingLifecycle
import com.voiceplan.app.domain.RecordingLinkCounter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

class InboxViewModel(
    private val repository: InboxRepository,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val linkCounter: RecordingLinkCounter = NoOpenLinksCounter()
) {
    enum class UiError {
        SAVE_FAILED,
        LOAD_FAILED
    }

    data class UiState(
        val input: String = "",
        val records: List<Recording> = emptyList(),
        val error: UiError? = null,
        val selectedConfirmId: String? = null,
        val selectedOpenLinks: Int = 0
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        load()
    }

    fun onInputChange(value: String) {
        _state.update { it.copy(input = value, error = null) }
    }

    fun retry() {
        load()
    }

    private fun load() {
        scope.launch {
            try {
                val records = repository.all()
                _state.update { it.copy(records = records, error = null) }
            } catch (e: Exception) {
                _state.update { it.copy(error = UiError.LOAD_FAILED) }
            }
        }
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
                _state.update { it.copy(input = "", error = null) }
                val records = repository.all()
                _state.update { it.copy(records = records) }
            } catch (e: Exception) {
                _state.update { it.copy(error = UiError.SAVE_FAILED) }
            }
        }
    }

    fun requestConfirm(id: String) {
        scope.launch {
            val openLinks = linkCounter.openLinks(id)
            _state.update { it.copy(selectedConfirmId = id, selectedOpenLinks = openLinks) }
        }
    }

    fun dismissConfirm() {
        _state.update { it.copy(selectedConfirmId = null, selectedOpenLinks = 0) }
    }

    fun confirm(id: String) {
        scope.launch {
            val openLinks = linkCounter.openLinks(id)
            val blockReason = RecordingLifecycle.confirmBlockReason(openLinks)
            if (blockReason != null) {
                _state.update { it.copy(selectedOpenLinks = openLinks) }
                return@launch
            }
            try {
                repository.confirm(id)
                _state.update { it.copy(selectedConfirmId = null, selectedOpenLinks = 0) }
                val records = repository.all()
                _state.update { it.copy(records = records) }
            } catch (e: Exception) {
                _state.update { it.copy(error = UiError.SAVE_FAILED) }
            }
        }
    }

    fun delete(id: String) {
        val recording = _state.value.records.firstOrNull { it.id == id } ?: return
        scope.launch {
            val openLinks = linkCounter.openLinks(id)
            val blockReason = RecordingLifecycle.deleteBlockReason(recording, openLinks)
            if (blockReason != null) {
                _state.update { it.copy(selectedOpenLinks = openLinks) }
                return@launch
            }
            try {
                repository.delete(id)
                _state.update { it.copy(selectedConfirmId = null, selectedOpenLinks = 0) }
                val records = repository.all()
                _state.update { it.copy(records = records) }
            } catch (e: Exception) {
                _state.update { it.copy(error = UiError.SAVE_FAILED) }
            }
        }
    }
}
