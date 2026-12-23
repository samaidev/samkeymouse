package com.keymote.remote.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.keymote.remote.R

/** 前台服务：保活局域网音箱接收，通知栏显示播放状态。 */
class AudioReceiverService : Service() {

    companion object {
        private const val CH_ID = "keymote_audio"
        private const val NOTIF_ID = 42
        private const val ACTION_START = "start"
        private const val ACTION_STOP = "stop"

        fun start(ctx: Context) {
            val i = Intent(ctx, AudioReceiverService::class.java).putExtra("action", ACTION_START)
            ContextCompat.startForegroundService(ctx, i)
        }

        fun stop(ctx: Context) {
            val i = Intent(ctx, AudioReceiverService::class.java).putExtra("action", ACTION_STOP)
            ctx.startService(i)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIF_ID, buildNotification())
        }

        when (intent?.getStringExtra("action")) {
            ACTION_STOP -> {
                AudioReceiver.stop()
                stopSelf()
            }
            else -> AudioReceiver.start()
        }
        return START_STICKY
    }

    private fun buildNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Notification.Builder(this, CH_ID)
        else Notification.Builder(this)
        return builder
            .setContentTitle(getString(R.string.notif_speaker_title))
            .setContentText(getString(R.string.notif_speaker_text))
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode)
            .setOngoing(true)
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (mgr.getNotificationChannel(CH_ID) == null) {
                mgr.createNotificationChannel(
                    NotificationChannel(CH_ID, "Audio Receiver", NotificationManager.IMPORTANCE_LOW)
                )
            }
        }
    }
}
