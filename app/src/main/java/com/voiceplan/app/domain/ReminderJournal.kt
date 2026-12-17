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
 * Разбор ручной (без регулярных выражений и ICU), поэтому на Android не падает.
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
        if (raw == null) return emptyList()
        val text = raw.trim()
        if (text.isEmpty() || !text.startsWith("[")) return emptyList()
        val events = mutableListOf<ReminderJournalEvent>()
        var i = 1
        while (i < text.length) {
            val start = text.indexOf('{', i)
            if (start < 0) break
            val end = text.indexOf('}', start + 1)
            if (end < 0) break
            val body = text.substring(start + 1, end)
            parseObject(body)?.let { events.add(it) }
            i = end + 1
        }
        return events
    }

    private fun parseObject(body: String): ReminderJournalEvent? {
        val event = findField(body, "event", quoted = true) ?: return null
        val at = findField(body, "at", quoted = false)?.toLongOrNull() ?: return null
        return ReminderJournalEvent(event, at)
    }

    // Ищет значение поля в объекте без вложенных фигурных скобок (они уже отрезаны).
    private fun findField(body: String, name: String, quoted: Boolean): String? {
        val key = "\"$name\""
        val keyIndex = body.indexOf(key)
        if (keyIndex < 0) return null
        val colon = body.indexOf(':', keyIndex + key.length)
        if (colon < 0) return null
        var i = colon + 1
        while (i < body.length && body[i].isWhitespace()) i++
        if (i >= body.length) return null
        if (quoted) {
            if (body[i] != '"') return null
            val end = body.indexOf('"', i + 1)
            if (end < 0) return null
            return body.substring(i + 1, end)
        }
        var end = i
        while (end < body.length && !body[end].isWhitespace() && body[end] != ',' && body[end] != '}') {
            end++
        }
        return body.substring(i, end)
    }

    fun encode(events: List<ReminderJournalEvent>): String {
        if (events.isEmpty()) return "[]"
        val body = events.joinToString(",") { """{"event":"${it.event}","at":${it.at}}""" }
        return "[$body]"
    }
}