package com.voiceplan.app.domain

/*
 * Чистые JVM-правила напоминаний. Причины отказов — типизированные (sealed),
 * без русских строк в домене: текст для UI собирается на экране.
 */
object ReminderRules {

    enum class Transition {
        SCHEDULE,
        FIRED,
        COMPLETE,
        CANCEL
    }

    sealed class Denial {
        object DueInPast : Denial()
        object InvalidTransition : Denial()
    }

    // null — можно ставить; иначе напоминание приходится на прошедший момент.
    fun pastDenial(dueAtMillisZoned: Long, now: Long): Denial? =
        if (dueAtMillisZoned <= now) Denial.DueInPast else null

    fun canTransition(current: ReminderState, transition: Transition): Boolean = when (current) {
        ReminderState.SUGGESTED ->
            transition == Transition.SCHEDULE || transition == Transition.CANCEL
        ReminderState.SET ->
            transition == Transition.FIRED ||
                transition == Transition.COMPLETE ||
                transition == Transition.CANCEL
        ReminderState.FIRED -> transition == Transition.COMPLETE
        ReminderState.DONE, ReminderState.CANCELLED -> false
    }

    // null — переход допустим; иначе недопустимый переход из текущего состояния.
    fun transition(current: ReminderState, transition: Transition): Denial? =
        if (canTransition(current, transition)) null else Denial.InvalidTransition

    // null — переход недопустим; иначе новое состояние.
    fun apply(current: ReminderState, transition: Transition): ReminderState? {
        if (!canTransition(current, transition)) return null
        return when (transition) {
            Transition.SCHEDULE -> ReminderState.SET
            Transition.FIRED -> ReminderState.FIRED
            Transition.COMPLETE -> ReminderState.DONE
            Transition.CANCEL -> ReminderState.CANCELLED
        }
    }
}