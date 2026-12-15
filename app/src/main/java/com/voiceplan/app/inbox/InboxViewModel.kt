package com.voiceplan.app.inbox

import com.voiceplan.app.data.InMemoryInboxRepository
import com.voiceplan.app.data.InboxRepository
import com.voiceplan.app.domain.LabelingRules
import com.voiceplan.app.domain.Recording
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.UUID

class InboxViewModel(
    private val repository: InboxRepository = InMemoryInboxRepository()
) {
    data class UiState(
        val input: String = "",
        val records: List<Recording> = emptyList()
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    fun onInputChange(value: String) {
        _state.value = _state.value.copy(input = value)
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
        repository.add(recording)
        _state.value = _state.value.copy(
            input = "",
            records = repository.all()
        )
    }
}
