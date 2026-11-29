package com.example.ui

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ChargePreferencesRepository
import com.example.model.ChargeSettings
import com.example.model.formatPercentNumber
import com.example.service.AlertController
import com.example.ui.theme.ChargeBanTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AlarmActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        configureLockScreenWindow()
        enableEdgeToEdge()

        val initialBattery = intent.getIntExtra(
            EXTRA_BATTERY_PERCENT,
            AlertController.alarmBatteryPercent.value,
        )
        val initialTarget = intent.getIntExtra(
            EXTRA_TARGET_PERCENT,
            AlertController.alarmTargetPercent.value,
        )
        val initialIsTest = intent.getBooleanExtra(
            EXTRA_IS_TEST,
            AlertController.isTestAlarm.value,
        )

        val preferencesRepository = ChargePreferencesRepository(applicationContext)

        setContent {
            val settings by preferencesRepository.settingsFlow.collectAsStateWithLifecycle(
                initialValue = ChargeSettings(),
            )
            val isRinging by AlertController.isAlarmRinging.collectAsStateWithLifecycle()
            val liveBattery by AlertController.alarmBatteryPercent.collectAsStateWithLifecycle()
            val liveTarget by AlertController.alarmTargetPercent.collectAsStateWithLifecycle()
            val liveIsTest by AlertController.isTestAlarm.collectAsStateWithLifecycle()

            val systemDark = isSystemInDarkTheme()
            val isDarkTheme = settings.isDarkTheme ?: systemDark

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

            // Close full-screen alarm automatically when stopped externally (e.g. notification or unplug)
            LaunchedEffect(isRinging) {
                if (!isRinging) {
                    finish()
                }
            }

            val dismissAction = {
                AlertController.stopAlarm(applicationContext)
                finish()
            }

            BackHandler {
                dismissAction()
            }

            ChargeBanTheme(darkTheme = isDarkTheme) {
                AlarmFullScreenContent(
                    batteryPercent = if (liveBattery > 0) liveBattery else initialBattery,
                    targetPercent = if (liveTarget > 0) liveTarget else initialTarget,
                    isTest = liveIsTest || initialIsTest,
                    onDismiss = dismissAction,
                )
            }
        }
    }

    private fun configureLockScreenWindow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    companion object {
        private const val EXTRA_BATTERY_PERCENT = "extra_battery_percent"
        private const val EXTRA_TARGET_PERCENT = "extra_target_percent"
        private const val EXTRA_IS_TEST = "extra_is_test"

        fun createIntent(
            context: Context,
            batteryPercent: Int,
            targetPercent: Int,
            isTest: Boolean,
        ): Intent {
            return Intent(context, AlarmActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_BATTERY_PERCENT, batteryPercent)
                putExtra(EXTRA_TARGET_PERCENT, targetPercent)
                putExtra(EXTRA_IS_TEST, isTest)
            }
        }
    }
}

@Composable
private fun AlarmFullScreenContent(
    batteryPercent: Int,
    targetPercent: Int,
    isTest: Boolean,
    onDismiss: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    var currentTimeText by remember { mutableStateOf(formatCurrentTime()) }

    LaunchedEffect(Unit) {
        while (true) {
            currentTimeText = formatCurrentTime()
            delay(15_000L)
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "alarm_rings")
    val ring1Progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ring_1",
    )
    val ring2Progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, delayMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ring_2",
    )

    val ringColor = colorScheme.primary
    val accentGlow = colorScheme.tertiary

    Surface(
        color = colorScheme.background,
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colorScheme.background,
                            colorScheme.primaryContainer.copy(alpha = 0.25f),
                            colorScheme.background,
                        )
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp, vertical = 28.dp),
            ) {
                // Top clock & brand header
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = currentTimeText,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onBackground,
                        maxLines = 1,
                    )
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.labelLarge,
                        color = colorScheme.primary,
                    )
                }

                // Center pulsing alarm hero
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(210.dp),
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val maxRadius = size.minDimension / 2f
                            val minRadius = size.minDimension * 0.24f

                            val r1 = minRadius + (maxRadius - minRadius) * ring1Progress
                            drawCircle(
                                color = ringColor.copy(alpha = (1f - ring1Progress) * 0.42f),
                                radius = r1,
                            )

                            val r2 = minRadius + (maxRadius - minRadius) * ring2Progress
                            drawCircle(
                                color = accentGlow.copy(alpha = (1f - ring2Progress) * 0.30f),
                                radius = r2,
                            )
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(104.dp)
                                .clip(CircleShape)
                                .background(colorScheme.primaryContainer),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Alarm,
                                contentDescription = stringResource(R.string.cd_alarm_active_icon),
                                tint = colorScheme.primary,
                                modifier = Modifier.size(52.dp),
                            )
                        }
                    }

                    val percentText = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                fontSize = 56.sp,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onBackground,
                            )
                        ) {
                            append(batteryPercent.formatPercentNumber())
                        }
                        withStyle(
                            SpanStyle(
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Medium,
                                color = colorScheme.onSurfaceVariant,
                            )
                        ) {
                            append("%")
                        }
                    }

                    Text(
                        text = percentText,
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.Center,
                    )

                    Text(
                        text = if (isTest) {
                            stringResource(R.string.alarm_screen_test_title)
                        } else {
                            stringResource(R.string.alarm_screen_title)
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )

                    Text(
                        text = if (isTest) {
                            stringResource(R.string.alarm_test_ringing_subtitle)
                        } else {
                            stringResource(R.string.alarm_screen_subtitle)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = stringResource(
                                R.string.alarm_screen_target_badge,
                                targetPercent.formatPercentNumber(),
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.tertiary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                    }
                }

                // Bottom large effortless dismiss button
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.widthIn(max = 420.dp),
                ) {
                    Text(
                        text = stringResource(R.string.alarm_screen_dismiss_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )

                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(34.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary,
                        ),
                        contentPadding = PaddingValues(vertical = 18.dp, horizontal = 28.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp)
                            .testTag("alarm_screen_dismiss_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            modifier = Modifier.size(26.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.action_stop_alarm),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

private fun formatCurrentTime(): String {
    val formatter = SimpleDateFormat("HH:mm", Locale.US)
    return formatter.format(Date())
}
