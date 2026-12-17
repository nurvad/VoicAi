package com.voiceplan.app.alarms

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.voiceplan.app.MainActivity
import com.voiceplan.app.R
import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.ReminderMethod

/*
 * Уведомление о сработавшем напоминании: VISIBILITY_PRIVATE (на локскрине без
 * содержания), tap открывает MainActivity. Каналы создаются отдельно в onCreate.
 */
class ReminderNotifier(private val context: Context) {
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun notify(reminder: Reminder) {
        val channel =
            if (reminder.method == ReminderMethod.CRITICAL) CHANNEL_CRITICAL else CHANNEL_ROUTINE
        val notification = Notification.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.reminders_notification_title))
            .setContentText(reminder.text)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(contentIntent(reminder.id))
            .setAutoCancel(true)
            .build()
        notificationManager.notify(reminder.id.hashCode(), notification)
    }

    private fun contentIntent(id: String): PendingIntent =
        PendingIntent.getActivity(
            context,
            id.hashCode(),
            Intent(context, MainActivity::class.java)
                .putExtra(AlarmConstants.EXTRA_REMINDER_ID, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    companion object {
        const val CHANNEL_ROUTINE = "reminders"
        const val CHANNEL_CRITICAL = "reminders_critical"

        fun ensureChannels(context: Context) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ROUTINE,
                    context.getString(R.string.reminders_channel_routine),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_CRITICAL,
                    context.getString(R.string.reminders_channel_critical),
                    NotificationManager.IMPORTANCE_HIGH
                )
            )
        }
    }
}