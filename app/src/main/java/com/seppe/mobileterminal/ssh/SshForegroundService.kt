package com.seppe.mobileterminal.ssh

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.seppe.mobileterminal.MainActivity
import com.seppe.mobileterminal.R

/**
 * Keeps the SSH process alive when the user switches apps or briefly locks the screen.
 */
class SshForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISCONNECT -> {
                SshSessionManager.disconnect(applicationContext)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                val target = intent?.getStringExtra(EXTRA_TARGET) ?: "SSH session"
                startForeground(NOTIFICATION_ID, buildNotification(target))
            }
        }
        return START_STICKY
    }

    private fun buildNotification(target: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val disconnectIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, SshForegroundService::class.java).apply {
                action = ACTION_DISCONNECT
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("PocketSH Connected")
            .setContentText(target)
            .setSmallIcon(R.drawable.ic_stat_terminal)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(0, "Disconnect", disconnectIntent)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "SSH Connections",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps active SSH terminal sessions alive in the background"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "ssh_session_channel"
        private const val NOTIFICATION_ID = 1001
        private const val ACTION_START = "com.seppe.mobileterminal.action.START"
        private const val ACTION_STOP = "com.seppe.mobileterminal.action.STOP"
        private const val ACTION_DISCONNECT = "com.seppe.mobileterminal.action.DISCONNECT"
        private const val EXTRA_TARGET = "extra_target"

        fun start(context: Context, target: String) {
            val intent = Intent(context, SshForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TARGET, target)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, SshForegroundService::class.java))
        }
    }
}
