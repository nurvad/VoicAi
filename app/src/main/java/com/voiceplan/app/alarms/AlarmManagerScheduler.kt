package com.voiceplan.app.alarms

import android.app.AlarmManager
import android.app.AlarmManager.AlarmClockInfo
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.voiceplan.app.MainActivity
import com.voiceplan.app.domain.AlarmScheduler
import com.voiceplan.app.domain.Reminder

/*
 * Реальный планировщик на AlarmManager поверх доменного интерфейса AlarmScheduler.
 * requestCode детерминированно выводится из id напоминания, PendingIntent нацелен
 * на явный компонент AlarmReceiver с action и extra reminderId.
 * CRITICAL использует setAlarmClock только при доступной точности (API 31+ и
 * canScheduleExactAlarms); без разрешения — inexact-fallback setAndAllowWhileIdle,
 * чтобы напоминание не терялось и не бросалось SecurityException.
 */
class AlarmManagerScheduler(private val context: Context) : AlarmScheduler {
    private val alarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override fun schedule(reminder: Reminder) {
        val operation = firePendingIntent(reminder.id)
        val exactAllowed = canScheduleExactAlarms()
        val mode = AlarmPlanner.modeFor(
            reminder.method,
            Build.VERSION.SDK_INT,
            exactAllowed
        )
        when (mode) {
            AlarmMode.ALARM_CLOCK -> if (exactAllowed) {
                alarmManager.setAlarmClock(
                    AlarmClockInfo(reminder.dueAtMillisZoned, showPendingIntent(reminder.id)),
                    operation
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    reminder.dueAtMillisZoned,
                    operation
                )
            }
            AlarmMode.EXACT -> alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                reminder.dueAtMillisZoned,
                operation
            )
            AlarmMode.INEXACT -> alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                reminder.dueAtMillisZoned,
                operation
            )
        }
    }

    override fun cancel(id: String) {
        val operation = PendingIntent.getBroadcast(
            context,
            requestCode(id),
            fireIntent(id),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (operation != null) alarmManager.cancel(operation)
    }

    override fun reschedule(reminder: Reminder) {
        cancel(reminder.id)
        schedule(reminder)
    }

    private fun canScheduleExactAlarms(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return alarmManager.canScheduleExactAlarms()
    }

    private fun firePendingIntent(id: String): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode(id),
            fireIntent(id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun showPendingIntent(id: String): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode(id),
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun fireIntent(id: String): Intent =
        Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmConstants.ACTION_FIRE
            putExtra(AlarmConstants.EXTRA_REMINDER_ID, id)
        }

    private fun requestCode(id: String): Int = id.hashCode()
}