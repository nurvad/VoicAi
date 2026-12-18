package com.voiceplan.app.domain

import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/*
 * Разбор времени из текста записи в абсолютный момент (epoch-миллис).
 * В отличие от прототипа:
 *  - возвращается абсолютный момент, а не строка;
 *  - «через N …» считается от nowMillis;
 *  - день без времени → null (не выдумываем время, концепт §2/§3);
 *  - «позавчера» проверяется отдельным шаблоном до «вчера»;
 *  - «сегодня»/время без дня в прошлом → null.
 * Шаблон времени не пропускает неполные/лишние времена («в 10:3», «в 10:»,
 * «в 10:30:00» → null). Строгая трактовка «не выдумывать»: «в 10.3»/«в 10,3»
 * (неполная дробь/десятичная после часов) временем не считаются → null
 * (при этом «завтра в 10.30» — это 10:30, а «завтра в 10.» и
 * «в 18:00, позвонить» — время: точка/запятая не перед цифрой). Осознанное
 * ограничение (паритет с прототипом): сочетание «в <число> <слово>» вроде
 * «в 5 яблок» по-прежнему матчится как время (после числа пробел), отсечь его
 * без словаря единиц нельзя.
 */
object ReminderTextParser {

    private val DAY_AFTER_TOMORROW = Regex("(?:^|[^а-я])позавчера(?![а-я])")
    private val YESTERDAY = Regex("(?:^|[^а-я])вчера(?![а-я])")
    private val DAY = Regex("(?:^|[^а-я])(послезавтра|завтра|сегодня)(?![а-я])")
    private val TIME =
        Regex("(?:^|[^а-я])в\\s+(\\d{1,2})(?:[:.](\\d{2})(?![\\d:]))?(?![а-я\\d:]|[.,]\\d)")
    private val RELATIVE = Regex("(?:^|[^а-я])через\\s+(\\d{1,2})\\s*([а-я]+)")

    private const val MINUTE_MILLIS = 60_000L
    private const val HOUR_MILLIS = 3_600_000L
    private const val DAY_MILLIS = 86_400_000L

    fun parseDue(text: String, nowMillis: Long, zone: ZoneId): Long? {
        val normalized = text.lowercase().replace('ё', 'е')
        if (DAY_AFTER_TOMORROW.containsMatchIn(normalized)) return null
        if (YESTERDAY.containsMatchIn(normalized)) return null
        val day = DAY.find(normalized)?.groupValues?.get(1)
        val time = parseTime(normalized)
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()

        if (day != null) {
            if (time == null) return null
            val date = when (day) {
                "сегодня" -> today
                "завтра" -> today.plusDays(1)
                "послезавтра" -> today.plusDays(2)
                else -> return null
            }
            val due = LocalDateTime.of(date, time).atZone(zone).toInstant().toEpochMilli()
            if (day == "сегодня" && due <= nowMillis) return null
            return due
        }
        if (time != null) {
            val due = LocalDateTime.of(today, time).atZone(zone).toInstant().toEpochMilli()
            return if (due <= nowMillis) null else due
        }
        val relative = parseRelativeMillis(normalized) ?: return null
        return nowMillis + relative
    }

    private fun parseTime(normalized: String): LocalTime? {
        val match = TIME.find(normalized) ?: return null
        val hours = match.groupValues[1].toIntOrNull() ?: return null
        val minutes = match.groupValues[2].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
        if (hours !in 0..23 || minutes !in 0..59) return null
        return LocalTime.of(hours, minutes)
    }

    private fun parseRelativeMillis(normalized: String): Long? {
        val match = RELATIVE.find(normalized) ?: return null
        val amount = match.groupValues[1].toIntOrNull() ?: return null
        if (amount <= 0) return null
        val unit = match.groupValues[2]
        val unitMillis = when {
            unit.startsWith("минут") -> MINUTE_MILLIS
            unit.startsWith("час") -> HOUR_MILLIS
            unit in setOf("дня", "дней", "день") -> DAY_MILLIS
            else -> return null
        }
        return amount * unitMillis
    }
}