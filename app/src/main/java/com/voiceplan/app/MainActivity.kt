@file:OptIn(ExperimentalMaterial3Api::class)

package com.voiceplan.app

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.lifecycleScope
import com.voiceplan.app.domain.RuleProposalGenerator
import com.voiceplan.app.inbox.InboxScreen
import com.voiceplan.app.inbox.InboxViewModel
import com.voiceplan.app.inbox.ProposalViewModel
import com.voiceplan.app.lists.ListViewModel
import com.voiceplan.app.lists.ListsScreen
import com.voiceplan.app.reminders.ReminderScreen
import com.voiceplan.app.reminders.ReminderViewModel

class MainActivity : ComponentActivity() {
    private val viewModel by lazy {
        val app = application as VoicePlanApp
        InboxViewModel(app.inboxRepository, lifecycleScope, app.recordingLinkCounter)
    }

    private val listsViewModel by lazy {
        val app = application as VoicePlanApp
        ListViewModel(app.listRepository, lifecycleScope)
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

    private val remindersViewModel by lazy {
        val app = application as VoicePlanApp
        ReminderViewModel(app.reminderRepository, lifecycleScope, app.alarmScheduler)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                var screen by rememberSaveable { mutableIntStateOf(0) }
                Scaffold(
                    bottomBar = {
                        Surface {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                TextButton(
                                    onClick = { screen = 0 },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.nav_inbox))
                                }
                                TextButton(
                                    onClick = { screen = 1 },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.nav_lists))
                                }
                                TextButton(
                                    onClick = { screen = 2 },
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
                        when (screen) {
                            0 -> InboxScreen(viewModel, proposalsViewModel)
                            1 -> ListsScreen(listsViewModel)
                            else -> ReminderScreen(remindersViewModel)
                        }
                    }
                }
            }
        }
    }
}