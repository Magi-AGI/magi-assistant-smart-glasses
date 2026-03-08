package com.magi.phone.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.magi.core.coordinator.CoordinatorState

@Composable
fun ConnectionStatusBar(
    connectionState: CoordinatorState,
    role: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val (statusText, statusColor) = when (connectionState) {
                is CoordinatorState.Connected -> "Connected" to MaterialTheme.colorScheme.primary
                is CoordinatorState.Connecting -> "Connecting..." to MaterialTheme.colorScheme.secondary
                is CoordinatorState.Authenticating -> "Authenticating..." to MaterialTheme.colorScheme.secondary
                is CoordinatorState.Reconnecting -> "Reconnecting (${connectionState.attempt})..." to MaterialTheme.colorScheme.secondary
                is CoordinatorState.Failed -> "Failed" to MaterialTheme.colorScheme.error
                is CoordinatorState.Idle -> "Disconnected" to Color.Gray
            }

            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = statusColor,
            )
        }

        // Role badge
        val (roleText, roleColor) = if (role == "operator") {
            "OPERATOR" to MaterialTheme.colorScheme.primary
        } else {
            "VIEWER" to MaterialTheme.colorScheme.secondary
        }
        Text(
            text = roleText,
            style = MaterialTheme.typography.labelSmall,
            color = roleColor,
        )
    }
}
