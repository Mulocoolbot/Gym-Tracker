package com.mulocoolbot.gymtracker.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mulocoolbot.gymtracker.platform.AndroidPlatformContext

class RestAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        AndroidPlatformContext.init(context)
        val controller = RestTimerController.instance
        val currentState = controller.state.value
        if (!currentState.isRunning && !currentState.alarmRinging) {
            return
        }
        val triggeredEndEpochMs = currentState.endTimeMillis
        if (currentState.isRunning) {
            controller.tick(currentMillis = currentState.endTimeMillis)
        }

        val serviceIntent = Intent(context, RestTimerService::class.java).apply {
            action = RestTimerService.ACTION_TRIGGER_ALARM
            putExtra(RestTimerService.EXTRA_END_EPOCH_MS, triggeredEndEpochMs)
        }
        runCatching {
            context.startForegroundService(serviceIntent)
        }.onFailure {
            runCatching { context.startService(serviceIntent) }
        }
    }
}

