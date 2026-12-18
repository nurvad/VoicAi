package com.voiceplan.app.inbox

import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.ReminderState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/*
 * Чистые хелперы меты «будильник» (без Android и русских строк).
 * reminderFor показывает только SET/FIRED/DONE; CANCELLED (и SUGGESTED) не
 * отображаются. Если напоминаний несколько — самое раннее по dueAtMillisZoned
 * среди не-CANCELLED. Только CANCELLED → null.
 * Удаление записи не удаляет связанные напоминания (отдельная логика не
 * реализуется).
 */

fun reminderFor(reminders: List<Reminder>, recordingId: String): Reminder? {
    val visible = reminders.filter {
        it.recordingId == recordingId &&
            (it.state == ReminderState.SET ||
                it.state == ReminderState.FIRED ||
                it.state == ReminderState.DONE)
    }
    if (visible.isEmpty()) return null
    return visible.minByOrNull { it.dueAtMillisZoned } ?: visible.first()
}

sealed class ReminderTimeLabel {
    data class Today(val time: String) : ReminderTimeLabel()
    data class Tomorrow(val time: String) : ReminderTimeLabel()
    data class Date(val date: String, val time: String) : ReminderTimeLabel()
}

private val REMINDER_TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm")
private val REMINDER_DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM")

fun formatReminderTime(dueMillis: Long, nowMillis: Long, zone: ZoneId): ReminderTimeLabel {
    val due = Instant.ofEpochMilli(dueMillis).atZone(zone)
    val nowDate = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    val time = due.format(REMINDER_TIME_FORMAT)
    return when (due.toLocalDate()) {
        nowDate -> ReminderTimeLabel.Today(time)
        nowDate.plusDays(1) -> ReminderTimeLabel.Tomorrow(time)
        else -> ReminderTimeLabel.Date(due.format(REMINDER_DATE_FORMAT), time)
    }
}

fun reminderZone(timeZone: String): ZoneId = try {
    ZoneId.of(timeZone)
} catch (e: Exception) {
    ZoneId.systemDefault()
}