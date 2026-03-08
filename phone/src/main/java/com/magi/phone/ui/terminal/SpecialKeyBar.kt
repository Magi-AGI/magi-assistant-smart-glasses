package com.magi.phone.ui.terminal

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class SpecialKey(val label: String, val data: String)

private val SPECIAL_KEYS = listOf(
    SpecialKey("Ctrl+C", "\u0003"),
    SpecialKey("Ctrl+D", "\u0004"),
    SpecialKey("Ctrl+Z", "\u001a"),
    SpecialKey("Tab", "\u0009"),
    SpecialKey("Esc", "\u001b"),
    SpecialKey("\u2191", "\u001b[A"),  // Up arrow
    SpecialKey("\u2193", "\u001b[B"),  // Down arrow
    SpecialKey("\u2190", "\u001b[D"),  // Left arrow
    SpecialKey("\u2192", "\u001b[C"),  // Right arrow
)

@Composable
fun SpecialKeyBar(
    onKey: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        for (key in SPECIAL_KEYS) {
            OutlinedButton(
                onClick = { onKey(key.data) },
                modifier = Modifier.padding(horizontal = 2.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = Color.White,
                ),
            ) {
                Text(
                    text = key.label,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                )
            }
        }
    }
}
