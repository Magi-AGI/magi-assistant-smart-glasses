package com.magi.glasses.ui.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun NewOutputBadge(
    newLines: Int,
    modifier: Modifier = Modifier,
) {
    if (newLines <= 0) return

    Text(
        text = "New output ($newLines lines)",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onPrimary,
        modifier = modifier
            .background(
                MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                RoundedCornerShape(4.dp),
            )
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}
