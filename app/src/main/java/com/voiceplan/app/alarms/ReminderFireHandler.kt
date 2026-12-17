package com.voiceplan.app.alarms

import com.voiceplan.app.data.ReminderRepository
import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.ReminderJournal
import com.voiceplan.app.domain.ReminderRules
import kotlinx.coroutines.CancellationException

/*
 * Обработка срабатывания будильника: переход SET → FIRED, запись в журнал
 * (fired + discrepancy при отклонении от dueAt > 60 c) и показ уведомления.
 * Нет перехода/нет записи — не шумит и ничего не меняет.
 * Повторно для FIRED/DONE/CANCELLED не срабатывает. Используется и для
 * просроченных SET, которые догоняет ReminderResumer после запуска приложения.
 */
class ReminderFireHandler(
    private val repository: ReminderRepository,
    private val notifier: (Reminder) -> Unit,
    private val now: () -> Long = System::currentTimeMillis
) {
    suspend fun fire(reminderId: String?): Boolean {
        val id = reminderId ?: return false
        val reminder = repository.getById(id) ?: return false
        val nextState = ReminderRules.apply(reminder.state, ReminderRules.Transition.FIRED)
            ?: return false
        val firedAt = now()
        val updated = reminder.copy(
            state = nextState,
            journal = reminder.journal + ReminderJournal.onFired(reminder.dueAtMillisZoned, firedAt),
            updatedAt = firedAt
        )
        try {
            repository.update(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return false
        }
        notifier(updated)
        return true
    }
}