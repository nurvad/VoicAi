package com.voiceplan.app.reminders

import com.voiceplan.app.alarms.ReminderFireHandler
import com.voiceplan.app.alarms.ReminderResumer
import com.voiceplan.app.data.ReminderRepository
import com.voiceplan.app.domain.AlarmScheduler
import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.ReminderJournal
import com.voiceplan.app.domain.ReminderMethod
import com.voiceplan.app.domain.ReminderRules
import com.voiceplan.app.domain.ReminderState
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ReminderViewModel(
    private val repository: ReminderRepository,
    private val scope: CoroutineScope,
    private val scheduler: AlarmScheduler,
    private val now: () -> Long = System::currentTimeMillis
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
        val validationError: ValidationError? = null,
        val createdCount: Int = 0,
        val editedCount: Int = 0
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state
    private val resumer = ReminderResumer(
        repository,
        scheduler,
        ReminderFireHandler(repository, {}),
        now
    )

    init {
        load()
    }

    fun retry() {
        load()
    }

    /*
     * Перечитать список напоминаний из ReminderRepository при входе на вкладку
     * (напр. после авто-напоминания #27-E, созданного из инбокса). Будильники не
     * пересоздаются: ReminderResumer.resume() не вызывается. Ошибки как в load()
     * (успех снимает LOAD_FAILED, сбой даёт LOAD_FAILED). При первом входе
     * получится двойное чтение: init { load() } + LaunchedEffect(Unit) refresh().
     */
    fun refresh() {
        load()
    }

    fun resume() {
        scope.launch {
            try {
                resumer.resume()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = UiError.ACTION_FAILED) }
            }
            reload()
        }
    }

    fun create(
        text: String,
        dueAtMillisZoned: Long,
        timeZone: String,
        method: ReminderMethod
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        clearErrors()
        val currentTime = now()
        if (ReminderRules.pastDenial(dueAtMillisZoned, currentTime) != null) {
            _state.update { it.copy(validationError = ValidationError.PAST_DUE) }
            return
        }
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
            createdAt = currentTime,
            updatedAt = currentTime,
            journal = listOf(ReminderJournal.scheduled(currentTime))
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
            try {
                scheduler.schedule(reminder)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                rollbackAdd(reminder.id)
                _state.update { it.copy(error = UiError.SAVE_FAILED) }
                return@launch
            }
            _state.update {
                it.copy(
                    validationError = null,
                    error = null,
                    createdCount = it.createdCount + 1
                )
            }
            reload()
        }
    }

    fun complete(id: String) {
        runAction(id, ReminderRules.Transition.COMPLETE)
    }

    fun cancel(id: String) {
        runAction(id, ReminderRules.Transition.CANCEL)
    }

    /*
     * Редактирование и перенос срока: допустимо только для SET/FIRED.
     * Новое состояние — SET (перевооружение, без ReminderRules-перехода):
     * перенос срока равен новой постановке, в журнал добавляется scheduled.
     * cancel → repository.update → scheduler.schedule; сбой schedule после
     * успешного update даёт SAVE_FAILED, при этом БД уже содержит новое
     * состояние (согласовано с cancel: будильника нет, напоминание остаётся SET).
     */
    fun edit(
        id: String,
        text: String,
        dueAtMillisZoned: Long,
        timeZone: String,
        method: ReminderMethod
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        clearErrors()
        scope.launch {
            val current = try {
                repository.getById(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = UiError.ACTION_FAILED) }
                return@launch
            }
            if (current == null ||
                (current.state != ReminderState.SET && current.state != ReminderState.FIRED)
            ) {
                _state.update { it.copy(error = UiError.ACTION_FAILED) }
                return@launch
            }
            val currentTime = now()
            if (ReminderRules.pastDenial(dueAtMillisZoned, currentTime) != null) {
                _state.update { it.copy(validationError = ValidationError.PAST_DUE) }
                return@launch
            }
            val updated = current.copy(
                text = trimmed,
                dueAtMillisZoned = dueAtMillisZoned,
                timeZone = timeZone,
                method = method,
                state = ReminderState.SET,
                updatedAt = currentTime,
                journal = current.journal + ReminderJournal.scheduled(currentTime)
            )
            try {
                scheduler.cancel(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = UiError.ACTION_FAILED) }
                return@launch
            }
            try {
                repository.update(updated)
            } catch (e: CancellationException) {
                withContext(NonCancellable) { rescheduleQuietly(current) }
                throw e
            } catch (e: Exception) {
                withContext(NonCancellable) { rescheduleQuietly(current) }
                _state.update { it.copy(error = UiError.SAVE_FAILED) }
                return@launch
            }
            try {
                scheduler.schedule(updated)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = UiError.SAVE_FAILED) }
                return@launch
            }
            _state.update {
                it.copy(
                    reminders = it.reminders.map { r -> if (r.id == id) updated else r },
                    error = null,
                    validationError = null,
                    editedCount = it.editedCount + 1
                )
            }
            reload()
        }
    }

    private fun runAction(id: String, transition: ReminderRules.Transition) {
        clearErrors()
        scope.launch {
            val (current, updated) = try {
                val found = repository.getById(id)
                if (found == null) {
                    _state.update { it.copy(error = UiError.ACTION_FAILED) }
                    return@launch
                }
                val nextState = ReminderRules.apply(found.state, transition)
                if (nextState == null) {
                    _state.update { it.copy(error = UiError.ACTION_FAILED) }
                    return@launch
                }
                found to found.copy(state = nextState, updatedAt = now())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = UiError.ACTION_FAILED) }
                return@launch
            }
            try {
                scheduler.cancel(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = UiError.ACTION_FAILED) }
                return@launch
            }
            // Будильник снят, но персист ещё не менялся. Если update падает, возвращаем
            // будильник на место (best-effort), чтобы не оставалось тихого рассогласования
            // БД/state со снятым будильником.
            try {
                repository.update(updated)
            } catch (e: CancellationException) {
                withContext(NonCancellable) { rescheduleQuietly(current) }
                throw e
            } catch (e: Exception) {
                withContext(NonCancellable) { rescheduleQuietly(current) }
                _state.update { it.copy(error = UiError.SAVE_FAILED) }
                return@launch
            }
            _state.update {
                it.copy(reminders = it.reminders.map { r -> if (r.id == id) updated else r })
            }
            reload()
        }
    }

    private suspend fun rescheduleQuietly(reminder: Reminder) {
        try {
            scheduler.schedule(reminder)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    private suspend fun rollbackAdd(id: String) {
        try {
            repository.delete(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
        }
    }

    private fun clearErrors() {
        _state.update { it.copy(error = null, validationError = null) }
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
            _state.update {
                if (it.error == UiError.ACTION_FAILED) it else it.copy(error = UiError.LOAD_FAILED)
            }
        }
    }
}