package com.example

import android.app.Application
import com.example.service.ChargeMonitorManager

class ChargeGuardApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ChargeMonitorManager.init(this)
    }
}
