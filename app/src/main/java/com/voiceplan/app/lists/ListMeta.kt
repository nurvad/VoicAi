package com.voiceplan.app.lists

import com.voiceplan.app.domain.ListItem
import com.voiceplan.app.domain.ListItemState
import com.voiceplan.app.domain.ListSource
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.VoicePlanList

/*
 * Чистые JVM-хелперы доводки «Списков» (#27-F): прогресс, полосы, источник
 * списка и подпись фрагмента пункта. Без Android и русских строк — текст
 * собирается в UI по возвращённой структуре.
 */

data class ListsProgress(val done: Int, val total: Int) {
    val open: Int get() = total - done
}

// topLevelOnly=true → считаются только верхний уровень (подпункты игнорируются).
// Для «Покупок» topLevelOnly=false (прототип считает все пункты), для «Дел» true.
fun progressFor(items: List<ListItem>, topLevelOnly: Boolean): ListsProgress {
    val scope = if (topLevelOnly) items.filter { it.parentId == null } else items
    return ListsProgress(
        done = scope.count { it.state == ListItemState.DONE },
        total = scope.size
    )
}

fun progressFraction(done: Int, total: Int): Float =
    if (total <= 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f)

fun isComplete(progress: ListsProgress): Boolean =
    progress.total > 0 && progress.done == progress.total

// Источник списка для подписи на карточке группы.
sealed interface ListSourceRef {
    object Manual : ListSourceRef
    object Unavailable : ListSourceRef
    data class FromRecording(val createdAt: Long, val confirmed: Boolean) : ListSourceRef
}

fun listSourceRef(list: VoicePlanList, recordingsById: Map<String, Recording>): ListSourceRef =
    when (list.source) {
        ListSource.MANUAL -> ListSourceRef.Manual
        ListSource.RECORDING -> {
            val recordingId = list.recordingId ?: list.id
            val recording = recordingsById[recordingId]
            if (recording == null) {
                ListSourceRef.Unavailable
            } else {
                ListSourceRef.FromRecording(recording.createdAt, recording.confirmed)
            }
        }
    }

// Подпись фрагмента пункта (откуда взят текст): MANUAL → null (без подписи).
sealed interface ItemFragment {
    object Text : ItemFragment
    data class Recording(val createdAt: Long) : ItemFragment
}

fun itemFragment(
    item: ListItem,
    list: VoicePlanList,
    recordingsById: Map<String, Recording>
): ItemFragment? {
    if (item.source == ListSource.MANUAL) return null
    val recordingId = item.recordingId ?: list.recordingId
    val recording = recordingId?.let(recordingsById::get) ?: return null
    return if (recording.confirmed) {
        ItemFragment.Text
    } else {
        ItemFragment.Recording(recording.createdAt)
    }
}