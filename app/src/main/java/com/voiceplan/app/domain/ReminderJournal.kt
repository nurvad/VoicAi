package com.voiceplan.app.domain

// Отдельное событие журнала напоминания: тип (событие) и момент в epoch-миллисах.
data class ReminderJournalEvent(
    val event: String,
    val at: Long
)

/*
 * Чистый доменный журнал «поставлен / сработал / расхождение» (концепт §5).
 * Сериализация — минимальный JSON без внешних библиотек; разбор безопасный,
 * невалидные строки и элементы отбрасываются (fallback к пустому журналу).
 */
object ReminderJournal {
    const val EVENT_SCHEDULED = "scheduled"
    const val EVENT_FIRED = "fired"
    const val EVENT_DISCREPANCY = "discrepancy"

    // Расхождение фиксируется, если фактическое срабатывание отклоняется от dueAt больше, чем на 60 секунд.
    const val DISCREPANCY_THRESHOLD_MILLIS = 60_000L

    fun scheduled(at: Long): ReminderJournalEvent = ReminderJournalEvent(EVENT_SCHEDULED, at)

    fun fired(at: Long): ReminderJournalEvent = ReminderJournalEvent(EVENT_FIRED, at)

    fun discrepancy(at: Long): ReminderJournalEvent = ReminderJournalEvent(EVENT_DISCREPANCY, at)

    // События срабатывания: fired в момент срабатывания, затем discrepancy (если отклонение превышает порог).
    fun onFired(dueAt: Long, firedAt: Long): List<ReminderJournalEvent> {
        if (kotlin.math.abs(firedAt - dueAt) > DISCREPANCY_THRESHOLD_MILLIS) {
            return listOf(fired(firedAt), discrepancy(firedAt))
        }
        return listOf(fired(firedAt))
    }

    fun parse(raw: String?): List<ReminderJournalEvent> {
        if (raw.isNullOrBlank() || !raw.trimStart().startsWith("[")) return emptyList()
        val objectRegex = Regex("\\{[^{}]*}")
        val eventRegex = Regex("\"event\"\\s*:\\s*\"([^\"]+)\"")
        val atRegex = Regex("\"at\"\\s*:\\s*(-?\\d+)")
        val events = mutableListOf<ReminderJournalEvent>()
        for (match in objectRegex.findAll(raw)) {
            val body = match.value
            val event = eventRegex.find(body)?.groupValues?.get(1) ?: continue
            val at = atRegex.find(body)?.groupValues?.get(1)?.toLongOrNull() ?: continue
            events.add(ReminderJournalEvent(event, at))
        }
        return events
    }

    fun encode(events: List<ReminderJournalEvent>): String {
        if (events.isEmpty()) return "[]"
        val body = events.joinToString(",") { """{"event":"${it.event}","at":${it.at}}""" }
        return "[$body]"
    }
}