package com.magi.phone.ui.terminal

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.magi.core.coordinator.CoordinatorState
import com.magi.phone.ui.dashboard.ConnectionStatusBar

@Composable
fun PhoneTerminalScreen(
    connectionState: CoordinatorState,
    role: String,
    lines: List<String>,
    sessionName: String,
    isOperator: Boolean,
    sessionExited: Int?,
    signalFeedback: String?,
    onSendInput: (String) -> Unit,
    onSendRaw: (String) -> Unit,
    onTakeControl: () -> Unit,
    onRestart: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showClaimDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    // Only auto-scroll if user is already near the bottom (within 3 lines).
    // This prevents hijacking the viewport when the user scrolls up to read history.
    val isNearBottom by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val totalItems = listState.layoutInfo.totalItemsCount
            totalItems == 0 || lastVisible >= totalItems - 3
        }
    }

    LaunchedEffect(lines.size, isNearBottom) {
        if (lines.isNotEmpty() && isNearBottom) {
            listState.scrollToItem(lines.size - 1)
        }
    }

    if (showClaimDialog) {
        RoleClaimDialog(
            onClaim = {
                showClaimDialog = false
                onTakeControl()
            },
            onDismiss = { showClaimDialog = false },
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // Session header with back button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF1A1A2E))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Text(
                text = "< Back",
                color = Color(0xFF64B5F6),
                fontSize = 14.sp,
                modifier = Modifier
                    .clickable { onBack() }
                    .padding(end = 12.dp),
            )
            Text(
                text = sessionName,
                color = Color.White,
                fontSize = 14.sp,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (role == "operator") "OP" else "VIEW",
                color = if (role == "operator") Color(0xFF4CAF50) else Color(0xFFFFC107),
                fontSize = 12.sp,
            )
        }

        // Session exited banner
        if (sessionExited != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFB71C1C))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Text(
                    text = if (sessionExited == -1) "Session exited" else "Session exited (code $sessionExited)",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.weight(1f),
                )
                if (isOperator) {
                    Text(
                        text = "RESTART",
                        color = Color(0xFF81D4FA),
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .clickable { onRestart() }
                            .padding(start = 8.dp),
                    )
                }
            }
        }

        // Signal feedback banner
        if (signalFeedback != null) {
            val isFailed = signalFeedback == "FAILED"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isFailed) Color(0xFFB71C1C) else Color(0xFF2E7D32))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Text(
                    text = if (isFailed) "Signal failed" else "Signal sent: $signalFeedback",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }

        // Terminal output — scrollable
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            itemsIndexed(lines) { _, line ->
                Text(
                    text = line.ifEmpty { " " },
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        // Special key bar (only when operator and session alive)
        if (isOperator && sessionExited == null) {
            SpecialKeyBar(onKey = onSendRaw)
        }

        // Keyboard input bar
        KeyboardInputBar(
            isOperator = isOperator,
            isSessionExited = sessionExited != null,
            onSend = onSendInput,
            onTakeControl = { showClaimDialog = true },
        )
    }
}
