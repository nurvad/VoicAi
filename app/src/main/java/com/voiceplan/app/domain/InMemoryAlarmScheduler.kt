package com.voiceplan.app.domain

// Фейк для тестов: фиксирует, какие напоминания поставлены/сняты.
class InMemoryAlarmScheduler : AlarmScheduler {
    private val scheduled = mutableSetOf<String>()

    val scheduledIds: Set<String> get() = scheduled
    var lastSchedule: Reminder? = null
        private set

    override fun schedule(reminder: Reminder) {
        scheduled.add(reminder.id)
        lastSchedule = reminder
    }

    override fun cancel(id: String) {
        scheduled.remove(id)
    }

    override fun reschedule(reminder: Reminder) {
        scheduled.add(reminder.id)
        lastSchedule = reminder
    }
}