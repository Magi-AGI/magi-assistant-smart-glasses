package com.magi.core.service

import android.content.Context
import android.os.PowerManager

class WakeLockManager(context: Context) {

    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private var wakeLock: PowerManager.WakeLock? = null

    val isHeld: Boolean get() = wakeLock?.isHeld == true

    fun acquire(tag: String = "magi:test-wakelock") {
        if (wakeLock == null) {
            wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, tag)
        }
        if (!isHeld) {
            wakeLock?.acquire(4 * 60 * 60 * 1000L) // 4 hour max
        }
    }

    fun release() {
        if (isHeld) {
            wakeLock?.release()
        }
    }

    val isScreenOn: Boolean get() = powerManager.isInteractive
}
