package com.magi.core.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.IBinder

/**
 * Base foreground service with notification channel setup.
 * Subclasses override [onServiceStart] and [onServiceStop].
 */
abstract class MagiForegroundService : Service() {

    companion object {
        const val CHANNEL_ID = "magi_foreground"
        const val NOTIFICATION_ID = 1
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = buildNotification()
        startForeground(NOTIFICATION_ID, notification)
        onServiceStart(intent)
        return START_STICKY
    }

    override fun onDestroy() {
        onServiceStop()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Magi Service",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps Magi test running in background"
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(channel)
    }

    protected open fun buildNotification(): Notification {
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Magi Test")
            .setContentText("Test running…")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()
    }

    abstract fun onServiceStart(intent: Intent?)
    abstract fun onServiceStop()
}
