package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.AlertMode
import com.example.model.BatteryTelemetry
import com.example.model.ChargeSettings
import com.example.model.ChargingSource
import com.example.service.AlertController
import com.example.service.BatteryAlertEngine
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BatteryAlertEngineTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        AlertController.stopAlarm(context)
        BatteryAlertEngine.resetLatch()
    }

    @After
    fun tearDown() {
        AlertController.stopAlarm(context)
        BatteryAlertEngine.resetLatch()
    }

    @Test
    fun `triggers alarm when charging reaches target percent`() {
        val settings = ChargeSettings(
            isMonitoringEnabled = true,
            targetPercent = 85,
            alertMode = AlertMode.ALARM,
            vibrateEnabled = false,
            onlyWhenCharging = true,
        )

        // Below target while charging -> should not ring
        BatteryAlertEngine.evaluate(
            context,
            BatteryTelemetry(percent = 84, isCharging = true, source = ChargingSource.AC),
            settings,
        )
        assertFalse(AlertController.isAlarmRinging.value)

        // Reaches target while charging -> should ring
        BatteryAlertEngine.evaluate(
            context,
            BatteryTelemetry(percent = 85, isCharging = true, source = ChargingSource.AC),
            settings,
        )
        assertTrue(AlertController.isAlarmRinging.value)

        // User stops alarm, battery continues to 86% -> should stay latched and not re-ring
        AlertController.stopAlarm(context)
        BatteryAlertEngine.evaluate(
            context,
            BatteryTelemetry(percent = 86, isCharging = true, source = ChargingSource.AC),
            settings,
        )
        assertFalse(AlertController.isAlarmRinging.value)

        // Drops below target (84%) and charges back to 85% -> should ring again
        BatteryAlertEngine.evaluate(
            context,
            BatteryTelemetry(percent = 84, isCharging = true, source = ChargingSource.AC),
            settings,
        )
        BatteryAlertEngine.evaluate(
            context,
            BatteryTelemetry(percent = 85, isCharging = true, source = ChargingSource.AC),
            settings,
        )
        assertTrue(AlertController.isAlarmRinging.value)
    }

    @Test
    fun `does not trigger when not charging if onlyWhenCharging is enabled`() {
        val settings = ChargeSettings(
            isMonitoringEnabled = true,
            targetPercent = 80,
            alertMode = AlertMode.ALARM,
            vibrateEnabled = false,
            onlyWhenCharging = true,
        )

        BatteryAlertEngine.evaluate(
            context,
            BatteryTelemetry(percent = 85, isCharging = false, source = ChargingSource.NONE),
            settings,
        )
        assertFalse(AlertController.isAlarmRinging.value)
    }
}
