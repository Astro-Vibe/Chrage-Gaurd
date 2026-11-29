package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.formatPercentNumber
import com.example.ui.AlarmActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

object AlertController {

    const val CHANNEL_ALERT_ID = "chargeban_alert_channel"
    const val NOTIFICATION_ALERT_ID = 1002

    private const val ALARM_WAKELOCK_TIMEOUT_MS = 5 * 60 * 1000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _isAlarmRinging = MutableStateFlow(false)
    val isAlarmRinging: StateFlow<Boolean> = _isAlarmRinging.asStateFlow()

    private val _isTestAlarm = MutableStateFlow(false)
    val isTestAlarm: StateFlow<Boolean> = _isTestAlarm.asStateFlow()

    private val _alarmBatteryPercent = MutableStateFlow(0)
    val alarmBatteryPercent: StateFlow<Int> = _alarmBatteryPercent.asStateFlow()

    private val _alarmTargetPercent = MutableStateFlow(85)
    val alarmTargetPercent: StateFlow<Int> = _alarmTargetPercent.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var activeRingtone: Ringtone? = null
    private var fallbackToneJob: Job? = null
    private var toneGenerator: ToneGenerator? = null
    private var alarmWakeLock: PowerManager.WakeLock? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    fun ensureNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        // Remove legacy ongoing monitor channel if it existed from earlier installs
        manager.deleteNotificationChannel("chargeban_monitor_channel")

        val alertChannel = NotificationChannel(
            CHANNEL_ALERT_ID,
            context.getString(R.string.channel_alert_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.channel_alert_desc)
            enableVibration(true)
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        manager.createNotificationChannel(alertChannel)
    }

    fun triggerNotification(
        context: Context,
        batteryPercent: Int,
        targetPercent: Int,
        vibrate: Boolean,
        isTest: Boolean = false,
    ) {
        val appCtx = context.applicationContext
        ensureNotificationChannels(appCtx)

        val title = if (isTest) {
            appCtx.getString(R.string.notif_alert_test_title)
        } else {
            appCtx.getString(R.string.notif_alert_title, batteryPercent.formatPercentNumber())
        }
        val body = if (isTest) {
            appCtx.getString(R.string.notif_alert_test_body)
        } else {
            appCtx.getString(R.string.notif_alert_body, targetPercent.formatPercentNumber())
        }

        val openAppIntent = PendingIntent.getActivity(
            appCtx,
            2,
            Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(appCtx, CHANNEL_ALERT_ID)
            .setSmallIcon(R.drawable.ic_notif_battery)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .setDefaults(
                if (vibrate) NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE
                else NotificationCompat.DEFAULT_SOUND
            )
            .build()

        postNotificationIfPermitted(appCtx, NOTIFICATION_ALERT_ID, notification)
        if (vibrate) {
            vibrateOnce(appCtx)
        }
    }

    fun startAlarm(
        context: Context,
        batteryPercent: Int,
        targetPercent: Int,
        vibrate: Boolean,
        isTest: Boolean = false,
    ) {
        val appCtx = context.applicationContext
        stopAlarm(appCtx)
        ensureNotificationChannels(appCtx)

        _alarmBatteryPercent.value = batteryPercent
        _alarmTargetPercent.value = targetPercent
        _isTestAlarm.value = isTest
        _isAlarmRinging.value = true

        acquireAlarmWakeLock(appCtx)
        requestAlarmAudioFocus(appCtx)

        val playedMedia = startAlarmAudio(appCtx)
        val playedRingtone = if (!playedMedia) startRingtoneFallback(appCtx) else false
        if (!playedMedia && !playedRingtone) {
            startFallbackClockTone()
        }

        if (vibrate) {
            startRepeatingVibration(appCtx)
        }

        val alarmActivityIntent = AlarmActivity.createIntent(
            context = appCtx,
            batteryPercent = batteryPercent,
            targetPercent = targetPercent,
            isTest = isTest,
        )

        // Launch full-screen clock-style alarm screen immediately if permitted
        try {
            appCtx.startActivity(alarmActivityIntent)
        } catch (_: Exception) {
            // Will be opened via fullScreenIntent notification below when app is in background
        }

        val title = if (isTest) {
            appCtx.getString(R.string.notif_alert_test_title)
        } else {
            appCtx.getString(R.string.notif_alert_title, batteryPercent.formatPercentNumber())
        }
        val body = if (isTest) {
            appCtx.getString(R.string.alarm_test_ringing_subtitle)
        } else {
            appCtx.getString(R.string.notif_alert_body, targetPercent.formatPercentNumber())
        }

        val fullScreenPendingIntent = PendingIntent.getActivity(
            appCtx,
            3,
            alarmActivityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopAlarmIntent = PendingIntent.getBroadcast(
            appCtx,
            4,
            Intent(appCtx, BatteryCheckReceiver::class.java).apply {
                action = BatteryCheckReceiver.ACTION_STOP_ALARM
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(appCtx, CHANNEL_ALERT_ID)
            .setSmallIcon(R.drawable.ic_notif_battery)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setSilent(true)
            .setContentIntent(fullScreenPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .addAction(
                0,
                appCtx.getString(R.string.action_stop_alarm),
                stopAlarmIntent,
            )
            .build()

        postNotificationIfPermitted(appCtx, NOTIFICATION_ALERT_ID, notification)
    }

    fun stopAlarm(context: Context) {
        val appCtx = context.applicationContext
        _isAlarmRinging.value = false
        _isTestAlarm.value = false

        try {
            mediaPlayer?.let { player ->
                if (player.isPlaying) {
                    player.stop()
                }
                player.release()
            }
        } catch (_: Exception) {
            // Safe cleanup
        } finally {
            mediaPlayer = null
        }

        try {
            activeRingtone?.stop()
        } catch (_: Exception) {
            // Safe cleanup
        } finally {
            activeRingtone = null
        }

        fallbackToneJob?.cancel()
        fallbackToneJob = null
        try {
            toneGenerator?.release()
        } catch (_: Exception) {
            // Safe cleanup
        } finally {
            toneGenerator = null
        }

        abandonAlarmAudioFocus(appCtx)
        releaseAlarmWakeLock()
        stopVibration(appCtx)
        NotificationManagerCompat.from(appCtx).cancel(NOTIFICATION_ALERT_ID)
    }

    private fun acquireAlarmWakeLock(context: Context) {
        try {
            releaseAlarmWakeLock()
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            alarmWakeLock = powerManager?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "ChargeGuard::AlarmWakeLock",
            )?.apply {
                setReferenceCounted(false)
                acquire(ALARM_WAKELOCK_TIMEOUT_MS)
            }
        } catch (_: Exception) {
            // Best-effort wake lock
        }
    }

    private fun releaseAlarmWakeLock() {
        try {
            alarmWakeLock?.let { lock ->
                if (lock.isHeld) {
                    lock.release()
                }
            }
        } catch (_: Exception) {
            // Safe cleanup
        } finally {
            alarmWakeLock = null
        }
    }

    private fun requestAlarmAudioFocus(context: Context) {
        try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .build()
                audioFocusRequest = request
                audioManager.requestAudioFocus(request)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_ALARM,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
                )
            }
        } catch (_: Exception) {
            // Best-effort audio focus
        }
    }

    private fun abandonAlarmAudioFocus(context: Context) {
        try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(null)
            }
        } catch (_: Exception) {
            // Safe cleanup
        }
    }

    private fun startAlarmAudio(context: Context): Boolean {
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return false

        return try {
            val player = MediaPlayer().apply {
                setWakeMode(context.applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(context.applicationContext, alarmUri)
                isLooping = true
                prepare()
                start()
            }
            mediaPlayer = player
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun startRingtoneFallback(context: Context): Boolean {
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return false

        return try {
            val ringtone = RingtoneManager.getRingtone(context.applicationContext, alarmUri)
                ?: return false
            ringtone.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ringtone.isLooping = true
            }
            ringtone.play()
            activeRingtone = ringtone
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun startFallbackClockTone() {
        fallbackToneJob?.cancel()
        fallbackToneJob = scope.launch(Dispatchers.Default) {
            try {
                val generator = ToneGenerator(AudioManager.STREAM_ALARM, 90)
                toneGenerator = generator
                while (isActive) {
                    generator.startTone(ToneGenerator.TONE_PROP_BEEP2, 350)
                    delay(450)
                    if (!isActive) break
                    generator.startTone(ToneGenerator.TONE_PROP_BEEP2, 350)
                    delay(950)
                }
            } catch (_: Exception) {
                // Device audio unavailable
            }
        }
    }

    private fun getVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(VibratorManager::class.java)
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun vibrateOnce(context: Context) {
        val vibrator = getVibrator(context) ?: return
        if (!vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 220, 140, 220), -1))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(longArrayOf(0, 220, 140, 220), -1)
        }
    }

    private fun startRepeatingVibration(context: Context) {
        val vibrator = getVibrator(context) ?: return
        if (!vibrator.hasVibrator()) return
        val pattern = longArrayOf(0, 500, 400, 500, 700)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(pattern, 0)
        }
    }

    private fun stopVibration(context: Context) {
        try {
            getVibrator(context)?.cancel()
        } catch (_: Exception) {
            // Safe cleanup
        }
    }

    private fun postNotificationIfPermitted(
        context: Context,
        id: Int,
        notification: Notification,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Permission revoked
        }
    }
}
