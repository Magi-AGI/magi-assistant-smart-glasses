package com.magi.testapp.ui.t3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.magi.core.telemetry.LegibilityEvent
import com.magi.testapp.MagiTestApplication

private val FONT_SIZES = listOf(12, 14, 16, 18, 20, 24)
private val COLOR_SCHEMES = listOf(
    Triple("white_on_black", Color.White, Color.Black),
    Triple("green_on_black", Color(0xFF00E676), Color.Black),
    Triple("amber_on_black", Color(0xFFFFB300), Color.Black),
)
private val TEST_STRINGS = listOf(
    "fun fibonacci(n: Int): Int =",
    "  if (n <= 1) n else fib(n-1)",
    "val result = listOf(1,2,3).map",
)

@Composable
fun T3Screen(env: String) {
    val logger = MagiTestApplication.instance.logger

    var conditionIndex by remember { mutableIntStateOf(0) }
    val totalConditions = FONT_SIZES.size * COLOR_SCHEMES.size
    val sizeIndex = conditionIndex / COLOR_SCHEMES.size
    val colorIndex = conditionIndex % COLOR_SCHEMES.size

    val fontSize = FONT_SIZES.getOrElse(sizeIndex) { 16 }
    val (colorName, fgColor, bgColor) = COLOR_SCHEMES.getOrElse(colorIndex) { COLOR_SCHEMES[0] }

    var startTimeMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var completed by remember { mutableIntStateOf(0) }
    var passed by remember { mutableIntStateOf(0) }

    fun recordResult(pass: Boolean) {
        val readTime = System.currentTimeMillis() - startTimeMs
        logger.log(
            LegibilityEvent(
                fontSizePt = fontSize,
                colorScheme = colorName,
                testString = TEST_STRINGS.joinToString(" | "),
                charsPerLine = TEST_STRINGS.maxOf { it.length },
                readCorrectly = pass,
                readTimeMs = readTime,
                notes = if (pass) "readable" else "not readable"
            )
        )
        completed++
        if (pass) passed++
        conditionIndex = (conditionIndex + 1) % totalConditions
        startTimeMs = System.currentTimeMillis()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            "T3: Font Legibility",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            "Condition ${conditionIndex + 1}/$totalConditions | ${fontSize}pt $colorName | Done: $completed (Pass: $passed) | Env: $env",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Test display area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(bgColor)
                .padding(16.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Column {
                TEST_STRINGS.forEach { line ->
                    Text(
                        text = line,
                        style = TextStyle(
                            fontSize = fontSize.sp,
                            fontFamily = FontFamily.Monospace,
                            color = fgColor
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // PASS / FAIL buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Button(
                onClick = { recordResult(true) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF388E3C))
            ) {
                Text("PASS", fontSize = 20.sp)
            }
            Button(
                onClick = { recordResult(false) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
            ) {
                Text("FAIL", fontSize = 20.sp)
            }
        }
    }
}
