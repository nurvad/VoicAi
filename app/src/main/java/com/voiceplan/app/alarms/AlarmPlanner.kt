package com.voiceplan.app.alarms

import com.voiceplan.app.domain.ReminderMethod

enum class AlarmMode {
    ALARM_CLOCK,
    EXACT,
    INEXACT
}

/*
 * Чистая JVM-логика выбора режима системного будильника.
 * Критичные — всегда setAlarmClock (будит из Doze, не требует разрешения).
 * Рутинные — точный, если точность разрешена (API 31+ и canScheduleExactAlarms)
 * или API ниже 31; иначе упрощённый (экономящий заряд) fallback.
 */
object AlarmPlanner {
    fun modeFor(method: ReminderMethod, sdkInt: Int, canScheduleExactAlarms: Boolean): AlarmMode =
        when (method) {
            ReminderMethod.CRITICAL -> AlarmMode.ALARM_CLOCK
            ReminderMethod.ROUTINE ->
                if (sdkInt >= 31 && !canScheduleExactAlarms) AlarmMode.INEXACT else AlarmMode.EXACT
        }
}