package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.ChargePreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BatteryCheckReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val appCtx = context.applicationContext
        val action = intent?.action ?: return

        if (action == ACTION_STOP_ALARM) {
            AlertController.stopAlarm(appCtx)
            return
        }

        if (action == Intent.ACTION_POWER_DISCONNECTED) {
            if (AlertController.isAlarmRinging.value && !AlertController.isTestAlarm.value) {
                AlertController.stopAlarm(appCtx)
            }
            BatteryAlertEngine.resetLatch()
        }

        val pendingResult = goAsync()
        receiverScope.launch {
            try {
                val repo = ChargePreferencesRepository(appCtx)
                val settings = repo.settingsFlow.first()
                val battery = BatteryReader.readCurrentBattery(appCtx)

                if (settings.isMonitoringEnabled) {
                    BatteryAlertEngine.evaluate(appCtx, battery, settings)
                }
                ChargeMonitorManager.syncSchedule(appCtx, battery, settings)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_BATTERY_POLL = "com.example.action.BATTERY_POLL"
        const val ACTION_STOP_ALARM = "com.example.action.STOP_ALARM"

        private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
