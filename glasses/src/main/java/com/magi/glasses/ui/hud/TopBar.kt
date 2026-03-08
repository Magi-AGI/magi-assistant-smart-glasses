package com.magi.glasses.ui.hud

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
fun TopBar(
    connectionState: CoordinatorState,
    sessionName: String,
    role: String = "operator",
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Connection indicator
            val (statusText, statusColor) = when (connectionState) {
                is CoordinatorState.Connected -> "LIVE" to MaterialTheme.colorScheme.primary
                is CoordinatorState.Connecting -> "CONNECTING" to MaterialTheme.colorScheme.secondary
                is CoordinatorState.Authenticating -> "AUTH" to MaterialTheme.colorScheme.secondary
                is CoordinatorState.Reconnecting -> "RECONNECT #${connectionState.attempt}" to MaterialTheme.colorScheme.secondary
                is CoordinatorState.Failed -> "FAILED" to MaterialTheme.colorScheme.error
                is CoordinatorState.Idle -> "IDLE" to Color.Gray
            }

            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = statusColor,
            )

            // Role badge
            if (connectionState is CoordinatorState.Connected) {
                Spacer(Modifier.width(6.dp))
                val (roleText, roleColor) = if (role == "operator") {
                    "OP" to MaterialTheme.colorScheme.primary
                } else {
                    "VIEW" to MaterialTheme.colorScheme.secondary
                }
                Text(
                    text = roleText,
                    style = MaterialTheme.typography.labelSmall,
                    color = roleColor,
                )
            }
        }

        Text(
            text = sessionName,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
        )
    }
}
