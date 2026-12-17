package com.voiceplan.app.alarms

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.provider.Settings
import com.voiceplan.app.MainActivity
import com.voiceplan.app.R
import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.ReminderMethod

/*
 * Уведомление о сработавшем напоминании: VISIBILITY_PRIVATE (на локскрине без
 * содержания), tap открывает MainActivity. Каналы создаются отдельно в onCreate.
 * Звук/вибрация задаются явно в каналах v2: на устройстве уже существующие
 * каналы без явной настройки перезаписать нельзя, поэтому создаются новые id,
 * а старые удаляются.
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
        const val CHANNEL_ROUTINE = "reminders_v2"
        const val CHANNEL_CRITICAL = "reminders_critical_v2"
        private const val CHANNEL_ROUTINE_OLD = "reminders"
        private const val CHANNEL_CRITICAL_OLD = "reminders_critical"

        fun ensureChannels(context: Context) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val alarmSound = Settings.System.DEFAULT_ALARM_ALERT_URI
            val notificationSound = Settings.System.DEFAULT_NOTIFICATION_URI

            val routine = NotificationChannel(
                CHANNEL_ROUTINE,
                context.getString(R.string.reminders_channel_routine),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                setSound(
                    notificationSound,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                enableVibration(false)
            }
            val critical = NotificationChannel(
                CHANNEL_CRITICAL,
                context.getString(R.string.reminders_channel_critical),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                setSound(
                    alarmSound,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 300, 500)
            }

            manager.createNotificationChannel(routine)
            manager.createNotificationChannel(critical)
            manager.deleteNotificationChannel(CHANNEL_ROUTINE_OLD)
            manager.deleteNotificationChannel(CHANNEL_CRITICAL_OLD)
        }
    }
}