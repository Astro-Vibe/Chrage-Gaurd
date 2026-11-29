package com.example.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.example.data.ChargePreferencesRepository
import com.example.model.BatteryTelemetry
import com.example.model.ChargeSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Coordinates silent, notification-free battery monitoring using:
 * 1. Live in-process [Intent.ACTION_BATTERY_CHANGED] receiver for instant detection.
 * 2. Lightweight [AlarmManager.setAndAllowWhileIdle] checks via [BatteryCheckReceiver]
 *    so charging is monitored reliably in the background without any persistent notification.
 */
object ChargeMonitorManager {

    private const val ALARM_REQUEST_CODE = 2001
    private const val INTERVAL_NEAR_TARGET_MS = 25_000L
    private const val INTERVAL_CHARGING_MS = 45_000L
    private const val INTERVAL_IDLE_MS = 120_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _batteryFlow = MutableStateFlow(BatteryTelemetry())
    val batteryFlow: StateFlow<BatteryTelemetry> = _batteryFlow.asStateFlow()

    private var initialized = false
    private var appContext: Context? = null
    private var latestSettings: ChargeSettings = ChargeSettings()
    private var hasLoadedSettings = false

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val ctx = appContext ?: context?.applicationContext ?: return
            when (intent?.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    val telemetry = BatteryReader.parseIntent(intent, ctx)
                    _batteryFlow.value = telemetry
                    if (hasLoadedSettings) {
                        BatteryAlertEngine.evaluate(ctx, telemetry, latestSettings)
                    }
                }
                Intent.ACTION_POWER_CONNECTED -> {
                    val telemetry = BatteryReader.readCurrentBattery(ctx)
                    _batteryFlow.value = telemetry
                    if (hasLoadedSettings && latestSettings.isMonitoringEnabled) {
                        BatteryAlertEngine.evaluate(ctx, telemetry, latestSettings)
                        scheduleNextCheck(ctx, telemetry, latestSettings)
                    }
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    val telemetry = BatteryReader.readCurrentBattery(ctx)
                    _batteryFlow.value = telemetry
                    if (AlertController.isAlarmRinging.value && !AlertController.isTestAlarm.value) {
                        AlertController.stopAlarm(ctx)
                    }
                    BatteryAlertEngine.resetLatch()
                    if (hasLoadedSettings) {
                        syncSchedule(ctx, telemetry, latestSettings)
                    }
                }
            }
        }
    }

    fun init(context: Context) {
        val ctx = context.applicationContext
        if (initialized) return
        initialized = true
        appContext = ctx

        AlertController.ensureNotificationChannels(ctx)
        _batteryFlow.value = BatteryReader.readCurrentBattery(ctx)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        ContextCompat.registerReceiver(
            ctx,
            batteryReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        val repo = ChargePreferencesRepository(ctx)
        scope.launch {
            repo.settingsFlow.collectLatest { settings ->
                hasLoadedSettings = true
                latestSettings = settings
                val freshBattery = BatteryReader.readCurrentBattery(ctx)
                _batteryFlow.value = freshBattery
                if (settings.isMonitoringEnabled) {
                    BatteryAlertEngine.evaluate(ctx, freshBattery, settings)
                }
                syncSchedule(ctx, freshBattery, settings)
            }
        }
    }

    fun refreshNow(context: Context) {
        val ctx = context.applicationContext
        init(ctx)
        val freshBattery = BatteryReader.readCurrentBattery(ctx)
        _batteryFlow.value = freshBattery
        if (hasLoadedSettings && latestSettings.isMonitoringEnabled) {
            BatteryAlertEngine.evaluate(ctx, freshBattery, latestSettings)
            syncSchedule(ctx, freshBattery, latestSettings)
        }
    }

    fun syncSchedule(context: Context, battery: BatteryTelemetry, settings: ChargeSettings) {
        if (!settings.isMonitoringEnabled) {
            cancelScheduledChecks(context)
            return
        }
        // When onlyWhenCharging is on and charger isn't connected, manifest ACTION_POWER_CONNECTED
        // will wake the app automatically when plugged in, so we don't even need fast polling.
        if (settings.onlyWhenCharging && !battery.isCharging) {
            cancelScheduledChecks(context)
            return
        }
        scheduleNextCheck(context, battery, settings)
    }

    fun scheduleNextCheck(context: Context, battery: BatteryTelemetry, settings: ChargeSettings) {
        val ctx = context.applicationContext
        val alarmManager = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val delayMs = when {
            battery.isCharging && (settings.targetPercent - battery.percent) in 1..5 -> INTERVAL_NEAR_TARGET_MS
            battery.isCharging -> INTERVAL_CHARGING_MS
            else -> INTERVAL_IDLE_MS
        }

        val triggerAt = SystemClock.elapsedRealtime() + delayMs
        val pendingIntent = buildPollPendingIntent(ctx)

        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerAt,
                pendingIntent,
            )
        } catch (_: Exception) {
            // Fallback to inexact set if OEM restricts
            alarmManager.set(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerAt,
                pendingIntent,
            )
        }
    }

    fun cancelScheduledChecks(context: Context) {
        val ctx = context.applicationContext
        val alarmManager = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.cancel(buildPollPendingIntent(ctx))
    }

    private fun buildPollPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, BatteryCheckReceiver::class.java).apply {
            action = BatteryCheckReceiver.ACTION_BATTERY_POLL
        }
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
