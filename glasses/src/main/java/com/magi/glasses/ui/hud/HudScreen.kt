package com.magi.glasses.ui.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.magi.core.coordinator.CoordinatorState
import com.magi.glasses.state.HudStateManager

@Composable
fun HudScreen(
    hudState: HudStateManager,
    connectionState: CoordinatorState,
    fontSizeSp: Float,
    modifier: Modifier = Modifier,
) {
    val screen by hudState.screen.collectAsState()
    val sessions by hudState.sessions.collectAsState()
    val currentSessionId by hudState.currentSessionId.collectAsState()
    val currentPage by hudState.currentPage.collectAsState()
    val newOutputLines by hudState.newOutputLines.collectAsState()
    val voiceState by hudState.voiceState.collectAsState()
    val transcript by hudState.transcript.collectAsState()
    val signalFeedback by hudState.signalFeedback.collectAsState()
    val sessionExited by hudState.sessionExited.collectAsState()
    val role by hudState.role.collectAsState()

    val sessionName = sessions.find { it.id == currentSessionId }?.name ?: currentSessionId

    // Calculate lines per page from available space
    // Approximate: use density + fontSize to estimate line height
    val density = LocalDensity.current
    val lineHeightPx = with(density) { fontSizeSp.sp.toPx() * 1.3f }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        TopBar(
            connectionState = connectionState,
            sessionName = sessionName,
            role = role,
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize(),
        ) {
            val pageLines = hudState.currentPageLines()

            TerminalRenderer(
                lines = pageLines,
                fontSize = fontSizeSp.sp,
            )

            // New output badge overlay
            if (newOutputLines > 0) {
                NewOutputBadge(
                    newLines = newOutputLines,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                )
            }

            // Voice transcript overlay
            TranscriptOverlay(
                voiceState = voiceState,
                transcript = transcript,
                modifier = Modifier.align(Alignment.BottomStart),
            )

            // Signal feedback overlay (SIGINT/SIGKILL)
            SignalOverlay(
                signalText = signalFeedback,
                modifier = Modifier.align(Alignment.Center),
            )

            // Session exited overlay (persistent)
            SessionExitedOverlay(
                exitCode = sessionExited,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // Confirm bar (replaces bottom bar when confirming)
        ConfirmBar(
            voiceState = voiceState,
        )

        BottomBar(
            currentPage = currentPage,
            totalPages = hudState.totalPages(),
        )
    }
}
