package com.voiceplan.app.weekly

import com.voiceplan.app.data.InboxRepository
import com.voiceplan.app.data.ListRepository
import com.voiceplan.app.data.ReminderRepository
import com.voiceplan.app.domain.WeekRange
import com.voiceplan.app.domain.WeeklyMetrics
import com.voiceplan.app.domain.WeeklyMetricsCalculator
import java.time.ZoneId
import java.util.TimeZone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class WeeklyViewModel(
    private val inboxRepository: InboxRepository,
    private val listRepository: ListRepository,
    private val reminderRepository: ReminderRepository,
    private val scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = { TimeZone.getDefault().toZoneId() }
) {
    enum class UiError {
        LOAD_FAILED
    }

    data class UiState(
        val metrics: WeeklyMetrics? = null,
        val weekRange: WeekRange? = null,
        val error: UiError? = null
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    fun refresh() {
        scope.launch {
            try {
                val recordings = inboxRepository.all()
                val listItems = listRepository.lists().flatMap { listRepository.itemsOf(it.id) }
                val reminders = reminderRepository.all()
                val nowMillis = now()
                val metrics = WeeklyMetricsCalculator.compute(
                    recordings,
                    listItems,
                    reminders,
                    nowMillis
                )
                val range = WeeklyMetricsCalculator.weekRange(nowMillis, zone())
                _state.update { it.copy(metrics = metrics, weekRange = range, error = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = UiError.LOAD_FAILED) }
            }
        }
    }

    fun retry() {
        refresh()
    }
}