package com.magi.glasses.ui.settings

import android.content.Context
import android.content.SharedPreferences
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
    const val KEY_PTT_KEY = "ptt_key_code"
    const val KEY_AUTO_SEND_CONFIDENCE = "auto_send_confidence"

    fun get(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getUrl(context: Context): String =
        get(context).getString(KEY_URL, "") ?: ""

    fun getToken(context: Context): String =
        get(context).getString(KEY_TOKEN, "") ?: ""

    fun getFontSize(context: Context): Float =
        get(context).getFloat(KEY_FONT_SIZE, 16f)

    fun getPttKeyCode(context: Context): Int =
        get(context).getInt(KEY_PTT_KEY, android.view.KeyEvent.KEYCODE_VOLUME_DOWN)

    fun getAutoSendConfidence(context: Context): Float =
        get(context).getFloat(KEY_AUTO_SEND_CONFIDENCE, 0.9f)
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
    var pttKeyCode by remember { mutableIntStateOf(prefs.getInt(GlassesPrefs.KEY_PTT_KEY, KeyEvent.KEYCODE_VOLUME_DOWN)) }
    var confidenceText by remember { mutableStateOf(prefs.getFloat(GlassesPrefs.KEY_AUTO_SEND_CONFIDENCE, 0.9f).toString()) }

    val pttOptions = listOf(
        KeyEvent.KEYCODE_VOLUME_DOWN to "VOL_DOWN",
        KeyEvent.KEYCODE_VOLUME_UP to "VOL_UP",
        KeyEvent.KEYCODE_F4 to "F4",
        KeyEvent.KEYCODE_BACK to "BACK",
    )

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

        Spacer(Modifier.height(8.dp))

        Text(
            text = "PTT Button",
            color = Color.Gray,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
        )

        Row(modifier = Modifier.fillMaxWidth()) {
            pttOptions.forEach { (code, label) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 8.dp),
                ) {
                    RadioButton(
                        selected = pttKeyCode == code,
                        onClick = { pttKeyCode = code },
                        colors = RadioButtonDefaults.colors(
                            selectedColor = MaterialTheme.colorScheme.primary,
                            unselectedColor = Color.Gray,
                        ),
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = label,
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = confidenceText,
            onValueChange = { confidenceText = it },
            label = { Text("Auto-send Confidence (0.0-1.0)") },
            singleLine = true,
            colors = textFieldColors,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(16.dp))

        Button(
            onClick = {
                val fontSize = fontSizeText.toFloatOrNull() ?: 16f
                val confidence = confidenceText.toFloatOrNull()?.coerceIn(0f, 1f) ?: 0.9f
                prefs.edit()
                    .putString(GlassesPrefs.KEY_URL, url)
                    .putString(GlassesPrefs.KEY_TOKEN, token)
                    .putFloat(GlassesPrefs.KEY_FONT_SIZE, fontSize)
                    .putInt(GlassesPrefs.KEY_PTT_KEY, pttKeyCode)
                    .putFloat(GlassesPrefs.KEY_AUTO_SEND_CONFIDENCE, confidence)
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
