package com.magi.glasses.ui.hud

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.magi.glasses.state.TranscriptState
import com.magi.glasses.state.VoiceInputState

@Composable
fun TranscriptOverlay(
    voiceState: VoiceInputState,
    transcript: TranscriptState,
    modifier: Modifier = Modifier,
) {
    val visible = voiceState !is VoiceInputState.Idle

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .background(
                    Color(0xCC000000),
                    RoundedCornerShape(4.dp),
                )
                .padding(8.dp),
        ) {
            // Status indicator
            Row(verticalAlignment = Alignment.CenterVertically) {
                val (dotColor, statusText) = when (voiceState) {
                    is VoiceInputState.Listening -> Color.Green to "LISTENING"
                    is VoiceInputState.Processing -> Color.Yellow to "PROCESSING..."
                    is VoiceInputState.Sending -> Color.Cyan to "SENT"
                    is VoiceInputState.Denied -> Color.Red to "DENIED"
                    is VoiceInputState.Confirming -> Color.Yellow to "CONFIRM?"
                    else -> Color.Gray to ""
                }

                Spacer(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = statusText,
                    color = dotColor,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
            }

            // Transcript text
            val displayText = when (voiceState) {
                is VoiceInputState.Sending -> voiceState.text
                is VoiceInputState.Denied -> voiceState.text
                is VoiceInputState.Confirming -> voiceState.text
                else -> transcript.text
            }

            if (displayText.isNotEmpty()) {
                Text(
                    text = displayText,
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}
