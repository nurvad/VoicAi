package com.voiceplan.app.lists

import com.voiceplan.app.data.ListRepository
import com.voiceplan.app.domain.ListItem
import com.voiceplan.app.domain.ListItemState
import com.voiceplan.app.domain.ListKind
import com.voiceplan.app.domain.ListSource
import com.voiceplan.app.domain.VoicePlanList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ListViewModel(
    private val repository: ListRepository,
    private val scope: CoroutineScope
) {
    enum class Tab {
        GROCERIES,
        TASKS
    }

    enum class UiError {
        LOAD_FAILED,
        ACTION_FAILED
    }

    data class GroceryGroup(
        val key: String,
        val source: ListSource,
        val listId: String? = null,
        val title: String? = null,
        val items: List<ListItem> = emptyList(),
        val openCount: Int = 0,
        val doneCount: Int = 0
    ) {
        val totalCount: Int get() = items.size
    }

    data class UiState(
        val tab: Tab = Tab.GROCERIES,
        val lists: List<VoicePlanList> = emptyList(),
        val itemsByList: Map<String, List<ListItem>> = emptyMap(),
        val collapsedItemIds: Set<String> = emptySet(),
        val error: UiError? = null
    ) {
        val taskLists: List<VoicePlanList>
            get() = lists.filter { it.kind == ListKind.TASKS }

        val groceryGroups: List<GroceryGroup>
            get() {
                val grouped = linkedMapOf<String, MutableList<ListItem>>()
                val listById = lists.associateBy { it.id }
                for (list in lists) {
                    if (list.kind != ListKind.GROCERIES) continue
                    for (item in itemsByList[list.id].orEmpty()) {
                        val key = if (item.source == ListSource.MANUAL) {
                            ListViewModel.MANUAL_GROUP_KEY
                        } else {
                            "list:${list.id}"
                        }
                        grouped.getOrPut(key) { mutableListOf() }.add(item)
                    }
                }
                return grouped.map { (key, groupItems) ->
                    val manual = key == ListViewModel.MANUAL_GROUP_KEY
                    val sourceList = if (manual) null else listById[key.removePrefix("list:")]
                    GroceryGroup(
                        key = key,
                        source = if (manual) ListSource.MANUAL else groupItems.first().source,
                        listId = sourceList?.id,
                        title = sourceList?.name,
                        items = groupItems.toList(),
                        openCount = groupItems.count { it.state == ListItemState.OPEN },
                        doneCount = groupItems.count { it.state == ListItemState.DONE }
                    )
                }
            }
    }

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        load()
    }

    fun selectTab(tab: Tab) {
        _state.update { it.copy(tab = tab) }
    }

    fun toggleCollapse(itemId: String) {
        _state.update {
            val collapsed = it.collapsedItemIds
            it.copy(
                collapsedItemIds = if (itemId in collapsed) collapsed - itemId else collapsed + itemId
            )
        }
    }

    fun retry() {
        load()
    }

    fun createList(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val kind = when (_state.value.tab) {
            Tab.GROCERIES -> ListKind.GROCERIES
            Tab.TASKS -> ListKind.TASKS
        }
        runAction { repository.addList(trimmed, kind) }
    }

    fun addItem(listId: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        runAction { repository.addItem(listId, trimmed) }
    }

    fun addSubItem(parentItemId: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        runAction { repository.addSubItem(parentItemId, trimmed) }
    }

    fun toggleItem(itemId: String) {
        runAction { repository.toggleItem(itemId) }
    }

    private fun runAction(action: suspend () -> Unit) {
        scope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = UiError.ACTION_FAILED) }
                return@launch
            }
            reload()
        }
    }

    private fun load() {
        scope.launch {
            try {
                loadData()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = UiError.LOAD_FAILED) }
            }
        }
    }

    private suspend fun reload() {
        try {
            loadData()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { it.copy(error = UiError.LOAD_FAILED) }
        }
    }

    private suspend fun loadData() {
        val lists = repository.lists()
        val itemsByList = lists.associate { it.id to repository.itemsOf(it.id) }
        _state.update { it.copy(lists = lists, itemsByList = itemsByList, error = null) }
    }

    companion object {
        const val MANUAL_GROUP_KEY = "manual"
    }
}