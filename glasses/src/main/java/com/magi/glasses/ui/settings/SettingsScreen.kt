package com.magi.glasses.ui.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object GlassesPrefs {
    private const val PREFS_NAME = "magi_glasses"
    const val KEY_URL = "coordinator_url"
    const val KEY_TOKEN = "auth_token"
    const val KEY_FONT_SIZE = "font_size_sp"

    fun get(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getUrl(context: Context): String =
        get(context).getString(KEY_URL, "") ?: ""

    fun getToken(context: Context): String =
        get(context).getString(KEY_TOKEN, "") ?: ""

    fun getFontSize(context: Context): Float =
        get(context).getFloat(KEY_FONT_SIZE, 16f)
}

@Composable
fun SettingsScreen(
    onConnect: (url: String, token: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs = remember { GlassesPrefs.get(context) }

    var url by remember { mutableStateOf(prefs.getString(GlassesPrefs.KEY_URL, "ws://100.117.160.5:9100") ?: "") }
    var token by remember { mutableStateOf(prefs.getString(GlassesPrefs.KEY_TOKEN, "") ?: "") }
    var fontSizeText by remember { mutableStateOf(prefs.getFloat(GlassesPrefs.KEY_FONT_SIZE, 16f).toString()) }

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
            .background(Color.Black)
            .padding(16.dp),
    ) {
        Text(
            text = "Magi Glasses Settings",
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
        )

        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("Coordinator URL") },
            placeholder = { Text("ws://100.117.160.5:9100", color = Color.DarkGray) },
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

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = fontSizeText,
            onValueChange = { fontSizeText = it },
            label = { Text("Font Size (sp)") },
            singleLine = true,
            colors = textFieldColors,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(16.dp))

        Button(
            onClick = {
                val fontSize = fontSizeText.toFloatOrNull() ?: 16f
                prefs.edit()
                    .putString(GlassesPrefs.KEY_URL, url)
                    .putString(GlassesPrefs.KEY_TOKEN, token)
                    .putFloat(GlassesPrefs.KEY_FONT_SIZE, fontSize)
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
                fontFamily = FontFamily.Monospace,
                fontSize = 16.sp,
            )
        }
    }
}
