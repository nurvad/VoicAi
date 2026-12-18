package com.voiceplan.app.weekly

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.voiceplan.app.R
import com.voiceplan.app.domain.WeekRange
import com.voiceplan.app.domain.WeeklyMetrics

@Composable
fun WeekScreen(viewModel: WeeklyViewModel) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(Unit) {
        viewModel.refresh()
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(R.string.week_title),
            style = MaterialTheme.typography.titleLarge
        )
        val range = state.weekRange
        if (range != null) {
            Text(
                text = stringResource(R.string.week_subtitle, formatWeekRange(range)),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        if (state.error == WeeklyViewModel.UiError.LOAD_FAILED) {
            Text(
                text = stringResource(R.string.week_error_load),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 12.dp)
            )
            Button(
                onClick = viewModel::retry,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(stringResource(R.string.week_retry))
            }
        }
        val metrics = state.metrics
        if (metrics != null) {
            MetricRow(
                label = stringResource(R.string.week_metric_captured),
                value = metrics.captured,
                percent = metrics.percent(metrics.captured)
            )
            MetricRow(
                label = stringResource(R.string.week_metric_confirmed),
                value = metrics.confirmed,
                percent = metrics.percent(metrics.confirmed)
            )
            MetricRow(
                label = stringResource(R.string.week_metric_done),
                value = metrics.doneInApp,
                percent = metrics.percent(metrics.doneInApp)
            )
            MetricRow(
                label = stringResource(R.string.week_metric_hanging),
                value = metrics.hanging,
                percent = metrics.percent(metrics.hanging)
            )
            MetricRow(
                label = stringResource(R.string.week_metric_older),
                value = metrics.olderThan7Days,
                percent = metrics.percent(metrics.olderThan7Days)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = metrics.doneInApp.toString(),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.week_split_done_in_app),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = metrics.confirmedWithoutReschedule.toString(),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.week_split_confirmed_no_reschedule),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.week_note),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 16.dp)
        )
    }
}

@Composable
private fun MetricRow(label: String, value: Int, percent: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(text = value.toString(), style = MaterialTheme.typography.bodyMedium)
        }
        LinearProgressIndicator(
            progress = { (percent / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
        )
    }
}

@Composable
private fun formatWeekRange(range: WeekRange): String {
    val months = stringArrayResource(R.array.week_months)
    val startMonth = months[range.start.monthValue - 1]
    val endMonth = months[range.end.monthValue - 1]
    return if (range.start.monthValue == range.end.monthValue &&
        range.start.year == range.end.year
    ) {
        stringResource(
            R.string.week_range_same_month,
            range.start.dayOfMonth,
            range.end.dayOfMonth,
            startMonth
        )
    } else {
        stringResource(
            R.string.week_range_cross_month,
            range.start.dayOfMonth,
            startMonth,
            range.end.dayOfMonth,
            endMonth
        )
    }
}