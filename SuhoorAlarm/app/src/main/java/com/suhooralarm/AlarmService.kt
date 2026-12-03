package com.suhooralarm

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.*

/** Plays the alarm sound (alarm volume stream) and shows a full-screen alarm. */
class AlarmService : Service() {
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISMISS -> { stopSelf(); return START_NOT_STICKY }
            ACTION_SNOOZE -> { AlarmScheduler.snooze(this, SNOOZE_MIN); stopSelf(); return START_NOT_STICKY }
        }
        val notif = buildNotification()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIF_ID, notif)
        }
        startRinging()
        handler.postDelayed({ stopSelf() }, 10 * 60_000L) // auto-stop after 10 min
        return START_NOT_STICKY
    }

    private fun startRinging() {
        if (player != null) return
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            )
            setDataSource(this@AlarmService, uri)
            isLooping = true
            prepare()
            start()
        }
        vibrator = if (Build.VERSION.SDK_INT >= 31)
            getSystemService(VibratorManager::class.java).defaultVibrator
        else @Suppress("DEPRECATION") getSystemService(Vibrator::class.java)
        vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 800), 0))
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Suhoor alarm", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null) // sound comes from MediaPlayer on the alarm stream
            }
        )
        val full = PendingIntent.getActivity(
            this, 0, Intent(this, RingActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val s = Settings.load(this)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_alarm)
            .setContentTitle("Time for suhoor")
            .setContentText(SuhoorPlanner.upcomingEnd(java.time.ZonedDateTime.now(), s)?.let {
                "Suhoor ends at " + it.format(java.time.format.DateTimeFormatter.ofPattern("h:mm a"))
            } ?: "Suhoor alarm")
            .setCategory(Notification.CATEGORY_ALARM)
            .setFullScreenIntent(full, true)
            .setContentIntent(full)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Snooze $SNOOZE_MIN min", actionIntent(ACTION_SNOOZE)).build())
            .addAction(Notification.Action.Builder(null, "Dismiss", actionIntent(ACTION_DISMISS)).build())
            .build()
    }

    private fun actionIntent(action: String) = PendingIntent.getService(
        this, action.hashCode(), Intent(this, AlarmService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE
    )

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        player?.run { runCatching { stop() }; release() }
        player = null
        vibrator?.cancel()
        sendBroadcast(Intent(ACTION_STOPPED).setPackage(packageName))
        super.onDestroy()
    }

    companion object {
        const val CHANNEL = "suhoor_alarm"
        const val NOTIF_ID = 42
        const val SNOOZE_MIN = 5
        const val ACTION_DISMISS = "com.suhooralarm.DISMISS"
        const val ACTION_SNOOZE = "com.suhooralarm.SNOOZE"
        const val ACTION_STOPPED = "com.suhooralarm.STOPPED"

        fun send(ctx: Context, action: String) =
            ctx.startService(Intent(ctx, AlarmService::class.java).setAction(action))
    }
}
