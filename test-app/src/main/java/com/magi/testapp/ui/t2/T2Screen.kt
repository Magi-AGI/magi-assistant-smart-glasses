package com.magi.testapp.ui.t2

import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.magi.core.telemetry.GestureEvent
import com.magi.testapp.MagiTestApplication
import com.magi.testapp.input.GestureClassifier

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun T2Screen(env: String) {
    val context = LocalContext.current
    val logger = MagiTestApplication.instance.logger
    val lastGesture = remember { mutableStateOf("None") }
    val counters = remember { mutableStateMapOf<String, Int>() }
    val recentGestures = remember { mutableStateListOf<String>() }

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
            "Touch the area below. Env: $env",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Last gesture
        Text(
            "Last: ${lastGesture.value}",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.secondary
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Counters
        if (counters.isNotEmpty()) {
            counters.entries.sortedByDescending { it.value }.forEach { (type, count) ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(type, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Text("$count", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Touch area
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .pointerInteropFilter { event ->
                    classifier.onTouchEvent(event)
                    true
                }
        ) {
            Text(
                "Touch here",
                modifier = Modifier.padding(16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
