package com.voiceplan.app.domain

data class ListItem(
    val id: String,
    val listId: String,
    val parentId: String?,
    val text: String,
    val state: ListItemState,
    val source: ListSource,
    val position: Int,
    val recordingId: String? = null
)
