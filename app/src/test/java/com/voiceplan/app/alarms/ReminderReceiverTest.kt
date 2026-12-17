package com.voiceplan.app.alarms

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import com.voiceplan.app.R
import com.voiceplan.app.data.InMemoryReminderRepository
import com.voiceplan.app.domain.InMemoryAlarmScheduler
import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.ReminderJournal
import com.voiceplan.app.domain.ReminderJournalEvent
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
    fun `BOOT с просроченным SET переводит его в FIRED с уведомлением`() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        ReminderNotifier.ensureChannels(context)
        val repo = InMemoryReminderRepository()
        val fixedNow = 1_800_000_000_000L
        val id = "overdue-boot"
        repo.add(
            reminder(
                id,
                fixedNow - 1_000L,
                ReminderState.SET,
                text = "Позвонить маме",
                journal = listOf(ReminderJournal.scheduled(1_000L))
            )
        )
        val scheduler = InMemoryAlarmScheduler()
        val fire = ReminderFireHandler(repo, ReminderNotifier(context)::notify, now = { fixedNow })
        val resumer = ReminderResumer(repo, scheduler, fire, now = { fixedNow })
        val receiver = AlarmReceiver()

        receiver.handle(Intent(Intent.ACTION_BOOT_COMPLETED), resumer, fire)

        assertTrue(scheduler.scheduledIds.isEmpty())
        val stored = repo.getById(id)!!
        assertEquals(ReminderState.FIRED, stored.state)
        assertEquals(
            listOf(ReminderJournal.EVENT_SCHEDULED, ReminderJournal.EVENT_FIRED),
            stored.journal.map { it.event }
        )
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shown = shadowOf(manager).allNotifications.single()
        assertEquals("Позвонить маме", shown.extras.getString(Notification.EXTRA_TEXT))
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
    fun `fire переводит в FIRED, дописывает fired к scheduled и показывает уведомление`() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        ReminderNotifier.ensureChannels(context)
        val repo = InMemoryReminderRepository()
        val id = "fire-me"
        val now = System.currentTimeMillis()
        val dueAt = now - 1_000L
        repo.add(
            reminder(
                id,
                dueAt,
                ReminderState.SET,
                method = ReminderMethod.CRITICAL,
                text = "Позвонить маме",
                journal = listOf(ReminderJournal.scheduled(1_000L))
            )
        )
        val scheduler = InMemoryAlarmScheduler()
        val resumer = ReminderResumer(repo, scheduler)
        val notifier = ReminderNotifier(context)
        val receiver = AlarmReceiver()
        val fireHandler = ReminderFireHandler(repo, notifier::notify)
        val intent = Intent(AlarmConstants.ACTION_FIRE).putExtra(AlarmConstants.EXTRA_REMINDER_ID, id)

        receiver.handle(intent, resumer, fireHandler)

        val fired = repo.getById(id)!!
        assertEquals(ReminderState.FIRED, fired.state)
        assertEquals(ReminderJournal.EVENT_SCHEDULED, fired.journal[0].event)
        assertEquals(ReminderJournal.EVENT_FIRED, fired.journal[1].event)
        assertEquals(2, fired.journal.size)
        assertEquals(ReminderJournal.scheduled(1_000L), fired.journal[0])

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shown = shadowOf(manager).allNotifications.single()
        assertEquals(
            context.getString(R.string.reminders_notification_title),
            shown.extras.getString(Notification.EXTRA_TITLE)
        )
        assertEquals("Позвонить маме", shown.extras.getString(Notification.EXTRA_TEXT))
        assertEquals(Notification.VISIBILITY_PRIVATE, shown.visibility)
    }

    @Test
    fun `fire с запозданием дописывает discrepancy после fired`() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        ReminderNotifier.ensureChannels(context)
        val repo = InMemoryReminderRepository()
        val id = "late-fire"
        val firedAt = 1_800_000_000_000L
        val dueAt = firedAt - 61_000L
        repo.add(
            reminder(
                id,
                dueAt,
                ReminderState.SET,
                journal = listOf(ReminderJournal.scheduled(1_000L))
            )
        )
        val receiver = AlarmReceiver()
        val fireHandler = ReminderFireHandler(repo, ReminderNotifier(context)::notify, now = { firedAt })
        val intent = Intent(AlarmConstants.ACTION_FIRE).putExtra(AlarmConstants.EXTRA_REMINDER_ID, id)

        receiver.handle(intent, ReminderResumer(repo, InMemoryAlarmScheduler()), fireHandler)

        val fired = repo.getById(id)!!
        assertEquals(ReminderState.FIRED, fired.state)
        assertEquals(
            listOf(
                ReminderJournal.EVENT_SCHEDULED,
                ReminderJournal.EVENT_FIRED,
                ReminderJournal.EVENT_DISCREPANCY
            ),
            fired.journal.map { it.event }
        )
        assertEquals(ReminderJournal.scheduled(1_000L), fired.journal[0])
        assertEquals(ReminderJournal.fired(firedAt), fired.journal[1])
        assertEquals(ReminderJournal.discrepancy(firedAt), fired.journal[2])
    }

    @Test
    fun `повторный fire для FIRED ничего не пишет и не публикует уведомление`() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        ReminderNotifier.ensureChannels(context)
        val repo = InMemoryReminderRepository()
        val id = "already-fired"
        val journal = listOf(
            ReminderJournal.scheduled(1_000L),
            ReminderJournal.fired(2_000L)
        )
        repo.add(
            reminder(id, 1_500L, ReminderState.FIRED, journal = journal)
        )
        val receiver = AlarmReceiver()
        val fireHandler = ReminderFireHandler(repo, ReminderNotifier(context)::notify)
        val intent = Intent(AlarmConstants.ACTION_FIRE).putExtra(AlarmConstants.EXTRA_REMINDER_ID, id)

        receiver.handle(intent, ReminderResumer(repo, InMemoryAlarmScheduler()), fireHandler)

        val stored = repo.getById(id)!!
        assertEquals(ReminderState.FIRED, stored.state)
        assertEquals(journal, stored.journal)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertEquals(0, shadowOf(manager).allNotifications.size)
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
        method: ReminderMethod = ReminderMethod.ROUTINE,
        text: String = "Напоминание",
        journal: List<ReminderJournalEvent> = emptyList()
    ): Reminder = Reminder(
        id = id,
        recordingId = null,
        text = text,
        dueAtMillisZoned = dueAt,
        timeZone = "UTC",
        method = method,
        state = state,
        createdAt = 1_000L,
        updatedAt = 1_000L,
        journal = journal
    )
}