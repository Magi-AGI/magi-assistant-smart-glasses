package com.magi.phone.ui.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object PhonePrefs {
    private const val PREFS_NAME = "magi_phone"
    const val KEY_URL = "coordinator_url"
    const val KEY_TOKEN = "auth_token"

    fun get(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getUrl(context: Context): String =
        get(context).getString(KEY_URL, "") ?: ""

    fun getToken(context: Context): String =
        get(context).getString(KEY_TOKEN, "") ?: ""
}

@Composable
fun PhoneSettingsScreen(
    onConnect: (url: String, token: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs = remember { PhonePrefs.get(context) }

    var url by remember { mutableStateOf(prefs.getString(PhonePrefs.KEY_URL, "ws://192.168.1.100:9100") ?: "") }
    var token by remember { mutableStateOf(prefs.getString(PhonePrefs.KEY_TOKEN, "") ?: "") }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        cursorColor = Color.White,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = Color.Gray,
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = Color.Gray,
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
    ) {
        Text(
            text = "Magi Phone",
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Emergency keyboard companion for Magi glasses",
            style = MaterialTheme.typography.bodySmall,
            color = Color.Gray,
        )

        Spacer(Modifier.height(24.dp))

        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("Coordinator URL") },
            placeholder = { Text("ws://192.168.1.100:9100", color = Color.DarkGray) },
            singleLine = true,
            colors = textFieldColors,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = token,
            onValueChange = { token = it },
            label = { Text("Auth Token") },
            singleLine = true,
            colors = textFieldColors,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(24.dp))

        Button(
            onClick = {
                prefs.edit()
                    .putString(PhonePrefs.KEY_URL, url)
                    .putString(PhonePrefs.KEY_TOKEN, token)
                    .apply()
                onConnect(url, token)
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Connect",
                fontSize = 16.sp,
            )
        }
    }
}
