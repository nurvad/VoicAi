@file:OptIn(ExperimentalMaterial3Api::class)

package com.voiceplan.app.lists

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.voiceplan.app.R
import com.voiceplan.app.domain.ListItem
import com.voiceplan.app.domain.ListItemState
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.VoicePlanList
import com.voiceplan.app.inbox.formatRecordTime
import java.util.TimeZone

@Composable
fun ListsScreen(viewModel: ListViewModel, onOpenRecording: (String) -> Unit = {}) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(Unit) {
        viewModel.refresh()
    }
    var showNewListDialog by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        TabRow(selectedTabIndex = if (state.tab == ListViewModel.Tab.GROCERIES) 0 else 1) {
            Tab(
                selected = state.tab == ListViewModel.Tab.GROCERIES,
                onClick = { viewModel.selectTab(ListViewModel.Tab.GROCERIES) },
                text = { Text(stringResource(R.string.lists_tab_groceries)) }
            )
            Tab(
                selected = state.tab == ListViewModel.Tab.TASKS,
                onClick = { viewModel.selectTab(ListViewModel.Tab.TASKS) },
                text = { Text(stringResource(R.string.lists_tab_tasks)) }
            )
        }
        if (state.error == ListViewModel.UiError.LOAD_FAILED) {
            Text(
                text = stringResource(R.string.lists_error_load),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp)
            )
            Button(
                onClick = viewModel::retry,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(stringResource(R.string.lists_retry))
            }
        }
        if (state.error == ListViewModel.UiError.ACTION_FAILED) {
            Text(
                text = stringResource(R.string.lists_error_action),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        val isEmpty = when (state.tab) {
            ListViewModel.Tab.GROCERIES -> state.groceryLists.isEmpty()
            ListViewModel.Tab.TASKS -> state.taskLists.isEmpty()
        }
        Box(
            modifier = Modifier
                .padding(top = 8.dp)
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (isEmpty && state.error != ListViewModel.UiError.LOAD_FAILED) {
                Column {
                    Text(
                        text = stringResource(R.string.lists_empty),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        onClick = { showNewListDialog = true },
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Text(stringResource(R.string.lists_new_list))
                    }
                }
            } else if (!isEmpty) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Button(
                        onClick = { showNewListDialog = true },
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Text(stringResource(R.string.lists_new_list))
                    }
                    when (state.tab) {
                        ListViewModel.Tab.GROCERIES -> GroceriesTab(
                            groups = state.groceryGroups,
                            lists = state.groceryLists,
                            recordingsById = state.recordingsById,
                            collapsedItemIds = state.collapsedItemIds,
                            addItemSuccessCounts = state.addItemSuccessCounts,
                            pendingAddItemTexts = state.pendingAddItemTexts,
                            onToggle = viewModel::toggleItem,
                            onToggleCollapse = viewModel::toggleCollapse,
                            onAddItem = viewModel::addItem,
                            onOpenRecording = onOpenRecording
                        )
                        ListViewModel.Tab.TASKS -> TasksTab(
                            lists = state.taskLists,
                            itemsByList = state.itemsByList,
                            recordingsById = state.recordingsById,
                            collapsedItemIds = state.collapsedItemIds,
                            addItemSuccessCounts = state.addItemSuccessCounts,
                            pendingAddItemTexts = state.pendingAddItemTexts,
                            addSubItemSuccessCounts = state.addSubItemSuccessCounts,
                            pendingAddSubItemTexts = state.pendingAddSubItemTexts,
                            onToggleItem = viewModel::toggleItem,
                            onToggleCollapse = viewModel::toggleCollapse,
                            onAddItem = viewModel::addItem,
                            onAddSubItem = viewModel::addSubItem
                        )
                    }
                }
            }
        }
    }
    if (showNewListDialog) {
        TextInputDialog(
            title = stringResource(R.string.lists_new_list_title),
            placeholder = stringResource(R.string.lists_new_list_name),
            confirm = stringResource(R.string.lists_create),
            onDismiss = { showNewListDialog = false },
            onConfirm = { name ->
                viewModel.createList(name)
                showNewListDialog = false
            }
        )
    }
}

@Composable
private fun GroceriesTab(
    groups: List<ListViewModel.GroceryGroup>,
    lists: List<VoicePlanList>,
    recordingsById: Map<String, Recording>,
    collapsedItemIds: Set<String>,
    addItemSuccessCounts: Map<String, Int>,
    pendingAddItemTexts: Map<String, String>,
    onToggle: (String) -> Unit,
    onToggleCollapse: (String) -> Unit,
    onAddItem: (String, String) -> Unit,
    onOpenRecording: (String) -> Unit
) {
    val totalProgress = groups.fold(ListsProgress(0, 0)) { acc, group ->
        val progress = progressFor(group.items, topLevelOnly = false)
        ListsProgress(acc.done + progress.done, acc.total + progress.total)
    }
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item(key = "total") {
            TotalBlock(totalProgress)
        }
        items(groups, key = { it.key }) { group ->
            lists.firstOrNull { it.id == group.listId }?.let { list ->
                GroceryGroupCard(
                    group = group,
                    list = list,
                    recordingsById = recordingsById,
                    collapsedItemIds = collapsedItemIds,
                    addItemSuccessCounts = addItemSuccessCounts,
                    pendingAddItemTexts = pendingAddItemTexts,
                    onToggle = onToggle,
                    onToggleCollapse = onToggleCollapse,
                    onAddItem = { text -> onAddItem(group.listId, text) },
                    onOpenRecording = onOpenRecording
                )
            }
        }
    }
}

@Composable
private fun TotalBlock(progress: ListsProgress) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.lists_total_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = stringResource(
                        R.string.lists_progress_ratio,
                        progress.done,
                        progress.total
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            ProgressBar(
                fraction = progressFraction(progress.done, progress.total),
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun GroceryGroupCard(
    group: ListViewModel.GroceryGroup,
    list: VoicePlanList,
    recordingsById: Map<String, Recording>,
    collapsedItemIds: Set<String>,
    addItemSuccessCounts: Map<String, Int>,
    pendingAddItemTexts: Map<String, String>,
    onToggle: (String) -> Unit,
    onToggleCollapse: (String) -> Unit,
    onAddItem: (String) -> Unit,
    onOpenRecording: (String) -> Unit
) {
    var input by rememberSaveable(group.listId) { mutableStateOf("") }
    val addCount = addItemSuccessCounts[group.listId] ?: 0
    var lastAddCount by rememberSaveable(group.listId) { mutableStateOf(addCount) }
    LaunchedEffect(addCount) {
        if (addCount != lastAddCount) {
            input = ""
            lastAddCount = addCount
        }
    }
    val progress = progressFor(group.items, topLevelOnly = false)
    val source = listSourceRef(list, recordingsById)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = if (group.title.isBlank()) {
                    stringResource(R.string.lists_unnamed)
                } else {
                    group.title
                },
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = sourceText(list, recordingsById),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(
                    R.string.lists_group_progress,
                    progress.open,
                    progress.done
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            ProgressBar(
                fraction = progressFraction(progress.done, progress.total),
                modifier = Modifier.padding(top = 4.dp)
            )
            group.items.filter { it.parentId == null }.forEach { item ->
                val children = group.items.filter { it.parentId == item.id }
                val collapsed = item.id in collapsedItemIds
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = item.state == ListItemState.DONE,
                        onCheckedChange = { onToggle(item.id) }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.text,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        fragmentLabel(item, list, recordingsById)?.let { fragment ->
                            Text(
                                text = fragment,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (children.isNotEmpty()) {
                        TextButton(onClick = { onToggleCollapse(item.id) }) {
                            Text(
                                stringResource(
                                    if (collapsed) R.string.lists_expand
                                    else R.string.lists_collapse
                                )
                            )
                        }
                    }
                }
                if (!collapsed) {
                    children.forEach { child ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 24.dp)
                        ) {
                            Checkbox(
                                checked = child.state == ListItemState.DONE,
                                onCheckedChange = { onToggle(child.id) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = child.text,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                fragmentLabel(child, list, recordingsById)?.let { fragment ->
                                    Text(
                                        text = fragment,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (isComplete(progress)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.lists_all_bought),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    if (source is ListSourceRef.FromRecording) {
                        val recordingId = list.recordingId
                        if (recordingId != null) {
                            TextButton(onClick = { onOpenRecording(recordingId) }) {
                                Text(stringResource(R.string.lists_back_to_source))
                            }
                        }
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(stringResource(R.string.lists_item_placeholder)) }
                )
                Button(
                    onClick = {
                        val text = input.trim()
                        if (text.isNotEmpty()) {
                            onAddItem(text)
                        }
                    },
                    enabled = pendingAddItemTexts[group.listId] == null,
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Text(stringResource(R.string.lists_add_item))
                }
            }
        }
    }
}

@Composable
private fun ProgressBar(fraction: Float, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (fraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
private fun sourceText(list: VoicePlanList, recordingsById: Map<String, Recording>): String {
    val now = remember { System.currentTimeMillis() }
    val zone = remember { TimeZone.getDefault().toZoneId() }
    return when (val source = listSourceRef(list, recordingsById)) {
        ListSourceRef.Manual -> stringResource(R.string.lists_source_manual)
        ListSourceRef.Unavailable -> stringResource(R.string.lists_source_unavailable)
        is ListSourceRef.FromRecording -> {
            val time = formatRecordTime(source.createdAt, now, zone)
            if (source.confirmed) {
                stringResource(R.string.lists_source_from_text, time)
            } else {
                stringResource(R.string.lists_source_from_recording, time)
            }
        }
    }
}

@Composable
private fun fragmentLabel(
    item: ListItem,
    list: VoicePlanList,
    recordingsById: Map<String, Recording>
): String? {
    val now = remember { System.currentTimeMillis() }
    val zone = remember { TimeZone.getDefault().toZoneId() }
    return when (val fragment = itemFragment(item, list, recordingsById)) {
        null -> null
        ItemFragment.Text -> stringResource(R.string.lists_frag_text)
        is ItemFragment.Recording -> stringResource(
            R.string.lists_frag_recording,
            formatRecordTime(fragment.createdAt, now, zone)
        )
    }
}

@Composable
private fun TasksTab(
    lists: List<VoicePlanList>,
    itemsByList: Map<String, List<ListItem>>,
    recordingsById: Map<String, Recording>,
    collapsedItemIds: Set<String>,
    addItemSuccessCounts: Map<String, Int>,
    pendingAddItemTexts: Map<String, String>,
    addSubItemSuccessCounts: Map<String, Int>,
    pendingAddSubItemTexts: Map<String, String>,
    onToggleItem: (String) -> Unit,
    onToggleCollapse: (String) -> Unit,
    onAddItem: (String, String) -> Unit,
    onAddSubItem: (String, String) -> Unit
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(lists, key = { it.id }) { list ->
            TaskListCard(
                list = list,
                items = itemsByList[list.id].orEmpty(),
                recordingsById = recordingsById,
                collapsedItemIds = collapsedItemIds,
                addItemSuccessCounts = addItemSuccessCounts,
                pendingAddItemTexts = pendingAddItemTexts,
                addSubItemSuccessCounts = addSubItemSuccessCounts,
                pendingAddSubItemTexts = pendingAddSubItemTexts,
                onToggleItem = onToggleItem,
                onToggleCollapse = onToggleCollapse,
                onAddItem = { text -> onAddItem(list.id, text) },
                onAddSubItem = onAddSubItem
            )
        }
    }
}

@Composable
private fun TaskListCard(
    list: VoicePlanList,
    items: List<ListItem>,
    recordingsById: Map<String, Recording>,
    collapsedItemIds: Set<String>,
    addItemSuccessCounts: Map<String, Int>,
    pendingAddItemTexts: Map<String, String>,
    addSubItemSuccessCounts: Map<String, Int>,
    pendingAddSubItemTexts: Map<String, String>,
    onToggleItem: (String) -> Unit,
    onToggleCollapse: (String) -> Unit,
    onAddItem: (String) -> Unit,
    onAddSubItem: (String, String) -> Unit
) {
    var input by rememberSaveable(list.id) { mutableStateOf("") }
    val addCount = addItemSuccessCounts[list.id] ?: 0
    var lastAddCount by rememberSaveable(list.id) { mutableStateOf(addCount) }
    LaunchedEffect(addCount) {
        if (addCount != lastAddCount) {
            input = ""
            lastAddCount = addCount
        }
    }
    var subItemParentId by remember { mutableStateOf<String?>(null) }
    val topLevel = items.filter { it.parentId == null }
    val progress = progressFor(items, topLevelOnly = true)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = if (list.name.isBlank()) {
                    stringResource(R.string.lists_unnamed)
                } else {
                    list.name
                },
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = sourceText(list, recordingsById),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(
                    R.string.lists_group_progress,
                    progress.open,
                    progress.done
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            topLevel.forEach { item ->
                val children = items.filter { it.parentId == item.id }
                val collapsed = item.id in collapsedItemIds
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = item.state == ListItemState.DONE,
                        onCheckedChange = { onToggleItem(item.id) }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.text,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        fragmentLabel(item, list, recordingsById)?.let { fragment ->
                            Text(
                                text = fragment,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (children.isNotEmpty()) {
                        TextButton(onClick = { onToggleCollapse(item.id) }) {
                            Text(
                                stringResource(
                                    if (collapsed) R.string.lists_expand else R.string.lists_collapse
                                )
                            )
                        }
                    }
                }
                if (!collapsed) {
                    children.forEach { child ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 24.dp)
                        ) {
                            Checkbox(
                                checked = child.state == ListItemState.DONE,
                                onCheckedChange = { onToggleItem(child.id) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = child.text,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                fragmentLabel(child, list, recordingsById)?.let { fragment ->
                                    Text(
                                        text = fragment,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(onClick = { subItemParentId = item.id }) {
                        Text(stringResource(R.string.lists_add_subitem))
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(stringResource(R.string.lists_item_placeholder)) }
                )
                Button(
                    onClick = {
                        if (input.isNotBlank()) {
                            onAddItem(input)
                        }
                    },
                    enabled = pendingAddItemTexts[list.id] == null,
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Text(stringResource(R.string.lists_add_item))
                }
            }
        }
    }
    val parentId = subItemParentId
    if (parentId != null) {
        val subCount = addSubItemSuccessCounts[parentId] ?: 0
        var lastSubCount by remember(parentId) { mutableStateOf(subCount) }
        LaunchedEffect(parentId, subCount) {
            if (subCount != lastSubCount) {
                lastSubCount = subCount
                subItemParentId = null
            }
        }
        TextInputDialog(
            title = stringResource(R.string.lists_add_subitem_title),
            placeholder = stringResource(R.string.lists_subitem_placeholder),
            confirm = stringResource(R.string.lists_add_subitem),
            confirmEnabled = pendingAddSubItemTexts[parentId] == null,
            onDismiss = { subItemParentId = null },
            onConfirm = { text ->
                onAddSubItem(parentId, text)
            }
        )
    }
}

@Composable
private fun TextInputDialog(
    title: String,
    placeholder: String,
    confirm: String,
    confirmEnabled: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                placeholder = { Text(placeholder) }
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(value) },
                enabled = value.isNotBlank() && confirmEnabled
            ) {
                Text(confirm)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.lists_cancel))
            }
        }
    )
}