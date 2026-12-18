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

    fun load(recordingId: String) {
        scope.launch {
            try {
                _state.value = loadState(recordingId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = UiState(
                    recordingId = recordingId,
                    lists = emptyList(),
                    itemsByList = emptyMap(),
                    error = UiError.LOAD_FAILED,
                    reminders = loadReminders(recordingId)
                )
            }
        }
    }

    fun toggleItem(itemId: String) {
        val recordingId = _state.value.recordingId ?: return
        scope.launch {
            try {
                listRepository.toggleItem(itemId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = UiError.ACTION_FAILED) }
            }
            try {
                val refreshed = loadState(recordingId)
                _state.value = if (_state.value.error == UiError.ACTION_FAILED) {
                    refreshed.copy(error = UiError.ACTION_FAILED)
                } else {
                    refreshed
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        lists = emptyList(),
                        itemsByList = emptyMap(),
                        error = UiError.LOAD_FAILED,
                        reminders = loadReminders(recordingId)
                    )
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