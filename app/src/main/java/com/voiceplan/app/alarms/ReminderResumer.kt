package com.voiceplan.app.alarms

import com.voiceplan.app.data.ReminderRepository
import com.voiceplan.app.domain.AlarmScheduler
import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.ReminderState

/*
 * Пересоздание поставленных напоминаний из Room: читает все напоминания и ставит
 * обратно те, что в состоянии SET и ещё в будущем. FIRED сознательно не
 * переставляется — оно уже сработало, повторный будильник снова побеспокоил бы
 * пользователя. Просроченные SET (dueAt <= now) не ставятся в прошлое, а
 * считаются сработавшими: переход через fireHandler (SET → FIRED, журнал
 * fired/discrepancy, уведомление) — «не терять» после выключения/недоставки BOOT.
 *
 * Ограничение устройств MIUI: при выключенном автозапуске приложения система не
 * доставляет BOOT_COMPLETED и не стартует процесс; обойти это без пользователя
 * нельзя (нужно включить автозапуск/запустить приложение вручную). В таком
 * случае догон просроченных выполняет обычный запуск приложения (VoicePlanApp).
 */
class ReminderResumer(
    private val repository: ReminderRepository,
    private val scheduler: AlarmScheduler,
    private val fireHandler: ReminderFireHandler? = null,
    private val now: () -> Long = System::currentTimeMillis
) {
    suspend fun resume(): Int {
        val set = repository.all().filter { it.state == ReminderState.SET }
        var scheduledCount = 0
        val currentTime = now()
        for (reminder in set) {
            if (reminder.dueAtMillisZoned <= currentTime) {
                runCatching { fireHandler?.fire(reminder.id) }
            } else {
                runCatching { scheduler.schedule(reminder) }
                scheduledCount++
            }
        }
        return scheduledCount
    }
}