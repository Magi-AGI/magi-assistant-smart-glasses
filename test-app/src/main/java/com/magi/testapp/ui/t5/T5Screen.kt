package com.magi.testapp.ui.t5

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.magi.core.telemetry.NetworkEvent
import com.magi.core.websocket.MagiWebSocketClient
import com.magi.core.websocket.WebSocketState
import com.magi.testapp.MagiTestApplication
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.NetworkInterface

@Composable
fun T5Screen(env: String) {
    val logger = MagiTestApplication.instance.logger
    val scope = rememberCoroutineScope()

    var serverUrl by remember { mutableStateOf("ws://10.0.0.52:9090") }
    var connected by remember { mutableStateOf(false) }
    var latencyMs by remember { mutableLongStateOf(0L) }
    var minLatency by remember { mutableLongStateOf(Long.MAX_VALUE) }
    var maxLatency by remember { mutableLongStateOf(0L) }
    var totalPings by remember { mutableIntStateOf(0) }
    var receivedPongs by remember { mutableIntStateOf(0) }
    var packetLossPct by remember { mutableFloatStateOf(0f) }
    var tailscaleStatus by remember { mutableStateOf("unknown") }
    var reconnectMs by remember { mutableLongStateOf(0L) }
    val logLines = remember { mutableStateListOf<String>() }

    val wsClient = remember { MagiWebSocketClient() }
    var pingJob by remember { mutableStateOf<Job?>(null) }

    fun addLog(msg: String) {
        logLines.add(0, msg)
        if (logLines.size > 100) logLines.removeAt(logLines.size - 1)
    }

    fun detectTailscale(): String {
        // Check for tailscale0 interface
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val ni = interfaces.nextElement()
                if (ni.name == "tailscale0" || ni.name.startsWith("ts")) {
                    return "direct"
                }
            }
        } catch (_: Exception) {}
        return "offline"
    }

    fun logNetworkEvent(event: String, latMs: Long? = null, lossP: Float? = null, reconnMs: Long? = null) {
        logger.log(
            NetworkEvent(
                event = event,
                tailscaleType = tailscaleStatus,
                derpRegion = null,
                latencyMs = latMs,
                packetLossPct = lossP,
                connectionType = "unknown",
                reconnectMs = reconnMs,
                routeTable = null
            )
        )
    }

    // Monitor WebSocket state changes for error feedback
    LaunchedEffect(Unit) {
        wsClient.state.collect { state ->
            when (state) {
                is WebSocketState.Connecting -> addLog("Connecting to $serverUrl...")
                is WebSocketState.Connected -> addLog("Connected!")
                is WebSocketState.Failed -> addLog("FAILED: ${state.reason}")
                is WebSocketState.Disconnected -> if (connected) addLog("Disconnected")
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            pingJob?.cancel()
            wsClient.disconnect()
        }
    }

    fun startPinging() {
        connected = true
        tailscaleStatus = detectTailscale()
        wsClient.connect(serverUrl) { rtt ->
            latencyMs = rtt
            receivedPongs++
            if (rtt < minLatency) minLatency = rtt
            if (rtt > maxLatency) maxLatency = rtt
            addLog("pong: ${rtt}ms")
            logNetworkEvent("network_sample", latMs = rtt)
        }

        pingJob = scope.launch {
            // Wait for connection
            delay(1000)
            while (isActive) {
                wsClient.sendPing()
                totalPings++
                delay(100) // 100ms interval for packet loss measurement
                if (totalPings > 0) {
                    packetLossPct = ((totalPings - receivedPongs).toFloat() / totalPings) * 100f
                }
            }
        }
    }

    fun stopPinging() {
        connected = false
        pingJob?.cancel()
        wsClient.disconnect()
    }

    fun testReconnect() {
        scope.launch {
            addLog("Forcing disconnect for reconnect test...")
            val disconnectTime = System.currentTimeMillis()
            logNetworkEvent("ws_disconnect")
            wsClient.forceClose()

            // Wait for auto-reconnect
            var waited = 0L
            while (waited < 30_000) {
                delay(100)
                waited += 100
                if (wsClient.state.value == WebSocketState.Connected) {
                    reconnectMs = System.currentTimeMillis() - disconnectTime
                    addLog("Reconnected in ${reconnectMs}ms")
                    logNetworkEvent("ws_reconnect", reconnMs = reconnectMs)
                    return@launch
                }
            }
            addLog("Reconnect FAILED after 30s")
            logNetworkEvent("ws_reconnect", reconnMs = -1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            "T5: Network / Routing",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            "Env: $env | Tailscale: $tailscaleStatus",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = serverUrl,
            onValueChange = { serverUrl = it },
            label = { Text("Echo Server URL") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Stats
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text("RTT", style = MaterialTheme.typography.labelSmall)
                Text("${latencyMs}ms", style = MaterialTheme.typography.titleMedium)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Min/Max", style = MaterialTheme.typography.labelSmall)
                val minStr = if (minLatency == Long.MAX_VALUE) "-" else "${minLatency}"
                Text("${minStr}/${maxLatency}ms", style = MaterialTheme.typography.titleMedium)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Loss", style = MaterialTheme.typography.labelSmall)
                Text(
                    "%.1f%%".format(packetLossPct),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (packetLossPct > 10) Color.Red else Color(0xFF00E676)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { if (connected) stopPinging() else startPinging() },
                modifier = Modifier.weight(1f).padding(end = 4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (connected) Color(0xFFC62828) else MaterialTheme.colorScheme.primary
                )
            ) {
                Text(if (connected) "STOP" else "START")
            }
            Button(
                onClick = { testReconnect() },
                modifier = Modifier.weight(1f).padding(start = 4.dp),
                enabled = connected
            ) {
                Text("RECONNECT TEST")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text("Log:", style = MaterialTheme.typography.labelSmall)
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(logLines) { line ->
                Text(line, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
