package com.voiceplan.app.inbox

import com.voiceplan.app.data.ListRepository
import com.voiceplan.app.data.ReminderRepository
import com.voiceplan.app.domain.ListItem
import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.VoicePlanList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/*
 * Состояние экрана деталей записи: списки этой записи и связанные напоминания.
 * Сбой reminderRepository не валит списки: напоминания остаются пустыми,
 * ошибка не ставится (напоминания — вторичная информация для деталей).
 * При сбое перечитывания уже показанной записи прежние lists/itemsByList
 * сохраняются, ставится LOAD_FAILED; при первичном сбое (данных ещё нет)
 * списки пустые и LOAD_FAILED. Устаревшие завершения корутин отбрасываются
 * по поколению (generation) и фактическому recordingId состояния.
 */
class RecordDetailViewModel(
    private val listRepository: ListRepository,
    private val reminderRepository: ReminderRepository,
    private val scope: CoroutineScope
) {
    enum class UiError {
        LOAD_FAILED,
        ACTION_FAILED
    }

    data class UiState(
        val recordingId: String? = null,
        val lists: List<VoicePlanList> = emptyList(),
        val itemsByList: Map<String, List<ListItem>> = emptyMap(),
        val error: UiError? = null,
        val reminders: List<Reminder> = emptyList()
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state
    private var generation: Long = 0L

    fun load(recordingId: String) {
        val gen = ++generation
        _state.update { current ->
            if (current.recordingId == recordingId) current else UiState(recordingId = recordingId)
        }
        scope.launch {
            try {
                val loaded = loadState(recordingId)
                _state.update { current ->
                    if (gen != generation || current.recordingId != recordingId) current
                    else loaded
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val reminders = loadReminders(recordingId)
                _state.update { current ->
                    if (gen != generation || current.recordingId != recordingId) current
                    else current.copy(error = UiError.LOAD_FAILED, reminders = reminders)
                }
            }
        }
    }

    fun toggleItem(itemId: String) {
        val recordingId = _state.value.recordingId ?: return
        val gen = generation
        scope.launch {
            var actionFailed = false
            try {
                listRepository.toggleItem(itemId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                actionFailed = true
                _state.update { current ->
                    if (gen != generation || current.recordingId != recordingId) current
                    else current.copy(error = UiError.ACTION_FAILED)
                }
            }
            try {
                val refreshed = loadState(recordingId)
                _state.update { current ->
                    when {
                        gen != generation || current.recordingId != recordingId -> current
                        actionFailed || current.error == UiError.ACTION_FAILED ->
                            refreshed.copy(error = UiError.ACTION_FAILED)
                        else -> refreshed
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val reminders = loadReminders(recordingId)
                _state.update { current ->
                    if (gen != generation || current.recordingId != recordingId) current
                    else current.copy(error = UiError.LOAD_FAILED, reminders = reminders)
                }
            }
        }
    }

    fun retry() {
        val recordingId = _state.value.recordingId ?: return
        load(recordingId)
    }

    private suspend fun loadState(recordingId: String): UiState {
        val lists = listRepository.lists().filter { it.recordingId == recordingId }
        val itemsByList = lists.associate { list -> list.id to listRepository.itemsOf(list.id) }
        return UiState(
            recordingId = recordingId,
            lists = lists,
            itemsByList = itemsByList,
            error = null,
            reminders = loadReminders(recordingId)
        )
    }

    private suspend fun loadReminders(recordingId: String): List<Reminder> = try {
        reminderRepository.all().filter { it.recordingId == recordingId }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        emptyList()
    }
}