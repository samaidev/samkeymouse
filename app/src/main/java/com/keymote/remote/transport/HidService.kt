package com.keymote.remote.transport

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

/**
 * 前台服务：保活 HID Device 通道（connectedDevice 类型）。
 * HID 控制器实例挂在 ViewModel；本服务负责通知栏常驻，避免退后台后被系统回收。
 */
class HidService : Service() {

    companion object {
        private const val CH_ID = "keymote_hid"
        private const val NOTIF_ID = 44
        private const val ACTION_STOP = "stop"

        fun start(ctx: Context) {
            val i = Intent(ctx, HidService::class.java)
            ContextCompat.startForegroundService(ctx, i)
        }

        fun stop(ctx: Context) {
            ctx.startService(Intent(ctx, HidService::class.java).setAction(ACTION_STOP))
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } else {
            startForeground(NOTIF_ID, buildNotification())
        }
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun buildNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Notification.Builder(this, CH_ID)
        else Notification.Builder(this)
        return builder
            .setContentTitle(getString(R.string.hid_notif_title))
            .setContentText(getString(R.string.hid_notif_text))
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (mgr.getNotificationChannel(CH_ID) == null) {
                mgr.createNotificationChannel(
                    NotificationChannel(CH_ID, "HID Keymote", NotificationManager.IMPORTANCE_LOW)
                )
            }
        }
    }
}
