package com.voiceplan.app.alarms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.voiceplan.app.VoicePlanApp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/*
 * Приёмник системных событий для пересоздания напоминаний и срабатывания будильника.
 * Handle вынесен в отдельный suspend-метод для детерминированной проверки в тестах.
 * На MIUI с выключенным автозапуском BOOT_COMPLETED может не доставляться — тогда
 * просроченные SET догоняются при ручном запуске приложения (VoicePlanApp.onCreate).
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as VoicePlanApp
                handle(intent, app.reminderResumer, app.reminderFireHandler)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            } finally {
                pendingResult?.finish()
            }
        }
    }

    internal suspend fun handle(
        intent: Intent,
        resumer: ReminderResumer,
        fireHandler: ReminderFireHandler
    ) {
        when (intent.action) {
            AlarmConstants.ACTION_FIRE ->
                fireHandler.fire(intent.getStringExtra(AlarmConstants.EXTRA_REMINDER_ID))
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED -> resumer.resume()
        }
    }
}