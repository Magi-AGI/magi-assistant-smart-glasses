package com.magi.core.websocket

sealed class WebSocketState {
    data object Disconnected : WebSocketState()
    data object Connecting : WebSocketState()
    data object Connected : WebSocketState()
    data class Failed(val reason: String) : WebSocketState()
}
