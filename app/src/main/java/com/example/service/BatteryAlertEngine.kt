package com.example.service

import android.content.Context
import com.example.model.AlertMode
import com.example.model.BatteryTelemetry
import com.example.model.ChargeSettings

/**
 * Shared thread-safe evaluation engine used by both [BatteryMonitorService] (background)
 * and [com.example.viewmodel.ChargeViewModel] (foreground) so battery alerts trigger reliably
 * without ever double-firing.
 */
object BatteryAlertEngine {

    private val lock = Any()
    private var hasTriggeredForCycle = false
    private var lastTargetPercent = -1
    private var lastAlertMode: AlertMode? = null
    private var lastOnlyWhenCharging: Boolean? = null

    fun resetLatch() {
        synchronized(lock) {
            hasTriggeredForCycle = false
        }
    }

    fun evaluate(
        context: Context,
        battery: BatteryTelemetry,
        settings: ChargeSettings,
    ) {
        val shouldTrigger: Boolean
        val modeToFire: AlertMode
        val vibrateToFire: Boolean
        val target: Int

        synchronized(lock) {
            if (!settings.isMonitoringEnabled) {
                hasTriggeredForCycle = false
                return
            }

            // Reset latch whenever key trigger settings change
            if (settings.targetPercent != lastTargetPercent ||
                settings.alertMode != lastAlertMode ||
                settings.onlyWhenCharging != lastOnlyWhenCharging
            ) {
                lastTargetPercent = settings.targetPercent
                lastAlertMode = settings.alertMode
                lastOnlyWhenCharging = settings.onlyWhenCharging
                hasTriggeredForCycle = false
            }

            target = settings.targetPercent

            // Reset latch as soon as battery drops below target or charger is unplugged
            if (battery.percent < target || (settings.onlyWhenCharging && !battery.isCharging)) {
                hasTriggeredForCycle = false
            }

            val chargingRequirementMet = !settings.onlyWhenCharging || battery.isCharging
            if (chargingRequirementMet && battery.percent >= target && !hasTriggeredForCycle) {
                hasTriggeredForCycle = true
                shouldTrigger = true
                modeToFire = settings.alertMode
                vibrateToFire = settings.vibrateEnabled
            } else {
                shouldTrigger = false
                modeToFire = settings.alertMode
                vibrateToFire = settings.vibrateEnabled
            }
        }

        if (shouldTrigger) {
            val appCtx = context.applicationContext
            when (modeToFire) {
                AlertMode.NOTIFICATION -> AlertController.triggerNotification(
                    context = appCtx,
                    batteryPercent = battery.percent,
                    targetPercent = target,
                    vibrate = vibrateToFire,
                    isTest = false,
                )
                AlertMode.ALARM -> AlertController.startAlarm(
                    context = appCtx,
                    batteryPercent = battery.percent,
                    targetPercent = target,
                    vibrate = vibrateToFire,
                    isTest = false,
                )
            }
        }
    }
}
