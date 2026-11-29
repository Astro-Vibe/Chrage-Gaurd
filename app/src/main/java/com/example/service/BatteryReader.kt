package com.example.service

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.example.model.BatteryTelemetry
import com.example.model.ChargingSource

object BatteryReader {

    fun parseIntent(intent: Intent?, fallbackContext: Context? = null): BatteryTelemetry {
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        var percent = if (level >= 0 && scale > 0) {
            ((level * 100f) / scale.toFloat()).toInt().coerceIn(0, 100)
        } else {
            -1
        }

        if (percent < 0 && fallbackContext != null) {
            val bm = fallbackContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val prop = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
            if (prop in 0..100) {
                percent = prop
            }
        }
        if (percent < 0) percent = 0

        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isStatusCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val isFull = status == BatteryManager.BATTERY_STATUS_FULL

        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val source = when {
            (plugged and BatteryManager.BATTERY_PLUGGED_AC) != 0 -> ChargingSource.AC
            (plugged and BatteryManager.BATTERY_PLUGGED_USB) != 0 -> ChargingSource.USB
            (plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0 -> ChargingSource.WIRELESS
            plugged != 0 -> ChargingSource.OTHER
            else -> ChargingSource.NONE
        }

        val rawTemp = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val temperatureCelsius = if (rawTemp > 0) rawTemp / 10f else 0f

        return BatteryTelemetry(
            percent = percent,
            isCharging = isStatusCharging || source != ChargingSource.NONE,
            isFull = isFull,
            source = source,
            temperatureCelsius = temperatureCelsius,
        )
    }

    fun readCurrentBattery(context: Context): BatteryTelemetry {
        val intent = context.applicationContext.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
        )
        return parseIntent(intent, fallbackContext = context.applicationContext)
    }
}
