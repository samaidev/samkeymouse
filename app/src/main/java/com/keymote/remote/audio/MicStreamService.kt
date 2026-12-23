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

/** 前台服务：保活无线麦克风传输，通知栏标注正在使用麦克风。 */
class MicStreamService : Service() {

    companion object {
        private const val CH_ID = "keymote_mic"
        private const val NOTIF_ID = 43
        private const val ACTION_START = "start"
        private const val ACTION_STOP = "stop"

        fun start(ctx: Context, host: String, port: Int) {
            val i = Intent(ctx, MicStreamService::class.java).apply {
                action = ACTION_START
                putExtra("host", host)
                putExtra("port", port)
            }
            ContextCompat.startForegroundService(ctx, i)
        }

        fun stop(ctx: Context) {
            val i = Intent(ctx, MicStreamService::class.java).setAction(ACTION_STOP)
            ctx.startService(i)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIF_ID, buildNotification())
        }

        val i = intent ?: return START_NOT_STICKY
        when (i.action) {
            ACTION_STOP -> {
                MicStreamer.stop()
                stopSelf()
            }
            else -> {
                val host = i.getStringExtra("host") ?: return START_NOT_STICKY
                val port = i.getIntExtra("port", MicStreamer.DEFAULT_PORT)
                MicStreamer.start(host, port)
            }
        }
        return START_STICKY
    }

    private fun buildNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Notification.Builder(this, CH_ID)
        else Notification.Builder(this)
        return builder
            .setContentTitle(getString(R.string.notif_mic_title))
            .setContentText(getString(R.string.notif_mic_text))
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (mgr.getNotificationChannel(CH_ID) == null) {
                mgr.createNotificationChannel(
                    NotificationChannel(CH_ID, "Mic Stream", NotificationManager.IMPORTANCE_LOW)
                )
            }
        }
    }
}
