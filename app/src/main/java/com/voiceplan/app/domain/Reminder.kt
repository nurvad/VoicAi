package com.voiceplan.app.domain

enum class ReminderMethod {
    CRITICAL,
    ROUTINE
}

enum class ReminderState {
    SUGGESTED,
    SET,
    FIRED,
    DONE,
    CANCELLED
}

data class Reminder(
    val id: String,
    val recordingId: String? = null,
    val text: String,
    // Момент срабатывания в миллисекундах epoch, уже с учётом часового пояса timeZone.
    val dueAtMillisZoned: Long,
    val timeZone: String,
    val method: ReminderMethod = ReminderMethod.ROUTINE,
    val state: ReminderState = ReminderState.SUGGESTED,
    val createdAt: Long,
    val updatedAt: Long,
    val journal: List<ReminderJournalEvent> = emptyList()
)