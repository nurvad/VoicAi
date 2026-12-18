package com.voiceplan.app.alarms

import com.voiceplan.app.data.ReminderRepository
import com.voiceplan.app.domain.AlarmScheduler
import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.ReminderJournal
import com.voiceplan.app.domain.ReminderMethod
import com.voiceplan.app.domain.ReminderRules
import com.voiceplan.app.domain.ReminderState
import com.voiceplan.app.domain.ReminderTextParser
import com.voiceplan.app.domain.Recording
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/*
 * Автосоздание критичного напоминания по времени из текста записи (#27-E).
 * Идемпотентно по recordingId: если у записи уже есть любое напоминание
 * (включая CANCELLED/DONE), новое не создаётся. При сбое schedule созданное
 * напоминание удаляется best-effort (компенсация).
 * Удаление записи не удаляет связанные напоминания (отдельная логика не
 * реализуется). Вкладка «Напоминания» покажет созданное напоминание после
 * перезапуска/действия (известное ограничение), т.к. ReminderViewModel
 * загружает список при создании.
 */
class ReminderAutoScheduler(
    private val reminderRepository: ReminderRepository,
    private val scheduler: AlarmScheduler,
    private val now: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
    private val newId: () -> String = { UUID.randomUUID().toString() }
) {
    suspend fun onRecorded(recording: Recording): Reminder? {
        val currentTime = now()
        val zoneId = zone()
        val existing = try {
            reminderRepository.all()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return null
        }
        if (existing.any { it.recordingId == recording.id }) return null
        val due = ReminderTextParser.parseDue(recording.text, currentTime, zoneId) ?: return null
        val state = ReminderRules.apply(ReminderState.SUGGESTED, ReminderRules.Transition.SCHEDULE)
            ?: return null
        val reminder = Reminder(
            id = newId(),
            recordingId = recording.id,
            text = recording.text.trim(),
            dueAtMillisZoned = due,
            timeZone = zoneId.id,
            method = ReminderMethod.CRITICAL,
            state = state,
            createdAt = currentTime,
            updatedAt = currentTime,
            journal = listOf(ReminderJournal.scheduled(currentTime))
        )
        try {
            reminderRepository.add(reminder)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return null
        }
        try {
            scheduler.schedule(reminder)
        } catch (e: CancellationException) {
            deleteQuietly(reminder.id)
            throw e
        } catch (e: Exception) {
            deleteQuietly(reminder.id)
            return null
        }
        return reminder
    }

    private suspend fun deleteQuietly(id: String) {
        withContext(NonCancellable) {
            try {
                reminderRepository.delete(id)
            } catch (_: Exception) {
            }
        }
    }
}