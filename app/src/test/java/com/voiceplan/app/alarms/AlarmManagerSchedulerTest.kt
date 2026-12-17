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