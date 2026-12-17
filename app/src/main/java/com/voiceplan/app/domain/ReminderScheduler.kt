package com.voiceplan.app.domain

/*
 * Шов под будущий AlarmManager. В этой задаче системный AlarmManager
 * не используется (без разрешений), реальный планировщик будет реализован
 * этим интерфейсом позже; сейчас в графе приложения стоит NoopAlarmScheduler,
 * а в тестах — InMemoryAlarmScheduler.
 */
interface AlarmScheduler {
    fun schedule(reminder: Reminder)
    fun cancel(id: String)
    fun reschedule(reminder: Reminder)
}