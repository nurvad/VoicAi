package com.voiceplan.app.lists

import com.voiceplan.app.data.InboxRepository
import com.voiceplan.app.data.ListRepository
import com.voiceplan.app.domain.ListItem
import com.voiceplan.app.domain.ListItemState
import com.voiceplan.app.domain.ListKind
import com.voiceplan.app.domain.ListSource
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.VoicePlanList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ListViewModel(
    private val repository: ListRepository,
    private val scope: CoroutineScope,
    private val inboxRepository: InboxRepository? = null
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
        val listId: String,
        val title: String,
        val items: List<ListItem> = emptyList(),
        val openCount: Int = 0,
        val doneCount: Int = 0
    ) {
        val totalCount: Int get() = items.size
    }

    /*
     * Состояние «Списков». Счётчики успеха и pending-тексты аддитивных действий
     * хранятся по карточкам: addItem — ключ listId, addSubItem — ключ parentItemId.
     * Успех или ожидание в одной карточке не сбрасывает черновик другой;
     * load()/reload()/refresh() эти поля не сбрасывают (copy).
     */
    data class UiState(
        val tab: Tab = Tab.GROCERIES,
        val lists: List<VoicePlanList> = emptyList(),
        val itemsByList: Map<String, List<ListItem>> = emptyMap(),
        val collapsedItemIds: Set<String> = emptySet(),
        val error: UiError? = null,
        val recordingsById: Map<String, Recording> = emptyMap(),
        val addItemSuccessCounts: Map<String, Int> = emptyMap(),
        val addSubItemSuccessCounts: Map<String, Int> = emptyMap(),
        val pendingAddItemTexts: Map<String, String> = emptyMap(),
        val pendingAddSubItemTexts: Map<String, String> = emptyMap()
    ) {
        val taskLists: List<VoicePlanList>
            get() = lists.filter { it.kind == ListKind.TASKS }

        val groceryLists: List<VoicePlanList>
            get() = lists.filter { it.kind == ListKind.GROCERIES }

        val groceryGroups: List<GroceryGroup>
            get() = groceryLists.map { list ->
                val items = itemsByList[list.id].orEmpty()
                    .sortedWith(compareBy({ it.position }, { it.id }))
                GroceryGroup(
                    key = "list:${list.id}",
                    source = list.source,
                    listId = list.id,
                    title = list.name,
                    items = items,
                    openCount = items.count { it.state == ListItemState.OPEN },
                    doneCount = items.count { it.state == ListItemState.DONE }
                )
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

    /*
     * Перечитать списки/пункты/записи при входе на вкладку (напр. после действий
     * на других экранах). Вкладка tab, collapsedItemIds, счётчики успеха и
     * pending-тексты не сбрасываются; ошибки как в load() (успех снимает
     * LOAD_FAILED, сбой даёт LOAD_FAILED; CancellationException пробрасывается).
     * При первом входе получится двойное чтение:
     * init { load() } + LaunchedEffect(Unit) refresh().
     */
    fun refresh() {
        load()
    }

    fun createList(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val kind = when (_state.value.tab) {
            Tab.GROCERIES -> ListKind.GROCERIES
            Tab.TASKS -> ListKind.TASKS
        }
        runAction(action = { repository.addList(trimmed, kind) })
    }

    fun addItem(listId: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        if (_state.value.pendingAddItemTexts[listId] == trimmed) return
        runAction(
            action = { repository.addItem(listId, trimmed) },
            onStart = {
                it.copy(pendingAddItemTexts = it.pendingAddItemTexts + (listId to trimmed))
            },
            onSuccess = {
                _state.update {
                    it.copy(
                        addItemSuccessCounts = it.addItemSuccessCounts +
                            (listId to ((it.addItemSuccessCounts[listId] ?: 0) + 1))
                    )
                }
            },
            onFinally = {
                if (it.pendingAddItemTexts[listId] == trimmed) {
                    it.copy(pendingAddItemTexts = it.pendingAddItemTexts - listId)
                } else {
                    it
                }
            }
        )
    }

    fun addSubItem(parentItemId: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        if (_state.value.pendingAddSubItemTexts[parentItemId] == trimmed) return
        runAction(
            action = { repository.addSubItem(parentItemId, trimmed) },
            onStart = {
                it.copy(
                    pendingAddSubItemTexts =
                        it.pendingAddSubItemTexts + (parentItemId to trimmed)
                )
            },
            onSuccess = {
                _state.update {
                    it.copy(
                        addSubItemSuccessCounts = it.addSubItemSuccessCounts +
                            (parentItemId to ((it.addSubItemSuccessCounts[parentItemId] ?: 0) + 1))
                    )
                }
            },
            onFinally = {
                if (it.pendingAddSubItemTexts[parentItemId] == trimmed) {
                    it.copy(pendingAddSubItemTexts = it.pendingAddSubItemTexts - parentItemId)
                } else {
                    it
                }
            }
        )
    }

    fun toggleItem(itemId: String) {
        runAction(action = { repository.toggleItem(itemId) })
    }

    private fun runAction(
        action: suspend () -> Unit,
        onStart: (UiState) -> UiState = { it },
        onSuccess: () -> Unit = {},
        onFinally: (UiState) -> UiState = { it }
    ) {
        _state.update { state ->
            val cleared =
                if (state.error == UiError.ACTION_FAILED) state.copy(error = null) else state
            onStart(cleared)
        }
        scope.launch {
            try {
                try {
                    action()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _state.update {
                        if (it.error != UiError.LOAD_FAILED) it.copy(error = UiError.ACTION_FAILED) else it
                    }
                    return@launch
                }
                onSuccess()
                reload()
            } finally {
                _state.update(onFinally)
            }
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
        val recordingsById = loadRecordings()
        _state.update {
            it.copy(
                lists = lists,
                itemsByList = itemsByList,
                recordingsById = recordingsById,
                error = null
            )
        }
    }

    // Записи для подписи источника/фрагмента. Сбой их загрузки не валит списки
    // и не ставит ошибку — карта просто пустая.
    private suspend fun loadRecordings(): Map<String, Recording> {
        val repo = inboxRepository ?: return emptyMap()
        return try {
            repo.all().associateBy { it.id }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyMap()
        }
    }
}