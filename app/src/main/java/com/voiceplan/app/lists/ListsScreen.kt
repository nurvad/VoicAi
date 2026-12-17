@file:OptIn(ExperimentalMaterial3Api::class)

package com.voiceplan.app.lists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.voiceplan.app.R
import com.voiceplan.app.domain.ListItem
import com.voiceplan.app.domain.ListItemState
import com.voiceplan.app.domain.ListSource
import com.voiceplan.app.domain.VoicePlanList

@Composable
fun ListsScreen(viewModel: ListViewModel) {
    val state by viewModel.state.collectAsState()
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
                            collapsedItemIds = state.collapsedItemIds,
                            onToggle = viewModel::toggleItem,
                            onToggleCollapse = viewModel::toggleCollapse
                        )
                        ListViewModel.Tab.TASKS -> TasksTab(
                            lists = state.taskLists,
                            itemsByList = state.itemsByList,
                            collapsedItemIds = state.collapsedItemIds,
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
    collapsedItemIds: Set<String>,
    onToggle: (String) -> Unit,
    onToggleCollapse: (String) -> Unit
) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(groups, key = { it.key }) { group ->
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
                        text = when (group.source) {
                            ListSource.MANUAL -> stringResource(R.string.lists_source_manual)
                            ListSource.RECORDING -> stringResource(R.string.lists_source_recording)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(
                            R.string.lists_group_progress,
                            group.openCount,
                            group.doneCount
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    group.items.filter { it.parentId == null }.forEach { item ->
                        val children = group.items.filter { it.parentId == item.id }
                        val collapsed = item.id in collapsedItemIds
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = item.state == ListItemState.DONE,
                                onCheckedChange = { onToggle(item.id) }
                            )
                            Text(
                                text = item.text,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyLarge
                            )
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
                                    Text(
                                        text = child.text,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TasksTab(
    lists: List<VoicePlanList>,
    itemsByList: Map<String, List<ListItem>>,
    collapsedItemIds: Set<String>,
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
                collapsedItemIds = collapsedItemIds,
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
    collapsedItemIds: Set<String>,
    onToggleItem: (String) -> Unit,
    onToggleCollapse: (String) -> Unit,
    onAddItem: (String) -> Unit,
    onAddSubItem: (String, String) -> Unit
) {
    var input by rememberSaveable(list.id) { mutableStateOf("") }
    var subItemParentId by remember { mutableStateOf<String?>(null) }
    val topLevel = items.filter { it.parentId == null }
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
            topLevel.forEach { item ->
                val children = items.filter { it.parentId == item.id }
                val collapsed = item.id in collapsedItemIds
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = item.state == ListItemState.DONE,
                        onCheckedChange = { onToggleItem(item.id) }
                    )
                    Text(
                        text = item.text,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge
                    )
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
                            Text(
                                text = child.text,
                                style = MaterialTheme.typography.bodyMedium
                            )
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
                            input = ""
                        }
                    },
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Text(stringResource(R.string.lists_add_item))
                }
            }
        }
    }
    val parentId = subItemParentId
    if (parentId != null) {
        TextInputDialog(
            title = stringResource(R.string.lists_add_subitem_title),
            placeholder = stringResource(R.string.lists_subitem_placeholder),
            confirm = stringResource(R.string.lists_add_subitem),
            onDismiss = { subItemParentId = null },
            onConfirm = { text ->
                onAddSubItem(parentId, text)
                subItemParentId = null
            }
        )
    }
}

@Composable
private fun TextInputDialog(
    title: String,
    placeholder: String,
    confirm: String,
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
                enabled = value.isNotBlank()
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