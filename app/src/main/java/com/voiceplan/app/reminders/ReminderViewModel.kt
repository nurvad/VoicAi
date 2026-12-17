package com.voiceplan.app.reminders

import com.voiceplan.app.data.ReminderRepository
import com.voiceplan.app.domain.AlarmScheduler
import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.ReminderMethod
import com.voiceplan.app.domain.ReminderRules
import com.voiceplan.app.domain.ReminderState
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ReminderViewModel(
    private val repository: ReminderRepository,
    private val scope: CoroutineScope,
    private val scheduler: AlarmScheduler
) {
    enum class UiError {
        SAVE_FAILED,
        LOAD_FAILED,
        ACTION_FAILED
    }

    enum class ValidationError {
        PAST_DUE
    }

    data class UiState(
        val reminders: List<Reminder> = emptyList(),
        val error: UiError? = null,
        val validationError: ValidationError? = null
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        load()
    }

    fun retry() {
        load()
    }

    fun create(
        text: String,
        dueAtMillisZoned: Long,
        timeZone: String,
        method: ReminderMethod
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val now = System.currentTimeMillis()
        if (ReminderRules.pastDenial(dueAtMillisZoned, now) != null) {
            _state.update { it.copy(validationError = ValidationError.PAST_DUE) }
            return
        }
        clearActionError()
        val state = ReminderRules.apply(ReminderState.SUGGESTED, ReminderRules.Transition.SCHEDULE)
            ?: return
        val reminder = Reminder(
            id = UUID.randomUUID().toString(),
            recordingId = null,
            text = trimmed,
            dueAtMillisZoned = dueAtMillisZoned,
            timeZone = timeZone,
            method = method,
            state = state,
            createdAt = now,
            updatedAt = now
        )
        scope.launch {
            try {
                repository.add(reminder)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = UiError.SAVE_FAILED) }
                return@launch
            }
            scheduler.schedule(reminder)
            _state.update { it.copy(validationError = null, error = null) }
            reload()
        }
    }

    fun complete(id: String) {
        runAction(id, ReminderRules.Transition.COMPLETE)
    }

    fun cancel(id: String) {
        runAction(id, ReminderRules.Transition.CANCEL)
    }

    private fun runAction(id: String, transition: ReminderRules.Transition) {
        clearActionError()
        scope.launch {
            try {
                val current = repository.getById(id) ?: return@launch
                val nextState = ReminderRules.apply(current.state, transition) ?: return@launch
                val updated = current.copy(
                    state = nextState,
                    updatedAt = System.currentTimeMillis()
                )
                repository.update(updated)
                scheduler.cancel(id)
                _state.update {
                    it.copy(reminders = it.reminders.map { r -> if (r.id == id) updated else r })
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = UiError.ACTION_FAILED) }
                return@launch
            }
            reload()
        }
    }

    private fun clearActionError() {
        _state.update { if (it.error == UiError.ACTION_FAILED) it.copy(error = null) else it }
    }

    private fun load() {
        scope.launch {
            try {
                val all = repository.all()
                _state.update { it.copy(reminders = all, error = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = UiError.LOAD_FAILED) }
            }
        }
    }

    private suspend fun reload() {
        try {
            val all = repository.all()
            _state.update { it.copy(reminders = all) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(error = UiError.LOAD_FAILED) }
        }
    }
}