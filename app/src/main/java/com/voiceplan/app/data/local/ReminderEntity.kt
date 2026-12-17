package com.voiceplan.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "reminders",
    indices = [Index("dueAt")]
)
data class ReminderEntity(
    @PrimaryKey val id: String,
    val recordingId: String?,
    val text: String,
    val dueAt: Long,
    val timeZone: String,
    val method: String,
    val state: String,
    val createdAt: Long,
    val updatedAt: Long,
    @ColumnInfo(defaultValue = "[]")
    val journal: String = "[]"
)