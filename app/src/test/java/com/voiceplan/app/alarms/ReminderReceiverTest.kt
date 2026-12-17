package com.voiceplan.app.alarms

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import com.voiceplan.app.data.InMemoryReminderRepository
import com.voiceplan.app.domain.InMemoryAlarmScheduler
import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.ReminderJournal
import com.voiceplan.app.domain.ReminderMethod
import com.voiceplan.app.domain.ReminderState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderReceiverTest {

    @Test
    fun `каналы уведомлений создаются с RU и важностью HIGH у критичного`() {
        val context = RuntimeEnvironment.getApplication()
        ReminderNotifier.ensureChannels(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val routine = manager.getNotificationChannel(ReminderNotifier.CHANNEL_ROUTINE)
        val critical = manager.getNotificationChannel(ReminderNotifier.CHANNEL_CRITICAL)
        assertEquals("Напоминания", routine.name.toString())
        assertEquals(NotificationManager.IMPORTANCE_DEFAULT, routine.importance)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, critical.importance)
    }

    @Test
    fun `BOOT пересоздаёт только SET напоминания`() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repo = InMemoryReminderRepository()
        repo.add(reminder("set", 1_900_000_000_000L, ReminderState.SET))
        repo.add(reminder("fired", 1_800_000_000_000L, ReminderState.FIRED))
        repo.add(reminder("sugg", 1_700_000_000_000L, ReminderState.SUGGESTED))
        val scheduler = InMemoryAlarmScheduler()
        val resumer = ReminderResumer(repo, scheduler)
        val receiver = AlarmReceiver()

        receiver.handle(Intent(Intent.ACTION_BOOT_COMPLETED), resumer, fireHandler(context, repo))

        assertEquals(setOf("set"), scheduler.scheduledIds)
    }

    @Test
    fun `TIMEZONE и TIME_SET пересоздают SET напоминания`() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val repo = InMemoryReminderRepository()
        repo.add(reminder("set", 1_900_000_000_000L, ReminderState.SET))
        val scheduler = InMemoryAlarmScheduler()
        val resumer = ReminderResumer(repo, scheduler)
        val receiver = AlarmReceiver()
        val fire = fireHandler(context, repo)

        receiver.handle(Intent(Intent.ACTION_TIMEZONE_CHANGED), resumer, fire)
        receiver.handle(Intent(Intent.ACTION_TIME_CHANGED), resumer, fire)

        assertEquals(setOf("set"), scheduler.scheduledIds)
    }

    @Test
    fun `fire переводит в FIRED, пишет fired и показывает уведомление`() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        ReminderNotifier.ensureChannels(context)
        val repo = InMemoryReminderRepository()
        val id = "fire-me"
        val now = System.currentTimeMillis()
        repo.add(reminder(id, now - 1_000L, ReminderState.SET, method = ReminderMethod.CRITICAL))
        val scheduler = InMemoryAlarmScheduler()
        val resumer = ReminderResumer(repo, scheduler)
        val notifier = ReminderNotifier(context)
        val receiver = AlarmReceiver()
        val fireHandler = ReminderFireHandler(repo, notifier::notify)
        val intent = Intent(AlarmConstants.ACTION_FIRE).putExtra(AlarmConstants.EXTRA_REMINDER_ID, id)

        receiver.handle(intent, resumer, fireHandler)

        val fired = repo.getById(id)!!
        assertEquals(ReminderState.FIRED, fired.state)
        assertEquals(ReminderJournal.EVENT_FIRED, fired.journal.last().event)
        assertEquals(1, fired.journal.size)

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shown = shadowOf(manager).allNotifications.single()
        assertEquals("Напоминание", shown.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("Напоминание", shown.extras.getString(Notification.EXTRA_TEXT))
        assertEquals(Notification.VISIBILITY_PRIVATE, shown.visibility)
    }

    @Test
    fun `fire с неизвестным id молчит и ничего не публикует`() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        ReminderNotifier.ensureChannels(context)
        val repo = InMemoryReminderRepository()
        val receiver = AlarmReceiver()
        val fireHandler = ReminderFireHandler(repo, ReminderNotifier(context)::notify)
        val intent = Intent(AlarmConstants.ACTION_FIRE)
            .putExtra(AlarmConstants.EXTRA_REMINDER_ID, "нет-такого")

        receiver.handle(intent, ReminderResumer(repo, InMemoryAlarmScheduler()), fireHandler)

        assertEquals(0, repo.all().size)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertEquals(0, shadowOf(manager).allNotifications.size)
    }

    private fun fireHandler(
        context: Context,
        repo: InMemoryReminderRepository
    ): ReminderFireHandler = ReminderFireHandler(repo, ReminderNotifier(context)::notify)

    private fun reminder(
        id: String,
        dueAt: Long,
        state: ReminderState,
        method: ReminderMethod = ReminderMethod.ROUTINE
    ): Reminder = Reminder(
        id = id,
        recordingId = null,
        text = "Напоминание",
        dueAtMillisZoned = dueAt,
        timeZone = "UTC",
        method = method,
        state = state,
        createdAt = 1_000L,
        updatedAt = 1_000L
    )
}