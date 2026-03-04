package com.magi.testapp.ui.t4

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.magi.core.telemetry.ThermalSampleEvent
import com.magi.core.thermal.ThermalMonitor
import com.magi.testapp.MagiTestApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun T4Screen(env: String) {
    val context = LocalContext.current
    val logger = MagiTestApplication.instance.logger
    val scope = rememberCoroutineScope()

    val thermal = remember { ThermalMonitor(context) }
    var running by remember { mutableStateOf(false) }
    var startTimeMs by remember { mutableLongStateOf(0L) }
    var elapsedMin by remember { mutableFloatStateOf(0f) }
    var cpuTemp by remember { mutableFloatStateOf(0f) }
    var batteryPct by remember { mutableIntStateOf(0) }
    var batteryTemp by remember { mutableFloatStateOf(0f) }
    var throttled by remember { mutableStateOf(false) }
    var memoryMb by remember { mutableIntStateOf(0) }
    var sampleCount by remember { mutableIntStateOf(0) }
    val tempHistory = remember { mutableStateListOf<Float>() }

    var loadJob by remember { mutableStateOf<Job?>(null) }
    var sampleJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            loadJob?.cancel()
            sampleJob?.cancel()
        }
    }

    fun startTest() {
        running = true
        startTimeMs = System.currentTimeMillis()

        // Simulated load: Canvas redraws at 10 FPS are implicit in Compose recomposition
        // Audio capture load
        loadJob = scope.launch(Dispatchers.IO) {
            try {
                val bufSize = AudioRecord.getMinBufferSize(
                    16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
                )
                if (bufSize > 0) {
                    val recorder = AudioRecord(
                        MediaRecorder.AudioSource.MIC, 16000,
                        AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufSize
                    )
                    recorder.startRecording()
                    val buf = ShortArray(bufSize)
                    while (isActive) {
                        recorder.read(buf, 0, buf.size)
                    }
                    recorder.stop()
                    recorder.release()
                }
            } catch (_: SecurityException) {
                // No RECORD_AUDIO permission — continue without audio load
            }
        }

        // Sampling loop (every 30s)
        sampleJob = scope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                elapsedMin = (now - startTimeMs) / 60000f
                cpuTemp = thermal.readCpuTempC() ?: 0f
                batteryPct = thermal.getBatteryPct()
                batteryTemp = thermal.getBatteryTempC()
                val thermalStatus = thermal.getThermalStatus()
                throttled = thermalStatus >= 2 // THERMAL_STATUS_MODERATE+
                memoryMb = thermal.getMemoryMb()
                tempHistory.add(cpuTemp)
                sampleCount++

                logger.log(
                    ThermalSampleEvent(
                        cpuTempC = cpuTemp,
                        batteryPct = batteryPct,
                        batteryTempC = batteryTemp,
                        cpuFreqMhz = thermal.readCpuFreqMhz(),
                        throttled = throttled,
                        elapsedMin = elapsedMin,
                        processAlive = true,
                        memoryMb = memoryMb,
                        trimMemoryLevel = null
                    )
                )

                // Stop after 45 min
                if (elapsedMin >= 45f) {
                    loadJob?.cancel()
                    running = false
                    break
                }
                delay(30_000)
            }
        }
    }

    fun stopTest() {
        running = false
        loadJob?.cancel()
        sampleJob?.cancel()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            "T4: Thermal Endurance",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            "Samples: $sampleCount | Env: $env",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Stats
        val tempColor = when {
            cpuTemp >= 45 -> Color.Red
            cpuTemp >= 38 -> Color(0xFFFFB300)
            else -> Color(0xFF00E676)
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Elapsed", style = MaterialTheme.typography.labelSmall)
                Text("%.1f min".format(elapsedMin), style = MaterialTheme.typography.titleMedium)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("CPU Temp", style = MaterialTheme.typography.labelSmall)
                Text("%.1f°C".format(cpuTemp), style = MaterialTheme.typography.titleMedium, color = tempColor)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Battery", style = MaterialTheme.typography.labelSmall)
                Text("$batteryPct% / %.1f°C".format(batteryTemp), style = MaterialTheme.typography.titleMedium)
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Throttled", style = MaterialTheme.typography.labelSmall)
                Text(
                    if (throttled) "YES" else "No",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (throttled) Color.Red else Color(0xFF00E676)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Memory", style = MaterialTheme.typography.labelSmall)
                Text("$memoryMb MB", style = MaterialTheme.typography.titleMedium)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Temperature chart
        if (tempHistory.isNotEmpty()) {
            Text("Temperature Curve", style = MaterialTheme.typography.labelSmall)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            ) {
                val maxTemp = (tempHistory.maxOrNull() ?: 50f).coerceAtLeast(50f)
                val minTemp = (tempHistory.minOrNull() ?: 20f).coerceAtMost(20f)
                val range = (maxTemp - minTemp).coerceAtLeast(1f)
                val stepX = if (tempHistory.size > 1) size.width / (tempHistory.size - 1) else size.width
                tempHistory.forEachIndexed { i, temp ->
                    if (i > 0) {
                        val x1 = (i - 1) * stepX
                        val y1 = size.height * (1 - (tempHistory[i - 1] - minTemp) / range)
                        val x2 = i * stepX
                        val y2 = size.height * (1 - (temp - minTemp) / range)
                        drawLine(
                            color = Color(0xFF4FC3F7),
                            start = Offset(x1, y1),
                            end = Offset(x2, y2),
                            strokeWidth = 2f
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = { if (running) stopTest() else startTest() },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (running) Color(0xFFC62828) else MaterialTheme.colorScheme.primary
            )
        ) {
            Text(if (running) "STOP TEST" else "START TEST")
        }
    }
}
