package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AlertMode
import com.example.model.ChargeSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.chargeSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "chargeban_settings"
)

class ChargePreferencesRepository(private val context: Context) {

    private object Keys {
        val MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
        val TARGET_PERCENT = intPreferencesKey("target_percent")
        val ALERT_MODE = stringPreferencesKey("alert_mode")
        val VIBRATE_ENABLED = booleanPreferencesKey("vibrate_enabled")
        val ONLY_WHEN_CHARGING = booleanPreferencesKey("only_when_charging")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
    }

    val settingsFlow: Flow<ChargeSettings> = context.chargeSettingsDataStore.data.map { prefs ->
        val modeName = prefs[Keys.ALERT_MODE]
        val alertMode = AlertMode.entries.firstOrNull { it.name == modeName } ?: AlertMode.ALARM
        ChargeSettings(
            isMonitoringEnabled = prefs[Keys.MONITORING_ENABLED] ?: false,
            targetPercent = (prefs[Keys.TARGET_PERCENT] ?: 85).coerceIn(20, 100),
            alertMode = alertMode,
            vibrateEnabled = prefs[Keys.VIBRATE_ENABLED] ?: true,
            onlyWhenCharging = prefs[Keys.ONLY_WHEN_CHARGING] ?: true,
            isDarkTheme = prefs[Keys.DARK_THEME],
        )
    }

    suspend fun setMonitoringEnabled(enabled: Boolean) {
        context.chargeSettingsDataStore.edit { it[Keys.MONITORING_ENABLED] = enabled }
    }

    suspend fun setTargetPercent(percent: Int) {
        val clamped = percent.coerceIn(20, 100)
        context.chargeSettingsDataStore.edit { it[Keys.TARGET_PERCENT] = clamped }
    }

    suspend fun setAlertMode(mode: AlertMode) {
        context.chargeSettingsDataStore.edit { it[Keys.ALERT_MODE] = mode.name }
    }

    suspend fun setVibrateEnabled(enabled: Boolean) {
        context.chargeSettingsDataStore.edit { it[Keys.VIBRATE_ENABLED] = enabled }
    }

    suspend fun setOnlyWhenCharging(onlyWhenCharging: Boolean) {
        context.chargeSettingsDataStore.edit { it[Keys.ONLY_WHEN_CHARGING] = onlyWhenCharging }
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        context.chargeSettingsDataStore.edit { it[Keys.DARK_THEME] = isDark }
    }
}
