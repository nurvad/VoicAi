package com.voiceplan.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.voiceplan.app.data.InMemoryInboxRepository
import com.voiceplan.app.inbox.InboxScreen
import com.voiceplan.app.inbox.InboxViewModel

class MainActivity : ComponentActivity() {
    private val viewModel by lazy { InboxViewModel(InMemoryInboxRepository()) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    InboxScreen(viewModel)
                }
            }
        }
    }
}
