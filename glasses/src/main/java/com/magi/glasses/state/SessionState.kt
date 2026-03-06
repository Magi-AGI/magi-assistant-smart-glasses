package com.magi.glasses.state

import com.magi.glasses.protocol.SessionInfo

data class ScreenState(
    val sessionId: String = "",
    val lines: List<String> = emptyList(),
    val cursorRow: Int = 0,
    val cursorCol: Int = 0,
    val seq: Int = 0,
    val version: Int = 0,
    val scrollbackTotalLines: Int = 0,
    val scrollbackViewportRow: Int = 0,
)
