package com.magi.phone.service

import android.app.Notification
import android.content.Context
import android.content.Intent
import com.magi.core.service.MagiForegroundService
import com.magi.core.service.WakeLockManager

class PhoneForegroundService : MagiForegroundService() {

    private lateinit var wakeLockManager: WakeLockManager

    override fun buildNotification(): Notification {
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Magi Phone")
            .setContentText("Connected to coordinator")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()
    }

    override fun onServiceStart(intent: Intent?) {
        wakeLockManager = WakeLockManager(this)
        wakeLockManager.acquire("magi:phone-wakelock")
    }

    override fun onServiceStop() {
        wakeLockManager.release()
    }

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, PhoneForegroundService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, PhoneForegroundService::class.java))
        }
    }
}
