package com.magi.testapp.input

import android.view.KeyEvent

data class KeyEventData(
    val keyCode: Int,
    val keyCodeName: String,
    val action: String,
    val timestampMs: Long,
    val source: String
) {
    companion object {
        fun from(event: KeyEvent): KeyEventData {
            val actionStr = when (event.action) {
                KeyEvent.ACTION_DOWN -> "DOWN"
                KeyEvent.ACTION_UP -> "UP"
                else -> "OTHER"
            }
            val source = when {
                event.device?.name?.contains("neckband", ignoreCase = true) == true -> "neckband"
                event.device?.name?.contains("glasses", ignoreCase = true) == true -> "glasses"
                event.device?.name?.contains("viture", ignoreCase = true) == true -> "neckband"
                else -> "unknown"
            }
            return KeyEventData(
                keyCode = event.keyCode,
                keyCodeName = KeyEvent.keyCodeToString(event.keyCode),
                action = actionStr,
                timestampMs = event.eventTime,
                source = source
            )
        }
    }
}
