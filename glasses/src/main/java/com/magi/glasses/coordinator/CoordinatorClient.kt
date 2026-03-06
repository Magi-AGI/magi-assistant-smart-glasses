package com.magi.glasses.coordinator

import com.magi.core.websocket.MagiWebSocketClient
import com.magi.core.websocket.WebSocketState
import com.magi.glasses.protocol.ProtocolMessage
import com.magi.glasses.protocol.ProtocolParser
import com.magi.glasses.protocol.ProtocolSerializer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Wraps MagiWebSocketClient with the Magi coordinator protocol.
 * Auto-sends client.hello on every connect/reconnect.
 */
class CoordinatorClient(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    private val wsClient = MagiWebSocketClient(scope)

    private val _state = MutableStateFlow<CoordinatorState>(CoordinatorState.Idle)
    val state: StateFlow<CoordinatorState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<ProtocolMessage>(extraBufferCapacity = 64)
    val messages: SharedFlow<ProtocolMessage> = _messages.asSharedFlow()

    private var url: String = ""
    private var token: String = ""
    private var cols: Int = 80
    private var rows: Int = 24
    private var currentSessionId: String? = null
    private var connected = false

    fun connect(serverUrl: String, authToken: String, gridCols: Int = 80, gridRows: Int = 24) {
        url = serverUrl
        token = authToken
        cols = gridCols
        rows = gridRows
        connected = false
        _state.value = CoordinatorState.Connecting

        // Watch WebSocket state → drive coordinator state machine
        scope.launch {
            wsClient.state.collect { wsState ->
                when (wsState) {
                    is WebSocketState.Connected -> {
                        if (!connected) {
                            _state.value = CoordinatorState.Authenticating
                            sendHello()
                        } else {
                            // Reconnect
                            _state.value = CoordinatorState.Authenticating
                            sendHello()
                        }
                    }
                    is WebSocketState.Connecting -> {
                        if (connected) {
                            _state.value = CoordinatorState.Reconnecting
                        }
                    }
                    is WebSocketState.Failed -> {
                        if (connected) {
                            _state.value = CoordinatorState.Reconnecting
                        } else {
                            _state.value = CoordinatorState.Failed(wsState.reason)
                        }
                    }
                    is WebSocketState.Disconnected -> {
                        if (connected) {
                            _state.value = CoordinatorState.Reconnecting
                        }
                    }
                }
            }
        }

        // Parse inbound messages
        scope.launch {
            wsClient.lastMessage.collect { raw ->
                if (raw == null) return@collect
                val msg = ProtocolParser.parse(raw) ?: return@collect

                // Advance state machine on hello.ok
                if (msg is ProtocolMessage.HelloOk) {
                    connected = true
                    currentSessionId = msg.activeSessionId
                    _state.value = CoordinatorState.Connected
                }
                if (msg is ProtocolMessage.Error && msg.code == "AUTH_FAILED") {
                    _state.value = CoordinatorState.Failed("Authentication failed")
                }
                if (msg is ProtocolMessage.SessionSwitched) {
                    currentSessionId = msg.sessionId
                }

                _messages.emit(msg)
            }
        }

        wsClient.connect(serverUrl)
    }

    fun disconnect() {
        connected = false
        wsClient.disconnect()
        _state.value = CoordinatorState.Idle
    }

    fun requestSessionList() {
        send(ProtocolMessage.SessionListRequest())
    }

    fun switchSession(sessionId: String) {
        send(ProtocolMessage.SessionSwitch(sessionId))
    }

    fun updateGrid(newCols: Int, newRows: Int) {
        cols = newCols
        rows = newRows
        send(ProtocolMessage.ClientGrid(newCols, newRows))
    }

    private fun sendHello() {
        val hello = ProtocolMessage.ClientHello(
            token = token,
            cols = cols,
            rows = rows,
        )
        wsClient.send(ProtocolSerializer.serialize(hello))
    }

    private fun send(msg: ProtocolMessage) {
        wsClient.send(ProtocolSerializer.serialize(msg))
    }
}
