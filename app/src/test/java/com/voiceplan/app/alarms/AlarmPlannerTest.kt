package com.voiceplan.app.alarms

import com.voiceplan.app.domain.ReminderMethod
import org.junit.Assert.assertEquals
import org.junit.Test

class AlarmPlannerTest {

    @Test
    fun `критичное всегда выбирает setAlarmClock`() {
        assertEquals(
            AlarmMode.ALARM_CLOCK,
            AlarmPlanner.modeFor(ReminderMethod.CRITICAL, 34, false)
        )
        assertEquals(
            AlarmMode.ALARM_CLOCK,
            AlarmPlanner.modeFor(ReminderMethod.CRITICAL, 34, true)
        )
        assertEquals(
            AlarmMode.ALARM_CLOCK,
            AlarmPlanner.modeFor(ReminderMethod.CRITICAL, 26, false)
        )
    }

    @Test
    fun `рутинное на 31+ с granted точности выбирает точный`() {
        assertEquals(
            AlarmMode.EXACT,
            AlarmPlanner.modeFor(ReminderMethod.ROUTINE, 31, true)
        )
        assertEquals(
            AlarmMode.EXACT,
            AlarmPlanner.modeFor(ReminderMethod.ROUTINE, 34, true)
        )
    }

    @Test
    fun `рутинное на 31+ без точности выбирает упрощённый`() {
        assertEquals(
            AlarmMode.INEXACT,
            AlarmPlanner.modeFor(ReminderMethod.ROUTINE, 31, false)
        )
        assertEquals(
            AlarmMode.INEXACT,
            AlarmPlanner.modeFor(ReminderMethod.ROUTINE, 34, false)
        )
    }

    @Test
    fun `рутинное до 31 выбирает точный независимо от флага точности`() {
        assertEquals(
            AlarmMode.EXACT,
            AlarmPlanner.modeFor(ReminderMethod.ROUTINE, 26, true)
        )
        assertEquals(
            AlarmMode.EXACT,
            AlarmPlanner.modeFor(ReminderMethod.ROUTINE, 30, false)
        )
    }
}