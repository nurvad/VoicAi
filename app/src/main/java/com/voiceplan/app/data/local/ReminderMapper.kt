package com.voiceplan.app.data.local

import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.ReminderJournal
import com.voiceplan.app.domain.ReminderMethod
import com.voiceplan.app.domain.ReminderState

// Разбор enum из строк БД не бросает исключений и не теряет текст/остальные поля.
private fun parseReminderMethod(value: String): ReminderMethod =
    ReminderMethod.entries.firstOrNull { it.name == value } ?: ReminderMethod.ROUTINE

private fun parseReminderState(value: String): ReminderState =
    ReminderState.entries.firstOrNull { it.name == value } ?: ReminderState.SUGGESTED

/*
 * Явные правила fallback для неизвестных значений enum:
 * - ReminderMethod → ROUTINE (неизвестный метод не делает напоминание критичным);
 * - ReminderState → SUGGESTED (неизвестное состояние не выдаёт напоминание за поставленное/сработавшее).
 */
fun Reminder.toEntity(): ReminderEntity = ReminderEntity(
    id = id,
    recordingId = recordingId,
    text = text,
    dueAt = dueAtMillisZoned,
    timeZone = timeZone,
    method = method.name,
    state = state.name,
    createdAt = createdAt,
    updatedAt = updatedAt,
    journal = ReminderJournal.encode(journal)
)

fun ReminderEntity.toDomain(): Reminder = Reminder(
    id = id,
    recordingId = recordingId,
    text = text,
    dueAtMillisZoned = dueAt,
    timeZone = timeZone,
    method = parseReminderMethod(method),
    state = parseReminderState(state),
    createdAt = createdAt,
    updatedAt = updatedAt,
    journal = ReminderJournal.parse(journal)
)