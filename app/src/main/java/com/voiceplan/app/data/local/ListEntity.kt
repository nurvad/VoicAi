package com.voiceplan.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "lists")
data class ListEntity(
    @PrimaryKey val id: String,
    val name: String,
    val kind: String,
    val source: String,
    val recordingId: String?
)