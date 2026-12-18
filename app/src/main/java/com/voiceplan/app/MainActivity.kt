@file:OptIn(ExperimentalMaterial3Api::class)

package com.voiceplan.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.lifecycleScope
import com.voiceplan.app.alarms.AlarmConstants
import com.voiceplan.app.domain.RuleProposalGenerator
import com.voiceplan.app.inbox.InboxScreen
import com.voiceplan.app.inbox.InboxViewModel
import com.voiceplan.app.inbox.ProposalViewModel
import com.voiceplan.app.inbox.RecordDetailViewModel
import com.voiceplan.app.lists.ListViewModel
import com.voiceplan.app.lists.ListsScreen
import com.voiceplan.app.reminders.ReminderScreen
import com.voiceplan.app.reminders.ReminderViewModel
import com.voiceplan.app.weekly.WeekScreen
import com.voiceplan.app.weekly.WeeklyViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val screenState = mutableIntStateOf(0)
    private val focusReminderState = mutableStateOf<String?>(null)

    private val viewModel by lazy {
        val app = application as VoicePlanApp
        InboxViewModel(
            app.inboxRepository,
            lifecycleScope,
            app.recordingLinkCounter,
            onRecorded = { recording ->
                proposalsViewModel.suggest(recording.id)
                lifecycleScope.launch {
                    runCatching { app.reminderAutoScheduler.onRecorded(recording) }
                }
            },
            reminderRepository = app.reminderRepository
        )
    }

    private val listsViewModel by lazy {
        val app = application as VoicePlanApp
        ListViewModel(app.listRepository, lifecycleScope, app.inboxRepository)
    }

    private val proposalsViewModel by lazy {
        val app = application as VoicePlanApp
        ProposalViewModel(
            app.proposalRepository,
            app.listRepository,
            app.inboxRepository,
            RuleProposalGenerator(),
            lifecycleScope
        )
    }

    private val recordDetailViewModel by lazy {
        val app = application as VoicePlanApp
        RecordDetailViewModel(app.listRepository, app.reminderRepository, lifecycleScope)
    }

    private val remindersViewModel by lazy {
        val app = application as VoicePlanApp
        ReminderViewModel(app.reminderRepository, lifecycleScope, app.alarmScheduler)
    }

    private val weeklyViewModel by lazy {
        val app = application as VoicePlanApp
        WeeklyViewModel(
            app.inboxRepository,
            app.listRepository,
            app.reminderRepository,
            lifecycleScope
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyFocusIntent(intent)
        setContent {
            MaterialTheme {
                val screen = screenState
                val focusReminderId = focusReminderState
                Scaffold(
                    bottomBar = {
                        Surface {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                TextButton(
                                    onClick = { screen.intValue = 0 },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.nav_inbox))
                                }
                                TextButton(
                                    onClick = { screen.intValue = 1 },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.nav_lists))
                                }
                                TextButton(
                                    onClick = { screen.intValue = 2 },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.nav_week))
                                }
                                TextButton(
                                    onClick = { screen.intValue = 3 },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.nav_reminders))
                                }
                            }
                        }
                    }
                ) { padding ->
                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        when (screen.intValue) {
                            0 -> InboxScreen(viewModel, proposalsViewModel, recordDetailViewModel)
                            1 -> ListsScreen(
                                listsViewModel,
                                onOpenRecording = { recordId ->
                                    viewModel.openDetail(recordId)
                                    screenState.intValue = 0
                                }
                            )
                            2 -> WeekScreen(weeklyViewModel)
                            else -> ReminderScreen(
                                viewModel = remindersViewModel,
                                focusReminderId = focusReminderId.value,
                                onFocusConsumed = { focusReminderState.value = null }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyFocusIntent(intent)
    }

    private fun applyFocusIntent(intent: Intent?) {
        val reminderId = intent?.getStringExtra(AlarmConstants.EXTRA_REMINDER_ID) ?: return
        if (reminderId.isNotEmpty()) {
            screenState.intValue = 3
            focusReminderState.value = reminderId
        }
    }
}