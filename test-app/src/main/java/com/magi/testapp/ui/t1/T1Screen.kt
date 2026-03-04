package com.magi.testapp.ui.t1

import android.view.KeyEvent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.magi.core.telemetry.KeypressEvent
import com.magi.testapp.MagiTestApplication
import com.magi.testapp.MainActivity
import com.magi.testapp.input.KeyEventData

@Composable
fun T1Screen(env: String) {
    val context = LocalContext.current
    val activity = context as? MainActivity
    val logger = MagiTestApplication.instance.logger

    val events = remember { mutableStateListOf<KeyEventData>() }
    val counters = remember { mutableStateMapOf<String, Int>() }
    val downTimestamps = remember { mutableStateMapOf<Int, Long>() }
    var totalEvents by remember { mutableStateOf(0) }
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        activity?.keyEvents?.collect { keyEvent ->
            val data = KeyEventData.from(keyEvent)
            events.add(0, data) // newest first
            if (events.size > 200) events.removeAt(events.size - 1)
            totalEvents++

            val counterKey = "${data.keyCodeName}:${data.action}"
            counters[counterKey] = (counters[counterKey] ?: 0) + 1

            // Track duration
            var durationMs: Long? = null
            if (data.action == "DOWN") {
                downTimestamps[data.keyCode] = data.timestampMs
            } else if (data.action == "UP") {
                val downTs = downTimestamps.remove(data.keyCode)
                durationMs = if (downTs != null) data.timestampMs - downTs else null
            }

            logger.log(
                KeypressEvent(
                    keycode = data.keyCode,
                    keycodeName = data.keyCodeName,
                    action = data.action,
                    source = data.source,
                    appState = "foreground",
                    durationMs = durationMs
                )
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            "T1: Button Keycode Mapping",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            "Press any hardware button. Events: $totalEvents | Env: $env",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Counter table
        if (counters.isNotEmpty()) {
            Text("Counters:", style = MaterialTheme.typography.titleSmall)
            counters.entries.sortedByDescending { it.value }.take(10).forEach { (key, count) ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(key, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Text("$count", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        }

        // Event log
        Text("Live Log:", style = MaterialTheme.typography.titleSmall)
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            items(events) { data ->
                Text(
                    "${data.action} ${data.keyCodeName} (${data.keyCode}) [${data.source}]",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (data.action == "DOWN") MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
