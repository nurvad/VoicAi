package com.voiceplan.app.inbox

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.voiceplan.app.R
import com.voiceplan.app.domain.ListItem
import com.voiceplan.app.domain.ListItemState
import com.voiceplan.app.domain.Proposal
import com.voiceplan.app.domain.ProposalStatus
import com.voiceplan.app.domain.ProposalType
import com.voiceplan.app.domain.Recording
import com.voiceplan.app.domain.ReminderMethod
import com.voiceplan.app.domain.ReminderState
import com.voiceplan.app.domain.ThoughtType
import java.time.ZoneId
import java.util.TimeZone
import kotlin.math.abs

// Секция «Обязательство» отложена (#27-F) и здесь не отображается.

@Composable
internal fun RecordDetailScreen(
    record: Recording,
    proposalsViewModel: ProposalViewModel,
    recordDetailViewModel: RecordDetailViewModel,
    onBack: () -> Unit,
    onCycleLabel: (String, Boolean) -> Unit,
    onConfirmClick: (String) -> Unit,
    onDeleteClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val proposalState by proposalsViewModel.state.collectAsState()
    val detailState by recordDetailViewModel.state.collectAsState()
    val recordProposals = proposalState.proposals.filter { it.recordingId == record.id }
    val nowMillis = remember { System.currentTimeMillis() }
    val zone = remember { TimeZone.getDefault().toZoneId() }

    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(top = 8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onBack) {
                Text(stringResource(R.string.detail_back))
            }
        }
        Text(
            text = formatRecordTime(
                record.createdAt,
                nowMillis,
                zone
            ) + " · " + stringResource(
                if (record.confirmed) R.string.detail_status_confirmed
                else R.string.detail_status_on_device
            ),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = shortTitle(record.text),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(top = 4.dp)
        )
        LabelChip(
            record = record,
            onCycleLabel = onCycleLabel,
            modifier = Modifier.padding(top = 8.dp)
        )

        SectionTitle(stringResource(R.string.detail_section_text))
        Text(
            text = record.text,
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            text = stringResource(
                if (record.confirmed) R.string.detail_text_confirmed_note
                else R.string.detail_text_local_note
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )

        val showProposalsSection = !record.confirmed || recordProposals.isNotEmpty()
        if (showProposalsSection) {
            SectionTitle(stringResource(R.string.detail_section_proposals))
            Text(
                text = stringResource(R.string.proposal_signature),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            if (recordProposals.isEmpty()) {
                Text(
                    text = stringResource(R.string.detail_no_proposals),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            } else {
                ProposalsPanel(
                    proposals = recordProposals,
                    confirmed = record.confirmed,
                    onAccept = proposalsViewModel::accept,
                    onReject = proposalsViewModel::reject,
                    onRevert = proposalsViewModel::revert
                )
            }
            if (!record.confirmed) {
                OutlinedButton(
                    onClick = { proposalsViewModel.suggest(record.id) },
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Text(stringResource(R.string.inbox_propose))
                }
            }
        }

        val detailMatches = detailState.recordingId == record.id
        val detailLists = if (detailMatches) detailState.lists else emptyList()
        val detailError = if (detailMatches) detailState.error else null
        if (detailLists.isNotEmpty() || detailError != null) {
            SectionTitle(stringResource(R.string.detail_section_lists))
            if (detailError == RecordDetailViewModel.UiError.LOAD_FAILED) {
                Text(
                    text = stringResource(R.string.lists_error_load),
                    color = MaterialTheme.colorScheme.error
                )
                Button(
                    onClick = recordDetailViewModel::retry,
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text(stringResource(R.string.lists_retry))
                }
            }
            if (detailError == RecordDetailViewModel.UiError.ACTION_FAILED) {
                Text(
                    text = stringResource(R.string.lists_error_action),
                    color = MaterialTheme.colorScheme.error
                )
            }
            detailLists.forEach { list ->
                val items = detailState.itemsByList[list.id].orEmpty()
                val topItems = items.filter { it.parentId == null }
                val doneCount = items.count { it.state == ListItemState.DONE }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Text(
                        text = list.name.ifBlank { stringResource(R.string.lists_unnamed) },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = stringResource(R.string.detail_list_progress, doneCount, items.size),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                topItems.forEach { item ->
                    ListItemRow(item = item, onToggle = recordDetailViewModel::toggleItem)
                    items.filter { it.parentId == item.id }.forEach { sub ->
                        ListItemRow(
                            item = sub,
                            onToggle = recordDetailViewModel::toggleItem,
                            indent = true
                        )
                    }
                }
            }
        }

        val detailReminders = if (detailState.recordingId == record.id) {
            detailState.reminders
        } else {
            emptyList()
        }
        if (detailReminders.isNotEmpty()) {
            SectionTitle(stringResource(R.string.detail_section_reminder))
            detailReminders.forEach { reminder ->
                Text(
                    text = stringResource(
                        R.string.detail_reminder_due,
                        reminderTimeText(
                            reminder.dueAtMillisZoned,
                            nowMillis,
                            reminderZone(reminder.timeZone)
                        )
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Text(
                    text = stringResource(
                        when (reminder.state) {
                            ReminderState.SUGGESTED -> R.string.reminders_state_suggested
                            ReminderState.SET -> R.string.reminders_state_set
                            ReminderState.FIRED -> R.string.reminders_state_fired
                            ReminderState.DONE -> R.string.reminders_state_done
                            ReminderState.CANCELLED -> R.string.reminders_state_cancelled
                        }
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (reminder.method == ReminderMethod.CRITICAL) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }

        if (record.confirmed) {
            Text(
                text = stringResource(R.string.detail_confirmed_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp)
            )
            Button(
                onClick = { onDeleteClick(record.id) },
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(stringResource(R.string.inbox_delete))
            }
        } else {
            Button(
                onClick = { onConfirmClick(record.id) },
                modifier = Modifier.padding(top = 16.dp)
            ) {
                Text(stringResource(R.string.recording_confirm))
            }
        }
    }
}

@Composable
internal fun LabelChip(
    record: Recording,
    onCycleLabel: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Text(
        text = "${labelTitle(record.label.type)}, ${record.label.confidence}%",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.pointerInput(record.id) {
            var total = 0f
            detectHorizontalDragGestures(
                onDragStart = { total = 0f },
                onDragEnd = {
                    if (abs(total) >= 24.dp.toPx()) {
                        onCycleLabel(record.id, total > 0f)
                    }
                    total = 0f
                },
                onDragCancel = { total = 0f },
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    total += dragAmount
                }
            )
        }
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 16.dp)
    )
}

@Composable
private fun ListItemRow(
    item: ListItem,
    onToggle: (String) -> Unit,
    indent: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (indent) 24.dp else 0.dp, top = 4.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        Checkbox(
            checked = item.state == ListItemState.DONE,
            onCheckedChange = { onToggle(item.id) }
        )
        Text(text = item.text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
internal fun ProposalsPanel(
    proposals: List<Proposal>,
    confirmed: Boolean,
    onAccept: (String) -> Unit,
    onReject: (String) -> Unit,
    onRevert: (String) -> Unit
) {
    Column(modifier = Modifier.padding(top = 8.dp)) {
        proposals.forEach { proposal ->
            val extra = if (proposal.type == ProposalType.LIST && proposal.items.isNotEmpty()) {
                " · " + stringResource(R.string.proposal_items_count, proposal.items.size)
            } else {
                ""
            }
            Text(
                text = proposal.name + extra,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
            if (proposal.type == ProposalType.LIST && proposal.items.isNotEmpty()) {
                proposal.items.forEach { item ->
                    Text(
                        text = "• $item",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
            when (proposal.status) {
                ProposalStatus.PENDING -> if (!confirmed) {
                    Row(modifier = Modifier.padding(top = 4.dp)) {
                        Button(
                            onClick = { onAccept(proposal.id) },
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Text(stringResource(R.string.proposal_accept))
                        }
                        OutlinedButton(onClick = { onReject(proposal.id) }) {
                            Text(stringResource(R.string.proposal_reject))
                        }
                    }
                }
                ProposalStatus.ACCEPTED -> Row(modifier = Modifier.padding(top = 4.dp)) {
                    Text(
                        text = stringResource(R.string.proposal_status_accepted),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 12.dp, top = 8.dp)
                    )
                    if (!confirmed) {
                        OutlinedButton(onClick = { onRevert(proposal.id) }) {
                            Text(stringResource(R.string.proposal_revert))
                        }
                    }
                }
                ProposalStatus.REJECTED -> Text(
                    text = stringResource(R.string.proposal_status_rejected),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
internal fun reminderTimeText(dueMillis: Long, nowMillis: Long, zone: ZoneId): String =
    when (val label = formatReminderTime(dueMillis, nowMillis, zone)) {
        is ReminderTimeLabel.Today -> stringResource(R.string.reminder_time_today, label.time)
        is ReminderTimeLabel.Tomorrow -> stringResource(R.string.reminder_time_tomorrow, label.time)
        is ReminderTimeLabel.Date -> stringResource(
            R.string.reminder_time_date,
            label.date,
            label.time
        )
    }

@Composable
internal fun labelTitle(type: ThoughtType): String = stringResource(
    when (type) {
        ThoughtType.TASK -> R.string.label_task
        ThoughtType.IDEA -> R.string.label_idea
        ThoughtType.FACT -> R.string.label_fact
        ThoughtType.LIST -> R.string.label_list
    }
)