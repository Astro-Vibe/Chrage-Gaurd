package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AlertMode
import com.example.model.formatPercentNumber
import com.example.ui.components.BatteryGauge
import com.example.viewmodel.ChargeUiState
import kotlin.math.roundToInt

@Composable
fun ChargeBanScreen(
    uiState: ChargeUiState,
    isDarkTheme: Boolean,
    needsNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onToggleTheme: () -> Unit,
    onToggleMonitoring: (Boolean) -> Unit,
    onTargetPercentChange: (Int) -> Unit,
    onAlertModeChange: (AlertMode) -> Unit,
    onVibrateChange: (Boolean) -> Unit,
    onOnlyWhenChargingChange: (Boolean) -> Unit,
    onTestAlert: () -> Unit,
    onStopAlarm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val scrollState = rememberScrollState()

    Surface(
        color = colorScheme.background,
        modifier = modifier.fillMaxSize(),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            val isWideScreen = maxWidth >= 680.dp

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                Column(
                    modifier = Modifier.widthIn(max = if (isWideScreen) 920.dp else 540.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    TopHeaderBar(
                        isMonitoringEnabled = uiState.settings.isMonitoringEnabled,
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = onToggleTheme,
                    )

                    // Active ringing alarm banner
                    AnimatedVisibility(
                        visible = uiState.isAlarmRinging,
                        enter = expandVertically(spring(stiffness = Spring.StiffnessMedium)) + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        AlarmRingingBanner(
                            isTestAlarm = uiState.isTestAlarm,
                            onStopAlarm = onStopAlarm,
                        )
                    }

                    // Android 13+ notification permission prompt when needed
                    AnimatedVisibility(
                        visible = needsNotificationPermission,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        NotificationPermissionBanner(
                            onRequestPermission = onRequestNotificationPermission,
                        )
                    }

                    if (isWideScreen) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            HeroBatteryCard(
                                uiState = uiState,
                                onToggleMonitoring = onToggleMonitoring,
                                modifier = Modifier.weight(1f),
                            )

                            Column(
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.weight(1.1f),
                            ) {
                                TargetPercentCard(
                                    targetPercent = uiState.settings.targetPercent,
                                    onTargetPercentChange = onTargetPercentChange,
                                )
                                AlertModeCard(
                                    selectedMode = uiState.settings.alertMode,
                                    onModeSelect = onAlertModeChange,
                                )
                                OptionsAndTestCard(
                                    alertMode = uiState.settings.alertMode,
                                    vibrateEnabled = uiState.settings.vibrateEnabled,
                                    onlyWhenCharging = uiState.settings.onlyWhenCharging,
                                    isAlarmRinging = uiState.isAlarmRinging,
                                    onVibrateChange = onVibrateChange,
                                    onOnlyWhenChargingChange = onOnlyWhenChargingChange,
                                    onTestAlert = onTestAlert,
                                    onStopAlarm = onStopAlarm,
                                )
                            }
                        }
                    } else {
                        HeroBatteryCard(
                            uiState = uiState,
                            onToggleMonitoring = onToggleMonitoring,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        TargetPercentCard(
                            targetPercent = uiState.settings.targetPercent,
                            onTargetPercentChange = onTargetPercentChange,
                        )

                        AlertModeCard(
                            selectedMode = uiState.settings.alertMode,
                            onModeSelect = onAlertModeChange,
                        )

                        OptionsAndTestCard(
                            alertMode = uiState.settings.alertMode,
                            vibrateEnabled = uiState.settings.vibrateEnabled,
                            onlyWhenCharging = uiState.settings.onlyWhenCharging,
                            isAlarmRinging = uiState.isAlarmRinging,
                            onVibrateChange = onVibrateChange,
                            onOnlyWhenChargingChange = onOnlyWhenChargingChange,
                            onTestAlert = onTestAlert,
                            onStopAlarm = onStopAlarm,
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun TopHeaderBar(
    isMonitoringEnabled: Boolean,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Minimalist status dot
            val dotColor by animateColorAsState(
                targetValue = if (isMonitoringEnabled) colorScheme.primary else colorScheme.outline,
                label = "status_dot",
            )
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.app_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }

        // Tactile Light/Dark theme switch pill
        Surface(
            shape = RoundedCornerShape(50),
            color = colorScheme.surface,
            border = BorderStroke(1.dp, colorScheme.outlineVariant),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onToggleTheme)
                .testTag("theme_toggle_button"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = if (isDarkTheme) {
                        stringResource(R.string.cd_toggle_theme_light)
                    } else {
                        stringResource(R.string.cd_toggle_theme_dark)
                    },
                    tint = colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (isDarkTheme) {
                        stringResource(R.string.theme_light_label)
                    } else {
                        stringResource(R.string.theme_dark_label)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun AlarmRingingBanner(
    isTestAlarm: Boolean,
    onStopAlarm: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = colorScheme.tertiaryContainer,
        border = BorderStroke(1.5.dp, colorScheme.tertiary),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("alarm_ringing_banner"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colorScheme.tertiary.copy(alpha = 0.2f)),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = stringResource(R.string.cd_alarm_active_icon),
                        tint = colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.alarm_ringing_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onTertiaryContainer,
                    )
                    Text(
                        text = if (isTestAlarm) {
                            stringResource(R.string.alarm_test_ringing_subtitle)
                        } else {
                            stringResource(R.string.alarm_ringing_subtitle)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                    )
                }
            }

            Button(
                onClick = onStopAlarm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colorScheme.tertiary,
                    contentColor = colorScheme.onTertiary,
                ),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stop_alarm_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsOff,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_stop_alarm),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun NotificationPermissionBanner(
    onRequestPermission: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.permission_notif_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.permission_notif_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalButton(
                onClick = onRequestPermission,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("grant_notification_permission_button"),
            ) {
                Text(
                    text = stringResource(R.string.permission_notif_action),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun HeroBatteryCard(
    uiState: ChargeUiState,
    onToggleMonitoring: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isEnabled = uiState.settings.isMonitoringEnabled

    val powerButtonBg by animateColorAsState(
        targetValue = if (isEnabled) colorScheme.primary else colorScheme.surfaceVariant,
        label = "power_button_bg",
    )
    val powerButtonContent by animateColorAsState(
        targetValue = if (isEnabled) colorScheme.onPrimary else colorScheme.onSurface,
        label = "power_button_content",
    )

    Surface(
        shape = MaterialTheme.shapes.large,
        color = colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isEnabled) colorScheme.primary.copy(alpha = 0.35f) else colorScheme.outlineVariant,
        ),
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
        ) {
            BatteryGauge(
                battery = uiState.battery,
                targetPercent = uiState.settings.targetPercent,
                isMonitoringEnabled = isEnabled,
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Prominent Master On / Off Power Control
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = powerButtonBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onToggleMonitoring(!isEnabled) }
                    .testTag("master_power_toggle"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = stringResource(R.string.cd_power_icon),
                        tint = powerButtonContent,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isEnabled) {
                            stringResource(R.string.monitoring_status_active)
                        } else {
                            stringResource(R.string.monitoring_status_inactive)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = powerButtonContent,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = if (isEnabled) {
                            stringResource(R.string.monitoring_button_turn_off)
                        } else {
                            stringResource(R.string.monitoring_button_turn_on)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = powerButtonContent.copy(alpha = 0.85f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val statusHint = when {
                !isEnabled -> stringResource(R.string.monitoring_hint_inactive)
                uiState.settings.onlyWhenCharging && !uiState.battery.isCharging -> stringResource(
                    R.string.monitoring_hint_waiting_charger,
                    uiState.settings.targetPercent.formatPercentNumber(),
                )
                uiState.battery.percent >= uiState.settings.targetPercent -> stringResource(
                    R.string.monitoring_hint_reached,
                    uiState.settings.targetPercent.formatPercentNumber(),
                )
                else -> {
                    val remaining = (uiState.settings.targetPercent - uiState.battery.percent).coerceAtLeast(0)
                    stringResource(
                        R.string.monitoring_hint_charging_remaining,
                        uiState.settings.targetPercent.formatPercentNumber(),
                        remaining.formatPercentNumber(),
                    )
                }
            }

            Text(
                text = statusHint,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TargetPercentCard(
    targetPercent: Int,
    onTargetPercentChange: (Int) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    var sliderValue by remember(targetPercent) { mutableFloatStateOf(targetPercent.toFloat()) }
    val displayPercent = sliderValue.roundToInt().coerceIn(20, 100)

    val presets = listOf(
        80 to stringResource(R.string.target_preset_health),
        85 to stringResource(R.string.target_preset_85),
        90 to stringResource(R.string.target_preset_90),
        100 to stringResource(R.string.target_preset_100),
    )

    Surface(
        shape = MaterialTheme.shapes.large,
        color = colorScheme.surface,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(18.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.target_section_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onSurface,
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "${displayPercent.formatPercentNumber()}%",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }

            Slider(
                value = sliderValue,
                onValueChange = { sliderValue = it },
                onValueChangeFinished = {
                    onTargetPercentChange(sliderValue.roundToInt().coerceIn(20, 100))
                },
                valueRange = 20f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = colorScheme.primary,
                    activeTrackColor = colorScheme.primary,
                    inactiveTrackColor = colorScheme.surfaceVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("target_percent_slider"),
            )

            // Quick battery-health presets
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                presets.forEach { (value, label) ->
                    val isSelected = displayPercent == value
                    val chipBg by animateColorAsState(
                        targetValue = if (isSelected) colorScheme.primaryContainer else colorScheme.surfaceVariant,
                        label = "preset_bg_$value",
                    )
                    val chipText by animateColorAsState(
                        targetValue = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                        label = "preset_text_$value",
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = chipBg,
                        border = if (isSelected) {
                            BorderStroke(1.dp, colorScheme.primary)
                        } else {
                            null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                sliderValue = value.toFloat()
                                onTargetPercentChange(value)
                            }
                            .testTag("preset_chip_$value"),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = chipText,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            val tipText = when {
                displayPercent <= 82 -> stringResource(R.string.target_tip_optimal)
                displayPercent < 96 -> stringResource(R.string.target_tip_balanced)
                else -> stringResource(R.string.target_tip_full)
            }
            Text(
                text = tipText,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AlertModeCard(
    selectedMode: AlertMode,
    onModeSelect: (AlertMode) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = colorScheme.surface,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(18.dp),
        ) {
            Text(
                text = stringResource(R.string.alert_mode_title),
                style = MaterialTheme.typography.titleMedium,
                color = colorScheme.onSurface,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                AlertModeOption(
                    title = stringResource(R.string.alert_mode_notification_title),
                    description = stringResource(R.string.alert_mode_notification_desc),
                    icon = Icons.Rounded.NotificationsNone,
                    iconDescription = stringResource(R.string.cd_alert_notification_icon),
                    selected = selectedMode == AlertMode.NOTIFICATION,
                    onClick = { onModeSelect(AlertMode.NOTIFICATION) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("alert_mode_notification"),
                )

                AlertModeOption(
                    title = stringResource(R.string.alert_mode_alarm_title),
                    description = stringResource(R.string.alert_mode_alarm_desc),
                    icon = Icons.Rounded.Alarm,
                    iconDescription = stringResource(R.string.cd_alert_alarm_icon),
                    selected = selectedMode == AlertMode.ALARM,
                    onClick = { onModeSelect(AlertMode.ALARM) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("alert_mode_alarm"),
                )
            }
        }
    }
}

@Composable
private fun AlertModeOption(
    title: String,
    description: String,
    icon: ImageVector,
    iconDescription: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val containerColor by animateColorAsState(
        targetValue = if (selected) colorScheme.primaryContainer else colorScheme.surfaceVariant.copy(alpha = 0.6f),
        label = "mode_card_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colorScheme.primary else colorScheme.outlineVariant,
        label = "mode_card_border",
    )

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (selected) colorScheme.primary else colorScheme.surface,
                    ),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = iconDescription,
                    tint = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurface,
            )

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) {
                    colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                } else {
                    colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
private fun OptionsAndTestCard(
    alertMode: AlertMode,
    vibrateEnabled: Boolean,
    onlyWhenCharging: Boolean,
    isAlarmRinging: Boolean,
    onVibrateChange: (Boolean) -> Unit,
    onOnlyWhenChargingChange: (Boolean) -> Unit,
    onTestAlert: () -> Unit,
    onStopAlarm: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = colorScheme.surface,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
        ) {
            OptionSwitchRow(
                title = stringResource(R.string.option_vibration_title),
                subtitle = stringResource(R.string.option_vibration_desc),
                checked = vibrateEnabled,
                onCheckedChange = onVibrateChange,
                testTag = "vibrate_switch",
            )

            HorizontalDivider(
                color = colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 12.dp),
            )

            OptionSwitchRow(
                title = stringResource(R.string.option_only_charging_title),
                subtitle = stringResource(R.string.option_only_charging_desc),
                checked = onlyWhenCharging,
                onCheckedChange = onOnlyWhenChargingChange,
                testTag = "only_charging_switch",
            )

            HorizontalDivider(
                color = colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 14.dp),
            )

            FilledTonalButton(
                onClick = if (isAlarmRinging) onStopAlarm else onTestAlert,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (isAlarmRinging) {
                        colorScheme.tertiaryContainer
                    } else {
                        colorScheme.secondaryContainer
                    },
                    contentColor = if (isAlarmRinging) {
                        colorScheme.onTertiaryContainer
                    } else {
                        colorScheme.onSecondaryContainer
                    },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("test_alert_button"),
            ) {
                Icon(
                    imageVector = if (isAlarmRinging) {
                        Icons.Rounded.NotificationsOff
                    } else {
                        Icons.Rounded.PlayArrow
                    },
                    contentDescription = stringResource(R.string.cd_test_alert_icon),
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        isAlarmRinging -> stringResource(R.string.action_stop_alarm)
                        alertMode == AlertMode.ALARM -> stringResource(R.string.action_test_alarm)
                        else -> stringResource(R.string.action_test_notification)
                    },
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun OptionSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable { onCheckedChange(!checked) },
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colorScheme.onPrimary,
                checkedTrackColor = colorScheme.primary,
            ),
            modifier = Modifier.testTag(testTag),
        )
    }
}
