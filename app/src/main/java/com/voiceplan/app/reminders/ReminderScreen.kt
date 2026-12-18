@file:OptIn(ExperimentalMaterial3Api::class)

package com.voiceplan.app.reminders

import android.Manifest
import android.app.AlarmManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.voiceplan.app.R
import com.voiceplan.app.domain.Reminder
import com.voiceplan.app.domain.ReminderJournal
import com.voiceplan.app.domain.ReminderMethod
import com.voiceplan.app.domain.ReminderState
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.TimeZone

@Composable
fun ReminderScreen(
    viewModel: ReminderViewModel,
    focusReminderId: String? = null,
    onFocusConsumed: () -> Unit = {}
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var canScheduleExact by remember { mutableStateOf(context.canScheduleExactAlarms()) }
    var waitingSettings by remember { mutableStateOf(false) }
    var settingsError by remember { mutableStateOf(false) }
    var highlightedId by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val zone: ZoneId = remember { TimeZone.getDefault().toZoneId() }
    val defaultDue = remember { LocalDateTime.now(zone).plusHours(1) }
    val defaultDateMillis = remember {
        // DatePickerState оперирует UTC-миллисами начала суток: дату переводим через UTC.
        defaultDue.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* результат запроса разрешения уведомлений */ }

    LaunchedEffect(Unit) {
        viewModel.refresh()
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canScheduleExact = context.canScheduleExactAlarms()
                if (waitingSettings) {
                    waitingSettings = false
                    viewModel.resume()
                } else {
                    viewModel.refresh()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var text by rememberSaveable { mutableStateOf("") }
    var dateMillis by rememberSaveable { mutableStateOf(defaultDateMillis) }
    var hour by rememberSaveable { mutableStateOf(defaultDue.hour) }
    var minute by rememberSaveable { mutableStateOf(defaultDue.minute) }
    var method by rememberSaveable { mutableStateOf(ReminderMethod.ROUTINE) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var lastCreatedCount by rememberSaveable { mutableStateOf(state.createdCount) }
    var editingReminder by remember { mutableStateOf<Reminder?>(null) }
    var editText by rememberSaveable { mutableStateOf("") }
    var editDateMillis by rememberSaveable { mutableStateOf(defaultDateMillis) }
    var editHour by rememberSaveable { mutableStateOf(defaultDue.hour) }
    var editMinute by rememberSaveable { mutableStateOf(defaultDue.minute) }
    var editMethod by rememberSaveable { mutableStateOf(ReminderMethod.ROUTINE) }
    var editShowDatePicker by remember { mutableStateOf(false) }
    var editShowTimePicker by remember { mutableStateOf(false) }
    var lastEditedCount by rememberSaveable { mutableStateOf(state.editedCount) }

    LaunchedEffect(state.editedCount) {
        if (state.editedCount != lastEditedCount) {
            lastEditedCount = state.editedCount
            editingReminder = null
        }
    }

    LaunchedEffect(state.createdCount) {
        if (state.createdCount != lastCreatedCount) {
            text = ""
            lastCreatedCount = state.createdCount
        }
    }

    LaunchedEffect(focusReminderId, state.reminders) {
        val id = focusReminderId ?: return@LaunchedEffect
        val index = state.reminders.indexOfFirst { it.id == id }
        if (index >= 0) {
            listState.scrollToItem(index)
            highlightedId = id
            onFocusConsumed()
        } else if (state.reminders.isNotEmpty()) {
            onFocusConsumed()
        }
    }

    LaunchedEffect(highlightedId) {
        val id = highlightedId ?: return@LaunchedEffect
        kotlinx.coroutines.delay(1500L)
        if (highlightedId == id) highlightedId = null
    }

    val date = remember(dateMillis) {
        Instant.ofEpochMilli(dateMillis).atZone(ZoneOffset.UTC).toLocalDate()
    }
    val dueAtMillis = remember(date, hour, minute, zone) {
        LocalDateTime.of(date, LocalTime.of(hour, minute))
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
    }

    val editDate = remember(editDateMillis) {
        Instant.ofEpochMilli(editDateMillis).atZone(ZoneOffset.UTC).toLocalDate()
    }
    val editDueAtMillis = remember(editDate, editHour, editMinute, zone) {
        LocalDateTime.of(editDate, LocalTime.of(editHour, editMinute))
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(R.string.reminders_new),
            style = MaterialTheme.typography.titleMedium
        )
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            placeholder = { Text(stringResource(R.string.reminders_text_placeholder)) }
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.weight(1f)
            ) {
                Text(date.format(DATE_FORMAT) + " · " + stringResource(R.string.reminders_date))
            }
            OutlinedButton(
                onClick = { showTimePicker = true },
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    LocalTime.of(hour, minute).format(TIME_FORMAT) + " · " +
                        stringResource(R.string.reminders_time)
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = method == ReminderMethod.CRITICAL,
                onClick = { method = ReminderMethod.CRITICAL },
                label = { Text(stringResource(R.string.reminders_method_critical)) }
            )
            FilterChip(
                selected = method == ReminderMethod.ROUTINE,
                onClick = { method = ReminderMethod.ROUTINE },
                label = { Text(stringResource(R.string.reminders_method_routine)) }
            )
        }
        Button(
            onClick = {
                viewModel.create(text, dueAtMillis, zone.id, method)
            },
            enabled = text.isNotBlank(),
            modifier = Modifier.padding(top = 8.dp)
        ) {
            Text(stringResource(R.string.reminders_add))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(
                    R.string.reminders_exact_status,
                    if (canScheduleExact) {
                        stringResource(R.string.reminders_exact_value_exact)
                    } else {
                        stringResource(R.string.reminders_exact_value_simplified)
                    }
                ),
                style = MaterialTheme.typography.bodySmall
            )
            if (!canScheduleExact) {
                OutlinedButton(
                    onClick = {
                        waitingSettings = true
                        settingsError = false
                        try {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                    Uri.parse("package:${context.packageName}")
                                )
                            )
                        } catch (e: ActivityNotFoundException) {
                            waitingSettings = false
                            settingsError = true
                        }
                    }
                ) {
                    Text(stringResource(R.string.reminders_exact_settings_button))
                }
            }
        }
        if (settingsError) {
            Text(
                text = stringResource(R.string.reminders_exact_settings_error),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        if (!canScheduleExact) {
            Text(
                text = stringResource(R.string.reminders_critical_inexact_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        if (state.validationError == ReminderViewModel.ValidationError.PAST_DUE) {
            Text(
                text = stringResource(R.string.reminders_validation_past),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        if (state.error == ReminderViewModel.UiError.LOAD_FAILED) {
            Text(
                text = stringResource(R.string.reminders_error_load),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp)
            )
            Button(
                onClick = viewModel::retry,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(stringResource(R.string.reminders_retry))
            }
        }
        if (state.error == ReminderViewModel.UiError.SAVE_FAILED) {
            Text(
                text = stringResource(R.string.reminders_error_save),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        if (state.error == ReminderViewModel.UiError.ACTION_FAILED) {
            Text(
                text = stringResource(R.string.reminders_error_action),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        if (state.reminders.isEmpty()) {
            Text(
                text = stringResource(R.string.reminders_empty),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 16.dp)
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .padding(top = 8.dp)
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                items(state.reminders, key = { it.id }) { reminder ->
                    ReminderCard(
                        reminder = reminder,
                        highlighted = highlightedId == reminder.id,
                        onComplete = { viewModel.complete(reminder.id) },
                        onCancel = { viewModel.cancel(reminder.id) },
                        onEdit = {
                            val localDue = Instant.ofEpochMilli(reminder.dueAtMillisZoned)
                                .atZone(zone)
                                .toLocalDateTime()
                            editText = reminder.text
                            editDateMillis = localDue.toLocalDate()
                                .atStartOfDay(ZoneOffset.UTC)
                                .toInstant()
                                .toEpochMilli()
                            editHour = localDue.hour
                            editMinute = localDue.minute
                            editMethod = reminder.method
                            editingReminder = reminder
                        }
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { dateMillis = it }
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.reminders_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.reminders_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = hour,
            initialMinute = minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(stringResource(R.string.reminders_time)) },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        hour = timePickerState.hour
                        minute = timePickerState.minute
                        showTimePicker = false
                    }
                ) {
                    Text(stringResource(R.string.reminders_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(stringResource(R.string.reminders_cancel))
                }
            }
        )
    }

    val editing = editingReminder
    if (editing != null) {
        AlertDialog(
            onDismissRequest = { editingReminder = null },
            title = { Text(stringResource(R.string.reminders_edit_title)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = editText,
                        onValueChange = { editText = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(stringResource(R.string.reminders_text_placeholder)) }
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { editShowDatePicker = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(editDate.format(DATE_FORMAT) + " · " + stringResource(R.string.reminders_date))
                        }
                        OutlinedButton(
                            onClick = { editShowTimePicker = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                LocalTime.of(editHour, editMinute).format(TIME_FORMAT) + " · " +
                                    stringResource(R.string.reminders_time)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = editMethod == ReminderMethod.CRITICAL,
                            onClick = { editMethod = ReminderMethod.CRITICAL },
                            label = { Text(stringResource(R.string.reminders_method_critical)) }
                        )
                        FilterChip(
                            selected = editMethod == ReminderMethod.ROUTINE,
                            onClick = { editMethod = ReminderMethod.ROUTINE },
                            label = { Text(stringResource(R.string.reminders_method_routine)) }
                        )
                    }
                    if (state.validationError == ReminderViewModel.ValidationError.PAST_DUE) {
                        Text(
                            text = stringResource(R.string.reminders_validation_past),
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    if (state.error == ReminderViewModel.UiError.SAVE_FAILED) {
                        Text(
                            text = stringResource(R.string.reminders_error_save),
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    if (state.error == ReminderViewModel.UiError.ACTION_FAILED) {
                        Text(
                            text = stringResource(R.string.reminders_error_action),
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.edit(
                            editing.id,
                            editText,
                            editDueAtMillis,
                            zone.id,
                            editMethod
                        )
                    },
                    enabled = editText.isNotBlank()
                ) {
                    Text(stringResource(R.string.reminders_edit_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { editingReminder = null }) {
                    Text(stringResource(R.string.reminders_cancel))
                }
            }
        )
    }

    if (editShowDatePicker) {
        val editDatePickerState = rememberDatePickerState(initialSelectedDateMillis = editDateMillis)
        DatePickerDialog(
            onDismissRequest = { editShowDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        editDatePickerState.selectedDateMillis?.let { editDateMillis = it }
                        editShowDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.reminders_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { editShowDatePicker = false }) {
                    Text(stringResource(R.string.reminders_cancel))
                }
            }
        ) {
            DatePicker(state = editDatePickerState)
        }
    }

    if (editShowTimePicker) {
        val editTimePickerState = rememberTimePickerState(
            initialHour = editHour,
            initialMinute = editMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { editShowTimePicker = false },
            title = { Text(stringResource(R.string.reminders_time)) },
            text = { TimePicker(state = editTimePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        editHour = editTimePickerState.hour
                        editMinute = editTimePickerState.minute
                        editShowTimePicker = false
                    }
                ) {
                    Text(stringResource(R.string.reminders_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { editShowTimePicker = false }) {
                    Text(stringResource(R.string.reminders_cancel))
                }
            }
        )
    }
}

@Composable
private fun ReminderCard(
    reminder: Reminder,
    highlighted: Boolean,
    onComplete: () -> Unit,
    onCancel: () -> Unit,
    onEdit: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        colors = if (highlighted) {
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        } else {
            CardDefaults.cardColors()
        }
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = formatDue(reminder),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = reminder.text,
                style = MaterialTheme.typography.bodyLarge
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(stateLabel(reminder.state)),
                    style = MaterialTheme.typography.labelMedium
                )
                Text(
                    text = stringResource(methodLabel(reminder.method)),
                    style = MaterialTheme.typography.labelMedium
                )
            }
            Text(
                text = stringResource(
                    R.string.reminders_journal_summary,
                    reminder.journal.count { it.event == ReminderJournal.EVENT_SCHEDULED },
                    reminder.journal.count { it.event == ReminderJournal.EVENT_FIRED },
                    reminder.journal.count { it.event == ReminderJournal.EVENT_DISCREPANCY }
                ),
                style = MaterialTheme.typography.labelSmall
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onComplete,
                    enabled = reminder.state == ReminderState.SET || reminder.state == ReminderState.FIRED
                ) {
                    Text(stringResource(R.string.reminders_done))
                }
                TextButton(
                    onClick = onEdit,
                    enabled = reminder.state == ReminderState.SET || reminder.state == ReminderState.FIRED
                ) {
                    Text(stringResource(R.string.reminders_edit))
                }
                TextButton(
                    onClick = onCancel,
                    enabled = reminder.state == ReminderState.SUGGESTED || reminder.state == ReminderState.SET
                ) {
                    Text(stringResource(R.string.reminders_cancel_action))
                }
            }
        }
    }
}

private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")
private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val DUE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

private fun Context.canScheduleExactAlarms(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val manager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
    return manager.canScheduleExactAlarms()
}

private fun formatDue(reminder: Reminder): String {
    val zone = try {
        ZoneId.of(reminder.timeZone)
    } catch (e: Exception) {
        ZoneId.systemDefault()
    }
    return Instant.ofEpochMilli(reminder.dueAtMillisZoned)
        .atZone(zone)
        .format(DUE_FORMAT)
}

private fun stateLabel(state: ReminderState): Int = when (state) {
    ReminderState.SUGGESTED -> R.string.reminders_state_suggested
    ReminderState.SET -> R.string.reminders_state_set
    ReminderState.FIRED -> R.string.reminders_state_fired
    ReminderState.DONE -> R.string.reminders_state_done
    ReminderState.CANCELLED -> R.string.reminders_state_cancelled
}

private fun methodLabel(method: ReminderMethod): Int = when (method) {
    ReminderMethod.CRITICAL -> R.string.reminders_method_critical
    ReminderMethod.ROUTINE -> R.string.reminders_method_routine
}