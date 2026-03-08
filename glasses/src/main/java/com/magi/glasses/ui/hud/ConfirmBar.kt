package com.magi.glasses.ui.hud

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.magi.glasses.state.VoiceInputState

private val WarningYellow = Color(0xFFFFCC00)
private val WarningBg = Color(0xCC332200)

@Composable
fun ConfirmBar(
    voiceState: VoiceInputState,
    modifier: Modifier = Modifier,
) {
    val confirming = voiceState as? VoiceInputState.Confirming

    AnimatedVisibility(
        visible = confirming != null,
        enter = slideInVertically { it },
        exit = slideOutVertically { it },
        modifier = modifier,
    ) {
        confirming?.let {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(WarningBg, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = confirming.text,
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                val hintText = if (confirming.classification == "auto") {
                    "AUTO-SENDING...  SWIPE LEFT = CANCEL"
                } else {
                    "TAP = CONFIRM  /  SWIPE LEFT = CANCEL"
                }
                Text(
                    text = hintText,
                    color = WarningYellow,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}
