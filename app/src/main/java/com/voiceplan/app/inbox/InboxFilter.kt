package com.voiceplan.app.inbox

import com.voiceplan.app.domain.Recording

// Чистые правила фильтрации инбокса по метке (без Android и русских строк).

enum class InboxFilter {
    ALL,
    TASK,
    IDEA,
    FACT,
    LIST
}

fun matchesFilter(record: Recording, filter: InboxFilter): Boolean =
    filter == InboxFilter.ALL || record.label.type.name == filter.name

fun filterRecords(records: List<Recording>, filter: InboxFilter): List<Recording> =
    records.filter { matchesFilter(it, filter) }