package com.voiceplan.app.alarms

import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.ReminderMethod
import com.voiceplan.app.domain.ReminderState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AlarmManagerSchedulerTest {

    @Test
    fun `критичное ставится через setAlarmClock`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val scheduler = AlarmManagerScheduler(context())
        val reminder = reminder("r1", 1_800_000_000_000L, ReminderMethod.CRITICAL)

        scheduler.schedule(reminder)

        val alarm = scheduled().single()
        assertNotNull(alarm.alarmClockInfo)
        assertNotNull(alarm.showIntent)
        assertTrue(alarm.windowLengthMs == ShadowAlarmManager.WINDOW_EXACT)
        assertEquals(reminder.dueAtMillisZoned, alarm.triggerAtTime)
    }

    @Test
    fun `рутинное с granted точностью ставится точно`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val scheduler = AlarmManagerScheduler(context())
        val reminder = reminder("r2", 1_800_000_000_000L, ReminderMethod.ROUTINE)

        scheduler.schedule(reminder)

        val alarm = scheduled().single()
        assertNull(alarm.alarmClockInfo)
        assertEquals(ShadowAlarmManager.WINDOW_EXACT, alarm.windowLengthMs)
        assertTrue(alarm.isAllowWhileIdle)
    }

    @Test
    fun `рутинное без granted точности ставится упрощённо`() {
        val scheduler = AlarmManagerScheduler(context())
        val reminder = reminder("r3", 1_800_000_000_000L, ReminderMethod.ROUTINE)

        scheduler.schedule(reminder)

        val alarm = scheduled().single()
        assertNull(alarm.alarmClockInfo)
        assertEquals(ShadowAlarmManager.WINDOW_HEURISTIC, alarm.windowLengthMs)
        assertTrue(alarm.isAllowWhileIdle)
    }

    @Test
    fun `cancel снимает тот же будильник и идемпотентен`() {
        val scheduler = AlarmManagerScheduler(context())
        val reminder = reminder("r4", 1_800_000_000_000L, ReminderMethod.ROUTINE)

        scheduler.schedule(reminder)
        assertEquals(1, scheduled().size)

        scheduler.cancel(reminder.id)
        assertEquals(0, scheduled().size)

        scheduler.cancel(reminder.id)
        assertEquals(0, scheduled().size)
    }

    @Test
    fun `requestCode детерминированно равен hashCode id`() {
        val scheduler = AlarmManagerScheduler(context())
        val reminder = reminder("детерминированный", 1_800_000_000_000L, ReminderMethod.ROUTINE)

        scheduler.schedule(reminder)

        val operation = scheduled().single().operation
        assertNotNull(operation)
        assertEquals("детерминированный".hashCode(), shadowOf(operation).requestCode)
    }

    @Test
    fun `reschedule равно cancel плюс schedule`() {
        val scheduler = AlarmManagerScheduler(context())
        val reminder = reminder("r5", 1_800_000_000_000L, ReminderMethod.ROUTINE)

        scheduler.schedule(reminder)
        scheduler.reschedule(reminder.copy(dueAtMillisZoned = 1_900_000_000_000L))

        val alarms = scheduled()
        assertEquals(1, alarms.size)
        assertEquals(1_900_000_000_000L, alarms.single().triggerAtTime)
    }

    @Test
    fun `operation нацелен на AlarmReceiver с action и reminderId`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val scheduler = AlarmManagerScheduler(context())
        val reminder = reminder("r6", 1_800_000_000_000L, ReminderMethod.CRITICAL)

        scheduler.schedule(reminder)

        val operation = scheduled().single().operation
        assertNotNull(operation)
        val saved = shadowOf(operation).savedIntent
        assertEquals(AlarmReceiver::class.java.name, saved.component?.className)
        assertEquals(AlarmConstants.ACTION_FIRE, saved.action)
        assertEquals(
            "r6",
            saved.getStringExtra(AlarmConstants.EXTRA_REMINDER_ID)
        )
    }

    @Test
    fun `showIntent нацелен на MainActivity`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val scheduler = AlarmManagerScheduler(context())
        val reminder = reminder("r7", 1_800_000_000_000L, ReminderMethod.CRITICAL)

        scheduler.schedule(reminder)

        val showIntent = scheduled().single().showIntent
        assertNotNull(showIntent)
        val saved = shadowOf(showIntent).savedIntent
        assertEquals(com.voiceplan.app.MainActivity::class.java.name, saved.component?.className)
    }

    @Test
    fun `cancel для CRITICAL снимает тот же будильник`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val scheduler = AlarmManagerScheduler(context())
        val reminder = reminder("r8", 1_800_000_000_000L, ReminderMethod.CRITICAL)

        scheduler.schedule(reminder)
        assertEquals(1, scheduled().size)

        scheduler.cancel(reminder.id)
        assertEquals(0, scheduled().size)
    }

    @Test
    fun `критичное без разрешения точности ставится inexact-fallback и не бросает`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        val scheduler = AlarmManagerScheduler(context())
        val reminder = reminder("r9", 1_800_000_000_000L, ReminderMethod.CRITICAL)

        scheduler.schedule(reminder)

        val alarm = scheduled().single()
        assertNull(alarm.alarmClockInfo)
        assertNull(alarm.showIntent)
        assertEquals(ShadowAlarmManager.WINDOW_HEURISTIC, alarm.windowLengthMs)
        assertTrue(alarm.isAllowWhileIdle)
        assertEquals(reminder.dueAtMillisZoned, alarm.triggerAtTime)
        assertNotNull(alarm.operation)
        assertEquals("r9".hashCode(), shadowOf(alarm.operation).requestCode)
    }

    @Test
    fun `критичное с разрешением точности ставится через setAlarmClock`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val scheduler = AlarmManagerScheduler(context())
        val reminder = reminder("r10", 1_800_000_000_000L, ReminderMethod.CRITICAL)

        scheduler.schedule(reminder)

        val alarm = scheduled().single()
        assertNotNull(alarm.alarmClockInfo)
        assertNotNull(alarm.showIntent)
        assertEquals(ShadowAlarmManager.WINDOW_EXACT, alarm.windowLengthMs)
    }

    private fun scheduled() = shadowOf(
        context().getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager
    ).scheduledAlarms

    private fun context() = RuntimeEnvironment.getApplication()

    private fun reminder(
        id: String,
        dueAt: Long,
        method: ReminderMethod
    ): Reminder = Reminder(
        id = id,
        recordingId = null,
        text = "Напоминание",
        dueAtMillisZoned = dueAt,
        timeZone = "UTC",
        method = method,
        state = ReminderState.SET,
        createdAt = 1_000L,
        updatedAt = 1_000L
    )
}