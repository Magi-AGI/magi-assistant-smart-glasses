package com.magi.glasses.service

import android.app.Notification
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import com.magi.core.service.MagiForegroundService
import com.magi.core.service.WakeLockManager
import com.magi.core.coordinator.CoordinatorClient
import com.magi.core.coordinator.CoordinatorState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class GlassesForegroundService : MagiForegroundService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var wakeLockManager: WakeLockManager

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> _screenOn.value = false
                Intent.ACTION_SCREEN_ON -> _screenOn.value = true
            }
        }
    }

    override fun buildNotification(): Notification {
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Magi Glasses")
            .setContentText("Connected to coordinator")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()
    }

    override fun onServiceStart(intent: Intent?) {
        wakeLockManager = WakeLockManager(this)
        wakeLockManager.acquire("magi:glasses-wakelock")

        _isRunning.value = true
        _wakelockHeld.value = true
        _screenOn.value = true

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        registerReceiver(screenReceiver, filter)
    }

    override fun onServiceStop() {
        // Connection lifecycle managed by GlassesActivity
        wakeLockManager.release()
        _isRunning.value = false
        _wakelockHeld.value = false
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: Exception) {}
    }

    companion object {
        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _wakelockHeld = MutableStateFlow(false)
        val wakelockHeld: StateFlow<Boolean> = _wakelockHeld.asStateFlow()

        private val _screenOn = MutableStateFlow(true)
        val screenOn: StateFlow<Boolean> = _screenOn.asStateFlow()

        // Shared coordinator client — set by GlassesActivity before starting service
        internal var _coordinatorClient: CoordinatorClient? = null

        fun start(context: Context) {
            val intent = Intent(context, GlassesForegroundService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, GlassesForegroundService::class.java))
        }
    }
}
