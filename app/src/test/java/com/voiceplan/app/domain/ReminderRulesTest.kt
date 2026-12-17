package com.voiceplan.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderRulesTest {

    @Test
    fun `срок в прошлом или равный сейчас отклоняется`() {
        val now = 1_700_000_000_000L
        assertEquals(ReminderRules.Denial.DueInPast, ReminderRules.pastDenial(now - 1, now))
        assertEquals(ReminderRules.Denial.DueInPast, ReminderRules.pastDenial(now, now))
    }

    @Test
    fun `будущий срок проходит проверку постановки`() {
        val now = 1_700_000_000_000L
        assertNull(ReminderRules.pastDenial(now + 1, now))
        assertNull(ReminderRules.pastDenial(now + 3_600_000, now))
    }

    @Test
    fun `допустимые переходы состояний дают новое состояние`() {
        assertEquals(
            ReminderState.SET,
            ReminderRules.apply(ReminderState.SUGGESTED, ReminderRules.Transition.SCHEDULE)
        )
        assertEquals(
            ReminderState.FIRED,
            ReminderRules.apply(ReminderState.SET, ReminderRules.Transition.FIRED)
        )
        assertEquals(
            ReminderState.DONE,
            ReminderRules.apply(ReminderState.SET, ReminderRules.Transition.COMPLETE)
        )
        assertEquals(
            ReminderState.DONE,
            ReminderRules.apply(ReminderState.FIRED, ReminderRules.Transition.COMPLETE)
        )
        assertEquals(
            ReminderState.CANCELLED,
            ReminderRules.apply(ReminderState.SUGGESTED, ReminderRules.Transition.CANCEL)
        )
        assertEquals(
            ReminderState.CANCELLED,
            ReminderRules.apply(ReminderState.SET, ReminderRules.Transition.CANCEL)
        )
    }

    @Test
    fun `недопустимые переходы отклоняются типизированной причиной`() {
        val invalid = ReminderRules.Denial.InvalidTransition
        assertEquals(invalid, ReminderRules.transition(ReminderState.SUGGESTED, ReminderRules.Transition.FIRED))
        assertEquals(invalid, ReminderRules.transition(ReminderState.SUGGESTED, ReminderRules.Transition.COMPLETE))
        assertEquals(invalid, ReminderRules.transition(ReminderState.SET, ReminderRules.Transition.SCHEDULE))
        assertEquals(invalid, ReminderRules.transition(ReminderState.FIRED, ReminderRules.Transition.FIRED))
        assertEquals(invalid, ReminderRules.transition(ReminderState.FIRED, ReminderRules.Transition.CANCEL))
        assertEquals(invalid, ReminderRules.transition(ReminderState.DONE, ReminderRules.Transition.COMPLETE))
        assertEquals(invalid, ReminderRules.transition(ReminderState.DONE, ReminderRules.Transition.CANCEL))
        assertEquals(invalid, ReminderRules.transition(ReminderState.CANCELLED, ReminderRules.Transition.COMPLETE))
        assertEquals(invalid, ReminderRules.transition(ReminderState.CANCELLED, ReminderRules.Transition.CANCEL))
    }

    @Test
    fun `apply отклоняет недопустимый переход возвратом null`() {
        assertNull(ReminderRules.apply(ReminderState.DONE, ReminderRules.Transition.COMPLETE))
        assertNull(ReminderRules.apply(ReminderState.CANCELLED, ReminderRules.Transition.CANCEL))
        assertNull(ReminderRules.apply(ReminderState.SUGGESTED, ReminderRules.Transition.FIRED))
    }
}