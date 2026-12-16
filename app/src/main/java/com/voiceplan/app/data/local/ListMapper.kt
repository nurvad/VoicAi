package com.voiceplan.app.data.local

import com.voiceplan.app.domain.ListItem
import com.voiceplan.app.domain.ListItemState
import com.voiceplan.app.domain.ListKind
import com.voiceplan.app.domain.ListSource
import com.voiceplan.app.domain.VoicePlanList

fun VoicePlanList.toEntity(): ListEntity = ListEntity(
    id = id,
    name = name,
    kind = kind.name,
    source = source.name,
    recordingId = recordingId
)

fun ListEntity.toDomain(): VoicePlanList = VoicePlanList(
    id = id,
    name = name,
    kind = ListKind.entries.firstOrNull { it.name == kind } ?: ListKind.TASKS,
    source = ListSource.entries.firstOrNull { it.name == source } ?: ListSource.MANUAL,
    recordingId = recordingId
)

fun ListItem.toEntity(): ListItemEntity = ListItemEntity(
    id = id,
    listId = listId,
    parentId = parentId,
    text = text,
    state = state.name,
    source = source.name,
    position = position,
    recordingId = recordingId
)

fun ListItemEntity.toDomain(): ListItem = ListItem(
    id = id,
    listId = listId,
    parentId = parentId,
    text = text,
    state = ListItemState.entries.firstOrNull { it.name == state } ?: ListItemState.OPEN,
    source = ListSource.entries.firstOrNull { it.name == source } ?: ListSource.MANUAL,
    position = position,
    recordingId = recordingId
)