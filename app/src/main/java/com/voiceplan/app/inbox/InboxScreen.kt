package com.voiceplan.app.inbox

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voiceplan.app.R
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.RecordingLifecycle
import com.voiceplan.app.domain.ThoughtType

@Composable
fun InboxScreen(viewModel: InboxViewModel) {
    val state by viewModel.state.collectAsState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        OutlinedTextField(
            value = state.input,
            onValueChange = viewModel::onInputChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.inbox_input_placeholder)) }
        )
        Button(
            onClick = viewModel::capture,
            modifier = Modifier
                .padding(top = 8.dp)
                .fillMaxWidth()
        ) {
            Text(stringResource(R.string.inbox_save))
        }
        if (state.error == InboxViewModel.UiError.SAVE_FAILED) {
            Text(
                text = stringResource(R.string.inbox_error_save),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        if (state.error == InboxViewModel.UiError.LOAD_FAILED) {
            Text(
                text = stringResource(R.string.inbox_error_load),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp)
            )
            Button(
                onClick = viewModel::retry,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(stringResource(R.string.inbox_retry))
            }
        }
        if (state.records.isEmpty()) {
            Text(
                text = stringResource(R.string.inbox_empty),
                modifier = Modifier.padding(top = 16.dp),
                style = MaterialTheme.typography.bodyMedium
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .padding(top = 16.dp)
                    .weight(1f)
            ) {
                items(state.records, key = { it.id }) { record ->
                    RecordingCard(record, onConfirmClick = viewModel::requestConfirm)
                }
            }
        }
    }
    if (state.selectedConfirmId != null) {
        ConfirmDialog(
            state = state,
            onConfirm = viewModel::confirm,
            onDelete = viewModel::delete,
            onDismiss = viewModel::dismissConfirm
        )
    }
}

@Composable
private fun ConfirmDialog(
    state: InboxViewModel.UiState,
    onConfirm: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val recording = state.records.firstOrNull { it.id == state.selectedConfirmId } ?: return
    val confirmReason = RecordingLifecycle.confirmBlockReason(state.selectedOpenLinks)
    val deleteReason = RecordingLifecycle.deleteBlockReason(recording, state.selectedOpenLinks)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.confirm_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.confirm_lock),
                    fontSize = 32.sp
                )
                Text(
                    text = stringResource(R.string.confirm_warning),
                    modifier = Modifier.padding(top = 8.dp)
                )
                if (confirmReason != null) {
                    Text(
                        text = confirmReason,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                if (deleteReason != null) {
                    Text(
                        text = deleteReason,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(recording.id) },
                enabled = confirmReason == null
            ) {
                Text(stringResource(R.string.confirm_button))
            }
        },
        dismissButton = {
            Row {
                Button(
                    onClick = { onDelete(recording.id) },
                    enabled = deleteReason == null
                ) {
                    Text(stringResource(R.string.inbox_delete))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.confirm_cancel))
                }
            }
        }
    )
}

@Composable
private fun RecordingCard(record: Recording, onConfirmClick: (String) -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = record.text,
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = "${labelTitle(record.label.type)}, ${record.label.confidence}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.inbox_saved_caption),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (record.confirmed) {
                Text(
                    text = stringResource(R.string.recording_confirmed_badge),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            } else {
                Button(
                    onClick = { onConfirmClick(record.id) },
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Text(stringResource(R.string.recording_confirm))
                }
            }
        }
    }
}

@Composable
private fun labelTitle(type: ThoughtType): String = stringResource(
    when (type) {
        ThoughtType.TASK -> R.string.label_task
        ThoughtType.IDEA -> R.string.label_idea
        ThoughtType.FACT -> R.string.label_fact
        ThoughtType.LIST -> R.string.label_list
    }
)
