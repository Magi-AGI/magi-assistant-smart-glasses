package com.magi.testapp.ui.t6

import android.os.PowerManager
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.magi.testapp.service.TestForegroundService
import kotlinx.coroutines.delay

@Composable
fun T6Screen(env: String) {
    val context = LocalContext.current

    // Read live state from the service's companion StateFlows
    val serviceRunning by TestForegroundService.isRunning.collectAsState()
    val wakelockHeld by TestForegroundService.wakelockHeld.collectAsState()
    val wsConnected by TestForegroundService.wsConnected.collectAsState()

    var wsUrl by remember { mutableStateOf("ws://100.64.0.1:9090") }
    var startTimeMs by remember { mutableLongStateOf(0L) }
    var uptimeStr by remember { mutableStateOf("0s") }
    val logLines = remember { mutableStateListOf<String>() }

    // Screen state via PowerManager
    val powerManager = remember {
        context.getSystemService(android.content.Context.POWER_SERVICE) as PowerManager
    }
    var screenOn by remember { mutableStateOf(true) }

    fun addLog(msg: String) {
        logLines.add(0, msg)
        if (logLines.size > 200) logLines.removeAt(logLines.size - 1)
    }

    // Collect heartbeat events from service
    LaunchedEffect(Unit) {
        TestForegroundService.heartbeatLog.collect { msg ->
            addLog(msg)
        }
    }

    // Uptime ticker + screen state poller
    LaunchedEffect(serviceRunning) {
        if (serviceRunning && startTimeMs == 0L) {
            startTimeMs = System.currentTimeMillis()
        }
        while (serviceRunning) {
            val elapsed = (System.currentTimeMillis() - startTimeMs) / 1000
            val min = elapsed / 60
            val sec = elapsed % 60
            uptimeStr = "${min}m ${sec}s"
            screenOn = powerManager.isInteractive
            delay(1000)
        }
        if (!serviceRunning) {
            startTimeMs = 0L
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            "T6: Foreground Service Persistence",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            "Env: $env",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = wsUrl,
            onValueChange = { wsUrl = it },
            label = { Text("Echo Server URL (optional)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            enabled = !serviceRunning
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Status dashboard — reads actual service state
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Service", style = MaterialTheme.typography.labelSmall)
                Text(
                    if (serviceRunning) "RUNNING" else "STOPPED",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (serviceRunning) Color(0xFF00E676) else Color.Gray
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Uptime", style = MaterialTheme.typography.labelSmall)
                Text(uptimeStr, style = MaterialTheme.typography.titleMedium)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("WakeLock", style = MaterialTheme.typography.labelSmall)
                Text(
                    if (wakelockHeld) "HELD" else "Released",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (wakelockHeld) Color(0xFF00E676) else Color.Gray
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Screen", style = MaterialTheme.typography.labelSmall)
                Text(
                    if (screenOn) "ON" else "OFF",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("WebSocket", style = MaterialTheme.typography.labelSmall)
                Text(
                    if (wsConnected) "CONNECTED" else "Disconnected",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (wsConnected) Color(0xFF00E676) else Color.Gray
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = {
                if (serviceRunning) {
                    TestForegroundService.stop(context)
                    addLog("Service stop requested")
                } else {
                    TestForegroundService.start(context, wsUrl)
                    startTimeMs = System.currentTimeMillis()
                    addLog("Service start requested with ws=$wsUrl")
                }
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (serviceRunning) Color(0xFFC62828) else MaterialTheme.colorScheme.primary
            )
        ) {
            Text(if (serviceRunning) "STOP SERVICE" else "START SERVICE")
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text("Heartbeat Log:", style = MaterialTheme.typography.labelSmall)
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(logLines) { line ->
                Text(line, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
