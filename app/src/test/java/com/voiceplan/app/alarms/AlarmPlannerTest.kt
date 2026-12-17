package com.voiceplan.app.alarms

import com.voiceplan.app.domain.ReminderMethod
import org.junit.Assert.assertEquals
import org.junit.Test

class AlarmPlannerTest {

    @Test
    fun `критичное всегда выбирает setAlarmClock`() {
        assertEquals(
            AlarmMode.ALARM_CLOCK,
            AlarmPlanner.modeFor(ReminderMethod.CRITICAL, sdk = 34, canExact = false)
        )
        assertEquals(
            AlarmMode.ALARM_CLOCK,
            AlarmPlanner.modeFor(ReminderMethod.CRITICAL, sdk = 34, canExact = true)
        )
        assertEquals(
            AlarmMode.ALARM_CLOCK,
            AlarmPlanner.modeFor(ReminderMethod.CRITICAL, sdk = 26, canExact = false)
        )
    }

    @Test
    fun `рутинное на 31+ с granted точности выбирает точный`() {
        assertEquals(
            AlarmMode.EXACT,
            AlarmPlanner.modeFor(ReminderMethod.ROUTINE, sdk = 31, canExact = true)
        )
        assertEquals(
            AlarmMode.EXACT,
            AlarmPlanner.modeFor(ReminderMethod.ROUTINE, sdk = 34, canExact = true)
        )
    }

    @Test
    fun `рутинное на 31+ без точности выбирает упрощённый`() {
        assertEquals(
            AlarmMode.INEXACT,
            AlarmPlanner.modeFor(ReminderMethod.ROUTINE, sdk = 31, canExact = false)
        )
        assertEquals(
            AlarmMode.INEXACT,
            AlarmPlanner.modeFor(ReminderMethod.ROUTINE, sdk = 34, canExact = false)
        )
    }

    @Test
    fun `рутинное до 31 выбирает точный независимо от флага точности`() {
        assertEquals(
            AlarmMode.EXACT,
            AlarmPlanner.modeFor(ReminderMethod.ROUTINE, sdk = 26, canExact = true)
        )
        assertEquals(
            AlarmMode.EXACT,
            AlarmPlanner.modeFor(ReminderMethod.ROUTINE, sdk = 30, canExact = false)
        )
    }
}