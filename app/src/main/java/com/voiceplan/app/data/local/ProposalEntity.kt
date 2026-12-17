package com.voiceplan.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "proposals",
    indices = [Index("recordingId")]
)
data class ProposalEntity(
    @PrimaryKey val id: String,
    val recordingId: String,
    val type: String,
    val name: String,
    val items: String,
    val status: String,
    val listKind: String,
    val model: String,
    val createdAt: Long,
    val acceptedListId: String?,
    val acceptedItemIds: String
)