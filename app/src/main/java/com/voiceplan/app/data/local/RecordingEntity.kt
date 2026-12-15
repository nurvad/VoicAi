package com.voiceplan.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recordings")
data class RecordingEntity(
    @PrimaryKey val id: String,
    val text: String,
    val type: String,
    val confidence: Int,
    val source: String,
    val createdAt: Long,
    val retention: String,
    val confirmed: Boolean = false
)
