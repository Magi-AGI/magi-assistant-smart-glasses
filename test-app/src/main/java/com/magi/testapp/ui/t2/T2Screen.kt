package com.magi.testapp.ui.t2

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.magi.core.telemetry.GestureEvent
import com.magi.testapp.MagiTestApplication
import com.magi.testapp.MainActivity
import com.magi.testapp.input.GestureClassifier

@Composable
fun T2Screen(env: String) {
    val context = LocalContext.current
    val activity = context as MainActivity
    val logger = MagiTestApplication.instance.logger
    val lastGesture = remember { mutableStateOf("Waiting...") }
    val counters = remember { mutableStateMapOf<String, Int>() }
    val recentGestures = remember { mutableStateListOf<String>() }
    val rawEventCount = remember { mutableStateOf(0) }

    val classifier = remember {
        GestureClassifier(context).apply {
            setOnGestureListener { gesture ->
                lastGesture.value = gesture.type
                counters[gesture.type] = (counters[gesture.type] ?: 0) + 1
                recentGestures.add(0, gesture.type)
                if (recentGestures.size > 50) recentGestures.removeAt(recentGestures.size - 1)

                logger.log(
                    GestureEvent(
                        gestureType = gesture.type,
                        rawEvents = gesture.touchPoints,
                        confidence = gesture.confidence,
                        correct = null
                    )
                )
            }
        }
    }

    // Collect motion events from Activity level (reliable for both touch and hover)
    LaunchedEffect(Unit) {
        activity.motionEvents.collect { event ->
            rawEventCount.value++
            classifier.onTouchEvent(event)
            event.recycle()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            "T2: Touchpad Gesture Mapping",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            "Use the touchpad. Env: $env | Raw events: ${rawEventCount.value}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Last gesture — large display
        Text(
            lastGesture.value,
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.secondary
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Counters
        if (counters.isNotEmpty()) {
            counters.entries.sortedByDescending { it.value }.forEach { (type, count) ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(type, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text("$count", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Recent gesture log
        Text("Recent:", style = MaterialTheme.typography.labelSmall)
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(recentGestures) { gesture ->
                Text(gesture, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
