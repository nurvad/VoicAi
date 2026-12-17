package com.voiceplan.app.alarms

import android.app.NotificationManager
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderNotifierTest {

    @Test
    fun `ensureChannels создаёт новые каналы v2 с явным звуком и вибрацией`() {
        val context = RuntimeEnvironment.getApplication()
        ReminderNotifier.ensureChannels(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val routine = manager.getNotificationChannel(ReminderNotifier.CHANNEL_ROUTINE)
        val critical = manager.getNotificationChannel(ReminderNotifier.CHANNEL_CRITICAL)
        assertNotNull(routine)
        assertNotNull(critical)

        assertEquals(NotificationManager.IMPORTANCE_HIGH, critical.importance)
        assertTrue(critical.shouldVibrate())
        assertNotNull(critical.sound)
        assertEquals(
            longArrayOf(0, 500, 300, 500).toList(),
            critical.vibrationPattern?.toList()
        )
        assertEquals(
            android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI,
            critical.sound
        )

        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, routine.importance)
        assertNotNull(routine.sound)
        assertEquals(false, routine.shouldVibrate())
        assertEquals(
            android.provider.Settings.System.DEFAULT_NOTIFICATION_URI,
            routine.sound
        )
    }

    @Test
    fun `ensureChannels удаляет старые каналы reminders и reminders_critical`() {
        val context = RuntimeEnvironment.getApplication()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ReminderNotifier.ensureChannels(context)

        assertNull(manager.getNotificationChannel("reminders"))
        assertNull(manager.getNotificationChannel("reminders_critical"))
        assertNotNull(manager.getNotificationChannel("reminders_v2"))
        assertNotNull(manager.getNotificationChannel("reminders_critical_v2"))
    }

    @Test
    fun `notify использует новые каналы v2 для критичного и рутинного`() {
        val context = RuntimeEnvironment.getApplication()
        ReminderNotifier.ensureChannels(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notifier = ReminderNotifier(context)

        notifier.notify(
            com.voiceplan.app.domain.Reminder(
                id = "crit",
                text = "Критичное",
                dueAtMillisZoned = 1_800_000_000_000L,
                timeZone = "UTC",
                method = com.voiceplan.app.domain.ReminderMethod.CRITICAL,
                state = com.voiceplan.app.domain.ReminderState.FIRED,
                createdAt = 1L,
                updatedAt = 1L
            )
        )
        notifier.notify(
            com.voiceplan.app.domain.Reminder(
                id = "routine",
                text = "Рутинное",
                dueAtMillisZoned = 1_800_000_000_000L,
                timeZone = "UTC",
                method = com.voiceplan.app.domain.ReminderMethod.ROUTINE,
                state = com.voiceplan.app.domain.ReminderState.FIRED,
                createdAt = 1L,
                updatedAt = 1L
            )
        )

        val notifications = org.robolectric.Shadows.shadowOf(manager).allNotifications
        assertEquals(2, notifications.size)
        assertTrue(
            notifications.any { it.channelId == ReminderNotifier.CHANNEL_CRITICAL }
        )
        assertTrue(
            notifications.any { it.channelId == ReminderNotifier.CHANNEL_ROUTINE }
        )
    }
}