package com.voiceplan.app.inbox

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.voiceplan.app.R
import com.voiceplan.app.domain.Recording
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
                    RecordingCard(record)
                }
            }
        }
    }
}

@Composable
private fun RecordingCard(record: Recording) {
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
