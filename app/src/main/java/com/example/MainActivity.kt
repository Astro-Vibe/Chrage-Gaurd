package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.ChargeBanScreen
import com.example.ui.theme.ChargeBanTheme
import com.example.viewmodel.ChargeViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: ChargeViewModel by viewModels {
        ChargeViewModel.Factory(application)
    }

    override fun onResume() {
        super.onResume()
        viewModel.ensureServiceSynced()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val isDarkTheme = uiState.settings.isDarkTheme ?: systemDark

            DisposableEffect(isDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                )
                onDispose {}
            }

            val context = LocalContext.current
            var hasNotificationPermission by remember {
                mutableStateOf(checkNotificationPermission(context))
            }
            var pendingEnableAfterPermission by remember { mutableStateOf(false) }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { granted ->
                hasNotificationPermission = granted
                if (pendingEnableAfterPermission) {
                    pendingEnableAfterPermission = false
                    viewModel.setMonitoringEnabled(true)
                }
            }

            ChargeBanTheme(darkTheme = isDarkTheme) {
                ChargeBanScreen(
                    uiState = uiState,
                    isDarkTheme = isDarkTheme,
                    needsNotificationPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !hasNotificationPermission,
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onToggleTheme = { viewModel.setDarkTheme(!isDarkTheme) },
                    onToggleMonitoring = { enable ->
                        if (enable &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !hasNotificationPermission
                        ) {
                            pendingEnableAfterPermission = true
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            viewModel.setMonitoringEnabled(enable)
                        }
                    },
                    onTargetPercentChange = viewModel::setTargetPercent,
                    onAlertModeChange = viewModel::setAlertMode,
                    onVibrateChange = viewModel::setVibrateEnabled,
                    onOnlyWhenChargingChange = viewModel::setOnlyWhenCharging,
                    onTestAlert = viewModel::triggerTestAlert,
                    onStopAlarm = viewModel::stopAlarm,
                )
            }
        }
    }

    private fun checkNotificationPermission(context: android.content.Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}
