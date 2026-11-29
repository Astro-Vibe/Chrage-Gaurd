package com.example.model

import java.util.Locale

enum class AlertMode {
    NOTIFICATION,
    ALARM,
}

enum class ChargingSource {
    NONE,
    AC,
    USB,
    WIRELESS,
    OTHER,
}

data class BatteryTelemetry(
    val percent: Int = 0,
    val isCharging: Boolean = false,
    val isFull: Boolean = false,
    val source: ChargingSource = ChargingSource.NONE,
    val temperatureCelsius: Float = 0f,
)

data class ChargeSettings(
    val isMonitoringEnabled: Boolean = false,
    val targetPercent: Int = 85,
    val alertMode: AlertMode = AlertMode.ALARM,
    val vibrateEnabled: Boolean = true,
    val onlyWhenCharging: Boolean = true,
    val isDarkTheme: Boolean? = null,
)

fun Int.formatPercentNumber(): String = toString()

fun Float.formatTemperature(): String {
    val rounded = (this * 10f).toInt() / 10f
    return if (rounded % 1f == 0f) {
        rounded.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", rounded)
    }
}
