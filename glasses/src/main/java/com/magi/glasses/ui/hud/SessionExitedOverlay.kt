package com.magi.glasses.ui.hud

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Persistent overlay when the current session's PTY has exited.
 * Does NOT auto-dismiss — stays until the user switches sessions or reconnects.
 */
@Composable
fun SessionExitedOverlay(
    exitCode: Int?,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = exitCode != null,
        enter = fadeIn(),
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .background(Color(0xCC8B0000), RoundedCornerShape(4.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Text(
                text = "SESSION EXITED",
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
            )
            Text(
                text = if (exitCode == -1) "Exit code: unknown" else "Exit code: ${exitCode ?: 0}",
                color = Color(0xFFCCCCCC),
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
            )
        }
    }
}
