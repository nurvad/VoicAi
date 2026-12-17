package com.voiceplan.app.alarms

import com.voiceplan.app.data.ReminderRepository
import com.voiceplan.app.domain.AlarmScheduler
import com.voiceplan.app.domain.ReminderState

/*
 * Пересоздание поставленных напоминаний из Room: читает все напоминания и ставит
 * обратно те, что в состоянии SET. FIRED сознательно не переставляется — оно уже
 * сработало, повторный будильник снова побеспокоил бы пользователя.
 */
class ReminderResumer(
    private val repository: ReminderRepository,
    private val scheduler: AlarmScheduler
) {
    suspend fun resume(): Int {
        val toSchedule = repository.all().filter { it.state == ReminderState.SET }
        toSchedule.forEach { runCatching { scheduler.schedule(it) } }
        return toSchedule.size
    }
}