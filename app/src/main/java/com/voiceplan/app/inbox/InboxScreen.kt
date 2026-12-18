package com.voiceplan.app.inbox

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.voiceplan.app.R
import com.voiceplan.app.domain.ConfirmBlockReason
import com.voiceplan.app.domain.DeleteBlockReason
import com.voiceplan.app.domain.Proposal
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.RecordingLifecycle
import com.voiceplan.app.domain.Reminder
import java.util.TimeZone

@Composable
fun InboxScreen(
    viewModel: InboxViewModel,
    proposalsViewModel: ProposalViewModel,
    recordDetailViewModel: RecordDetailViewModel
) {
    val state by viewModel.state.collectAsState()
    val proposalState by proposalsViewModel.state.collectAsState()
    val detailRecord = state.detailId?.let { id -> state.records.firstOrNull { it.id == id } }
    if (state.detailId != null && detailRecord == null) {
        LaunchedEffect(state.detailId) {
            viewModel.closeDetail()
        }
    }
    val detailProposals = detailRecord
        ?.let { rec -> proposalState.proposals.filter { it.recordingId == rec.id } }
        .orEmpty()
    if (detailRecord != null) {
        LaunchedEffect(detailRecord.id, detailProposals) {
            recordDetailViewModel.load(detailRecord.id)
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        if (state.error == InboxViewModel.UiError.SAVE_FAILED) {
            Text(
                text = stringResource(R.string.inbox_error_save),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        if (state.error == InboxViewModel.UiError.ACTION_FAILED) {
            Text(
                text = stringResource(R.string.inbox_error_action),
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
        if (proposalState.error == ProposalViewModel.UiError.SAVE_FAILED) {
            Text(
                text = stringResource(R.string.proposal_error_save),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        if (proposalState.error == ProposalViewModel.UiError.ACTION_FAILED) {
            Text(
                text = stringResource(R.string.proposal_error_action),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        if (proposalState.error == ProposalViewModel.UiError.LOAD_FAILED) {
            Text(
                text = stringResource(R.string.proposal_error_load),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp)
            )
            Button(
                onClick = proposalsViewModel::retry,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(stringResource(R.string.proposal_retry))
            }
        }
        if (detailRecord != null) {
            RecordDetailScreen(
                record = detailRecord,
                proposalsViewModel = proposalsViewModel,
                recordDetailViewModel = recordDetailViewModel,
                onBack = viewModel::closeDetail,
                onCycleLabel = viewModel::cycleLabel,
                onConfirmClick = viewModel::requestConfirm,
                onDeleteClick = viewModel::requestConfirm,
                modifier = Modifier.weight(1f)
            )
        } else {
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
            val waiting = waitingCount(state.records, proposalState.proposals)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            if (waiting > 0) R.string.inbox_batch_title else R.string.inbox_batch_done_title
                        ),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (waiting > 0) {
                            pluralStringResource(R.plurals.inbox_batch_waiting, waiting, waiting)
                        } else {
                            stringResource(R.string.inbox_batch_nothing)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = proposalsViewModel::suggestMissing,
                    enabled = waiting > 0
                ) {
                    Text(stringResource(R.string.inbox_batch_run))
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val filters = listOf(
                    InboxFilter.ALL to R.string.inbox_filter_all,
                    InboxFilter.TASK to R.string.inbox_filter_task,
                    InboxFilter.IDEA to R.string.inbox_filter_idea,
                    InboxFilter.FACT to R.string.inbox_filter_fact,
                    InboxFilter.LIST to R.string.inbox_filter_list
                )
                filters.forEach { (filter, labelRes) ->
                    FilterChip(
                        selected = state.filter == filter,
                        onClick = { viewModel.setFilter(filter) },
                        label = { Text(stringResource(labelRes)) }
                    )
                }
            }
            Text(
                text = stringResource(R.string.inbox_label_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            if (state.records.isEmpty()) {
                Text(
                    text = stringResource(R.string.inbox_empty),
                    modifier = Modifier.padding(top = 16.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            } else if (state.visibleRecords.isEmpty()) {
                Text(
                    text = stringResource(R.string.inbox_filter_empty),
                    modifier = Modifier.padding(top = 16.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .padding(top = 16.dp)
                        .weight(1f)
                ) {
                    items(state.visibleRecords, key = { it.id }) { record ->
                        RecordingCard(
                            record = record,
                            allProposals = proposalState.proposals,
                            reminder = reminderFor(state.reminders, record.id),
                            onOpen = viewModel::openDetail,
                            onCycleLabel = viewModel::cycleLabel
                        )
                    }
                }
            }
        }
    }
    val selected = state.records.firstOrNull { it.id == state.selectedConfirmId }
    if (state.selectedConfirmId != null && selected == null) {
        LaunchedEffect(state.selectedConfirmId) {
            viewModel.dismissConfirm()
        }
    }
    if (selected != null) {
        ConfirmDialog(
            recording = selected,
            openLinks = state.selectedOpenLinks,
            onConfirm = viewModel::confirm,
            onDelete = viewModel::delete,
            onDismiss = viewModel::dismissConfirm
        )
    }
}

@Composable
private fun ConfirmDialog(
    recording: Recording,
    openLinks: Int,
    onConfirm: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val confirmReason = RecordingLifecycle.confirmBlockReason(openLinks)
    val deleteReason = RecordingLifecycle.deleteBlockReason(recording, openLinks)
    if (recording.confirmed) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.delete_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.delete_warning))
                    if (deleteReason != null) {
                        Text(
                            text = deleteBlockText(deleteReason),
                            color = if (deleteReason is DeleteBlockReason.OpenLinks) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { onDelete(recording.id) },
                    enabled = deleteReason == null
                ) {
                    Text(stringResource(R.string.delete_button))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.confirm_cancel))
                }
            }
        )
    } else {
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
                    Text(
                        text = recording.text,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    if (confirmReason != null) {
                        Text(
                            text = confirmBlockText(confirmReason),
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
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.confirm_cancel))
                }
            }
        )
    }
}

@Composable
private fun confirmBlockText(reason: ConfirmBlockReason): String = when (reason) {
    is ConfirmBlockReason.OpenLinks -> pluralStringResource(
        R.plurals.confirm_block_open_links,
        reason.count,
        reason.count
    )
}

@Composable
private fun deleteBlockText(reason: DeleteBlockReason): String = when (reason) {
    DeleteBlockReason.NotConfirmed -> stringResource(R.string.delete_block_not_confirmed)
    is DeleteBlockReason.OpenLinks -> pluralStringResource(
        R.plurals.delete_block_open_links,
        reason.count,
        reason.count
    )
}

@Composable
private fun RecordingCard(
    record: Recording,
    allProposals: List<Proposal>,
    reminder: Reminder?,
    onOpen: (String) -> Unit,
    onCycleLabel: (String, Boolean) -> Unit
) {
    val nowMillis = remember { System.currentTimeMillis() }
    val zone = remember { TimeZone.getDefault().toZoneId() }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clickable { onOpen(record.id) }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = record.text,
                style = MaterialTheme.typography.bodyLarge
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LabelChip(
                    record = record,
                    onCycleLabel = onCycleLabel
                )
                Text(
                    text = formatRecordTime(
                        record.createdAt,
                        nowMillis,
                        zone
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = stringResource(R.string.inbox_saved_caption),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (reminder != null) {
                Text(
                    text = stringResource(
                        R.string.inbox_reminder_meta,
                        reminderTimeText(
                            reminder.dueAtMillisZoned,
                            nowMillis,
                            reminderZone(reminder.timeZone)
                        )
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            val pendingCount = pendingProposalCount(allProposals, record.id)
            if (pendingCount > 0) {
                Text(
                    text = pluralStringResource(R.plurals.inbox_proposals_badge, pendingCount, pendingCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            if (isWaitingForAnalysis(record, allProposals)) {
                Text(
                    text = stringResource(R.string.inbox_waiting_analysis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            if (record.confirmed) {
                Text(
                    text = stringResource(R.string.recording_confirmed_badge),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}