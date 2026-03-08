package com.magi.glasses.ui.connecting

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.magi.core.coordinator.CoordinatorState

@Composable
fun ConnectingScreen(
    state: CoordinatorState,
    modifier: Modifier = Modifier,
) {
    val statusText = when (state) {
        is CoordinatorState.Connecting -> "Connecting..."
        is CoordinatorState.Authenticating -> "Authenticating..."
        is CoordinatorState.Reconnecting -> "Reconnecting (attempt ${state.attempt})..."
        is CoordinatorState.Failed -> "Connection failed: ${state.reason}"
        else -> "..."
    }

    val statusColor = when (state) {
        is CoordinatorState.Failed -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.secondary
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "MAGI",
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = statusColor,
        )
    }
}
