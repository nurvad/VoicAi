package com.voiceplan.app.inbox

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm")
private val DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("dd.MM HH:mm")

fun formatRecordTime(createdAtMillis: Long, nowMillis: Long, zone: ZoneId): String {
    val created = Instant.ofEpochMilli(createdAtMillis).atZone(zone)
    val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
    return if (created.toLocalDate() == now.toLocalDate()) {
        created.format(TIME_FORMAT)
    } else {
        created.format(DATE_TIME_FORMAT)
    }
}