package com.magi.testapp.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import com.magi.core.service.MagiForegroundService
import com.magi.core.service.WakeLockManager
import com.magi.core.telemetry.ServiceEvent
import com.magi.core.websocket.MagiWebSocketClient
import com.magi.core.websocket.WebSocketState
import com.magi.testapp.MagiTestApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TestForegroundService : MagiForegroundService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var wakeLockManager: WakeLockManager
    private val wsClient = MagiWebSocketClient()
    private var heartbeatJob: Job? = null
    private var startTimeMs = 0L
    private var wsUrl: String = ""

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val event = when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> "screen_off"
                Intent.ACTION_SCREEN_ON -> "screen_on"
                else -> return
            }
            logServiceEvent(event, null)
        }
    }

    override fun onServiceStart(intent: Intent?) {
        startTimeMs = System.currentTimeMillis()
        wsUrl = intent?.getStringExtra("ws_url") ?: ""

        wakeLockManager = WakeLockManager(this)
        wakeLockManager.acquire("magi:t6-wakelock")

        // Publish initial state
        _isRunning.value = true
        _wakelockHeld.value = true
        _wsConnected.value = false

        // Screen on/off receiver
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        registerReceiver(screenReceiver, filter)

        // Connect WebSocket if URL provided
        if (wsUrl.isNotEmpty()) {
            wsClient.connect(wsUrl)
            // Track WS state changes
            scope.launch {
                wsClient.state.collect { state ->
                    _wsConnected.value = state is WebSocketState.Connected
                }
            }
        }

        // Heartbeat every 30s
        heartbeatJob = scope.launch {
            while (isActive) {
                delay(30_000)
                if (wsUrl.isNotEmpty()) {
                    wsClient.sendPing()
                }
                _wakelockHeld.value = wakeLockManager.isHeld
                logServiceEvent("service_heartbeat", null)
                _heartbeatLog.emit("heartbeat @ ${(System.currentTimeMillis() - startTimeMs) / 1000}s | ws=${_wsConnected.value} wl=${_wakelockHeld.value}")
            }
        }

        logServiceEvent("service_heartbeat", "service_started")
        scope.launch {
            _heartbeatLog.emit("service started, ws=$wsUrl")
        }
    }

    override fun onServiceStop() {
        logServiceEvent("service_killed", "on_destroy")
        heartbeatJob?.cancel()
        wsClient.disconnect()
        wakeLockManager.release()
        _isRunning.value = false
        _wakelockHeld.value = false
        _wsConnected.value = false
        scope.launch { _heartbeatLog.emit("service stopped") }
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: Exception) {}
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        logServiceEvent("service_killed", "task_removed")
        scope.launch { _heartbeatLog.emit("task removed") }
        super.onTaskRemoved(rootIntent)
    }

    override fun onTrimMemory(level: Int) {
        logServiceEvent("service_heartbeat", "trim_memory_$level")
        scope.launch { _heartbeatLog.emit("trim_memory level=$level") }
        super.onTrimMemory(level)
    }

    private fun logServiceEvent(eventType: String, trigger: String?) {
        val logger = MagiTestApplication.instance.logger
        val uptime = System.currentTimeMillis() - startTimeMs
        logger.log(
            ServiceEvent(
                event = eventType,
                uptimeMs = uptime,
                wsConnected = wsClient.state.value is WebSocketState.Connected,
                foregroundServiceAlive = true,
                wakelockHeld = wakeLockManager.isHeld,
                trigger = trigger
            )
        )
    }

    companion object {
        // Observable service state for UI
        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _wakelockHeld = MutableStateFlow(false)
        val wakelockHeld: StateFlow<Boolean> = _wakelockHeld.asStateFlow()

        private val _wsConnected = MutableStateFlow(false)
        val wsConnected: StateFlow<Boolean> = _wsConnected.asStateFlow()

        private val _heartbeatLog = MutableSharedFlow<String>(extraBufferCapacity = 64)
        val heartbeatLog: SharedFlow<String> = _heartbeatLog.asSharedFlow()

        fun start(context: Context, wsUrl: String = "") {
            val intent = Intent(context, TestForegroundService::class.java).apply {
                putExtra("ws_url", wsUrl)
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, TestForegroundService::class.java))
        }
    }
}
