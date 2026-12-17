package com.voiceplan.app.domain

object ProposalDefaults {
    const val GROCERIES_LIST_NAME = "Покупки"
    const val TASKS_LIST_NAME = "Дела"

    fun defaultListName(kind: ListKind): String = when (kind) {
        ListKind.GROCERIES -> GROCERIES_LIST_NAME
        ListKind.TASKS -> TASKS_LIST_NAME
    }
}
