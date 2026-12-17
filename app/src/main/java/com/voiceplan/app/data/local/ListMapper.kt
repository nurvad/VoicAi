package com.voiceplan.app.data.local

import com.voiceplan.app.domain.ListItem
import com.voiceplan.app.domain.ListItemState
import com.voiceplan.app.domain.ListKind
import com.voiceplan.app.domain.ListSource
import com.voiceplan.app.domain.VoicePlanList

// Разбор enum из строк БД не бросает исключений и не теряет текст/остальные поля.
private fun parseListKind(value: String): ListKind =
    ListKind.entries.firstOrNull { it.name == value } ?: ListKind.TASKS

private fun parseListSource(value: String): ListSource =
    ListSource.entries.firstOrNull { it.name == value } ?: ListSource.MANUAL

private fun parseListItemState(value: String): ListItemState =
    ListItemState.entries.firstOrNull { it.name == value } ?: ListItemState.OPEN

/*
 * Явные правила fallback для неизвестных значений enum:
 * - ListKind → TASKS (неизвестный вид списка не открывает доступ к покупкам);
 * - ListSource → MANUAL (неизвестный источник не выдаёт пункт/список за производный от записи);
 * - ListItemState → OPEN (неизвестный пункт не считается выполненным).
 */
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
    kind = parseListKind(kind),
    source = parseListSource(source),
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
    state = parseListItemState(state),
    source = parseListSource(source),
    position = position,
    recordingId = recordingId
)
