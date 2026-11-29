package com.example.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ChargePreferencesRepository
import com.example.model.AlertMode
import com.example.model.BatteryTelemetry
import com.example.model.ChargeSettings
import com.example.service.AlertController
import com.example.service.BatteryAlertEngine
import com.example.service.BatteryReader
import com.example.service.ChargeMonitorManager
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ChargeUiState(
    val settings: ChargeSettings = ChargeSettings(),
    val battery: BatteryTelemetry = BatteryTelemetry(),
    val isAlarmRinging: Boolean = false,
    val isTestAlarm: Boolean = false,
    val isLoaded: Boolean = false,
)

class ChargeViewModel(
    private val appContext: Context,
    private val preferencesRepository: ChargePreferencesRepository,
) : ViewModel() {

    val uiState: StateFlow<ChargeUiState> = combine(
        preferencesRepository.settingsFlow,
        ChargeMonitorManager.batteryFlow,
        AlertController.isAlarmRinging,
        AlertController.isTestAlarm,
    ) { settings, battery, ringing, isTest ->
        ChargeUiState(
            settings = settings,
            battery = battery,
            isAlarmRinging = ringing,
            isTestAlarm = isTest,
            isLoaded = true,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ChargeUiState(battery = ChargeMonitorManager.batteryFlow.value),
    )

    init {
        ChargeMonitorManager.init(appContext)
    }

    fun ensureServiceSynced() {
        ChargeMonitorManager.refreshNow(appContext)
    }

    fun setMonitoringEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                BatteryAlertEngine.resetLatch()
            } else {
                AlertController.stopAlarm(appContext)
                BatteryAlertEngine.resetLatch()
                ChargeMonitorManager.cancelScheduledChecks(appContext)
            }
            preferencesRepository.setMonitoringEnabled(enabled)
            if (enabled) {
                val freshBattery = BatteryReader.readCurrentBattery(appContext)
                val updatedSettings = uiState.value.settings.copy(isMonitoringEnabled = true)
                BatteryAlertEngine.evaluate(appContext, freshBattery, updatedSettings)
                ChargeMonitorManager.syncSchedule(appContext, freshBattery, updatedSettings)
            }
        }
    }

    fun setTargetPercent(percent: Int) {
        viewModelScope.launch {
            preferencesRepository.setTargetPercent(percent)
        }
    }

    fun setAlertMode(mode: AlertMode) {
        viewModelScope.launch {
            preferencesRepository.setAlertMode(mode)
        }
    }

    fun setVibrateEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setVibrateEnabled(enabled)
        }
    }

    fun setOnlyWhenCharging(onlyWhenCharging: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setOnlyWhenCharging(onlyWhenCharging)
        }
    }

    fun setDarkTheme(isDark: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setDarkTheme(isDark)
        }
    }

    fun triggerTestAlert() {
        val state = uiState.value
        when (state.settings.alertMode) {
            AlertMode.NOTIFICATION -> AlertController.triggerNotification(
                context = appContext,
                batteryPercent = state.battery.percent,
                targetPercent = state.settings.targetPercent,
                vibrate = state.settings.vibrateEnabled,
                isTest = true,
            )
            AlertMode.ALARM -> AlertController.startAlarm(
                context = appContext,
                batteryPercent = state.battery.percent,
                targetPercent = state.settings.targetPercent,
                vibrate = state.settings.vibrateEnabled,
                isTest = true,
            )
        }
    }

    fun stopAlarm() {
        AlertController.stopAlarm(appContext)
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val appContext = application.applicationContext
            return ChargeViewModel(
                appContext = appContext,
                preferencesRepository = ChargePreferencesRepository(appContext),
            ) as T
        }
    }
}
