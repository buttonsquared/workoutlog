package com.buttonsquared.workoutlog.service

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.buttonsquared.workoutlog.MainActivity
import com.buttonsquared.workoutlog.R

object RestAlarm {
    const val CHANNEL_ID = "workoutlog_rest_alarm_v2"
    const val NOTIFICATION_ID = 4201
    private const val REQUEST_CODE_ALARM = 4201
    private const val REQUEST_CODE_STOP = 4202
    private const val REQUEST_CODE_OPEN = 4203
    private const val REQUEST_CODE_SHOW_INFO = 4204

    internal const val EXTRA_TITLE = "extra_title"
    internal const val EXTRA_BODY = "extra_body"
    const val EXTRA_STOP_ALARM = "extra_stop_alarm"
    internal const val ACTION_STOP_ALARM = "com.buttonsquared.workoutlog.ACTION_STOP_REST_ALARM"

    @Volatile
    var isRinging: Boolean = false
        internal set

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return

        // Sound and vibration are played directly on USAGE_ALARM by RestAlarmService
        // so the alarm loops continuously like the Clock timer until dismissed.
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Rest Timer Alarm",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Rings like a timer alarm when a workout rest period ends."
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    fun schedule(context: Context, seconds: Int, title: String, body: String) {
        cancel(context)
        if (seconds <= 0) return

        ensureChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, RestAlarmReceiver::class.java).apply {
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_ALARM,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val triggerWallClockMillis = System.currentTimeMillis() + seconds * 1000L
        val triggerElapsedMillis = SystemClock.elapsedRealtime() + seconds * 1000L
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        try {
            if (canExact) {
                val showIntent = PendingIntent.getActivity(
                    context,
                    REQUEST_CODE_SHOW_INFO,
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(triggerWallClockMillis, showIntent),
                    pendingIntent,
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerElapsedMillis,
                    pendingIntent,
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerElapsedMillis,
                pendingIntent,
            )
        }
    }

    fun startRinging(context: Context, title: String, body: String) {
        if (isRinging) return
        ensureChannel(context)
        val serviceIntent = Intent(context, RestAlarmService::class.java).apply {
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
        }
        try {
            ContextCompat.startForegroundService(context, serviceIntent)
        } catch (_: Exception) {
            // Fallback if background foreground-service start is restricted on this device.
            RestAlarmPlayer.start(context)
            postFallbackNotification(context, title, body)
        }
    }

    fun stopRinging(context: Context) {
        isRinging = false
        RestAlarmPlayer.stop()
        context.stopService(Intent(context, RestAlarmService::class.java))
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, RestAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_ALARM,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
        stopRinging(context)
    }

    internal fun buildAlarmNotification(context: Context, title: String, body: String): Notification {
        ensureChannel(context)
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_STOP_ALARM, true)
        }
        val tapPendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(context, RestAlarmActionReceiver::class.java).apply {
            action = ACTION_STOP_ALARM
        }
        val stopPendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_STOP,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body.ifBlank { "Time for your next set!" })
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(true)
            .setContentIntent(tapPendingIntent)
            .setDeleteIntent(stopPendingIntent)
            .addAction(0, "Stop Alarm", stopPendingIntent)
            .build()
    }

    private fun postFallbackNotification(context: Context, title: String, body: String) {
        try {
            NotificationManagerCompat.from(context)
                .notify(NOTIFICATION_ID, buildAlarmNotification(context, title, body))
        } catch (_: SecurityException) {
            // Notification permission was not granted.
        }
    }
}

internal object RestAlarmPlayer {
    private const val AUTO_STOP_MS = 60_000L

    private val handler = Handler(Looper.getMainLooper())
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var autoStopRunnable: Runnable? = null

    fun start(context: Context, onAutoStop: (() -> Unit)? = null) {
        stop()
        val appContext = context.applicationContext
        RestAlarm.isRinging = true

        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        if (alarmUri != null) {
            try {
                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    setDataSource(appContext, alarmUri)
                    isLooping = true
                    prepare()
                    start()
                }
            } catch (_: Exception) {
                mediaPlayer?.release()
                mediaPlayer = null
            }
        }

        try {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                manager.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator = vib
            val effect = VibrationEffect.createWaveform(longArrayOf(0, 500, 400), 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_ALARM)
                    .build()
                vib.vibrate(effect, attrs)
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(effect)
            }
        } catch (_: Exception) {
            // Ignore vibration failures on devices without vibrator.
        }

        val runnable = Runnable {
            stop()
            onAutoStop?.invoke()
        }
        autoStopRunnable = runnable
        handler.postDelayed(runnable, AUTO_STOP_MS)
    }

    fun stop() {
        autoStopRunnable?.let { handler.removeCallbacks(it) }
        autoStopRunnable = null

        try {
            mediaPlayer?.let { player ->
                if (player.isPlaying) player.stop()
                player.release()
            }
        } catch (_: Exception) {
        }
        mediaPlayer = null

        try {
            vibrator?.cancel()
        } catch (_: Exception) {
        }
        vibrator = null
        RestAlarm.isRinging = false
    }
}

class RestAlarmService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val title = intent?.getStringExtra(RestAlarm.EXTRA_TITLE) ?: "Rest over"
        val body = intent?.getStringExtra(RestAlarm.EXTRA_BODY) ?: "Time for your next set!"
        val notification = RestAlarm.buildAlarmNotification(this, title, body)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                RestAlarm.NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(RestAlarm.NOTIFICATION_ID, notification)
        }

        RestAlarmPlayer.start(this) {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        RestAlarmPlayer.stop()
        super.onDestroy()
    }
}

class RestAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(RestAlarm.EXTRA_TITLE) ?: "Rest over"
        val body = intent.getStringExtra(RestAlarm.EXTRA_BODY) ?: "Time for your next set!"
        RestAlarm.startRinging(context, title, body)
    }
}

class RestAlarmActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == RestAlarm.ACTION_STOP_ALARM) {
            RestAlarm.stopRinging(context)
        }
    }
}
