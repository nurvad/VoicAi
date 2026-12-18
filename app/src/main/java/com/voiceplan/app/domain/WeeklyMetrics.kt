package com.voiceplan.app.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

data class WeeklyMetrics(
    val captured: Int,
    val confirmed: Int,
    val doneInApp: Int,
    val hanging: Int,
    val olderThan7Days: Int,
    val confirmedWithoutReschedule: Int
) {
    /*
     * Доля value от captured в процентах: при captured == 0 → 0;
     * иначе round(value / captured * 100), ограниченная диапазоном 0..100.
     */
    fun percent(value: Int): Int {
        if (captured == 0) return 0
        val raw = value.toDouble() / captured * 100.0
        return raw.roundToInt().coerceIn(0, 100)
    }
}

data class WeekRange(
    val start: LocalDate,
    val end: LocalDate
)

/*
 * Чистый JVM-расчёт метрик §12 по данным приложения.
 * Допущение v1: подтверждённая запись не переносится (В-33), поэтому
 * «подтверждено без переносов» равно confirmed.
 */
object WeeklyMetricsCalculator {
    private const val SEVEN_DAYS_MILLIS = 7L * 24L * 3600L * 1000L

    fun compute(
        recordings: List<Recording>,
        listItems: List<ListItem>,
        reminders: List<Reminder>,
        nowMillis: Long
    ): WeeklyMetrics {
        val captured = recordings.size
        val confirmed = recordings.count { it.confirmed }
        val doneInApp = listItems.count { it.state == ListItemState.DONE } +
            reminders.count { it.state == ReminderState.DONE }
        val hanging = recordings.count { !it.confirmed }
        val threshold = nowMillis - SEVEN_DAYS_MILLIS
        val olderThan7Days = recordings.count { !it.confirmed && it.createdAt < threshold }
        return WeeklyMetrics(
            captured = captured,
            confirmed = confirmed,
            doneInApp = doneInApp,
            hanging = hanging,
            olderThan7Days = olderThan7Days,
            confirmedWithoutReschedule = confirmed
        )
    }

    // Неделя понедельник–воскресенье, содержащая nowMillis в часовом поясе zone.
    fun weekRange(nowMillis: Long, zone: ZoneId): WeekRange {
        val date = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return WeekRange(monday, monday.plusDays(6))
    }
}