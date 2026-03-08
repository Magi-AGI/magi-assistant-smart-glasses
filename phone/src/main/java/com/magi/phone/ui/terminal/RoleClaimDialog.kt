package com.magi.phone.ui.terminal

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun RoleClaimDialog(
    onClaim: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Take Control", color = Color.White)
        },
        text = {
            Text(
                "Take control from glasses? The glasses will become read-only.",
                color = Color.White,
            )
        },
        confirmButton = {
            TextButton(onClick = onClaim) {
                Text("Claim", color = MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color.Gray)
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}
