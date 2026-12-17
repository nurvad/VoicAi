package com.voiceplan.app.domain

// No-op, дефолт в графе приложения до подключения AlarmManager.
class NoopAlarmScheduler : AlarmScheduler {
    override fun schedule(reminder: Reminder) = Unit
    override fun cancel(id: String) = Unit
    override fun reschedule(reminder: Reminder) = Unit
}