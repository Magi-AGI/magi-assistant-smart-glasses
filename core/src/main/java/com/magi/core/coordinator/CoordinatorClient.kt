package com.magi.core.coordinator

import com.magi.core.protocol.ProtocolMessage
import com.magi.core.protocol.ProtocolParser
import com.magi.core.protocol.ProtocolSerializer
import com.magi.core.websocket.MagiWebSocketClient
import com.magi.core.websocket.WebSocketState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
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
    private var deviceType: String = "glasses"
    private var currentSessionId: String? = null
    private var connected = false
    private var stateCollectorJob: Job? = null
    private var messageCollectorJob: Job? = null
    private var handshakeTimeoutJob: Job? = null
    private val handshakeTimeoutMs = 5000L

    fun connect(
        serverUrl: String,
        authToken: String,
        gridCols: Int = 80,
        gridRows: Int = 24,
        device: String = "glasses",
    ) {
        url = serverUrl
        token = authToken
        cols = gridCols
        rows = gridRows
        deviceType = device
        connected = false
        _state.value = CoordinatorState.Connecting

        // Cancel previous collectors to prevent duplicates
        stateCollectorJob?.cancel()
        messageCollectorJob?.cancel()

        // Watch WebSocket state → drive coordinator state machine
        stateCollectorJob = scope.launch {
            wsClient.state.collect { wsState ->
                when (wsState) {
                    is WebSocketState.Connected -> {
                        _state.value = CoordinatorState.Authenticating
                        sendHello()
                        startHandshakeTimeout()
                    }
                    is WebSocketState.Connecting -> {
                        if (connected) {
                            _state.value = CoordinatorState.Reconnecting(attempt = wsClient.attempt)
                        }
                    }
                    is WebSocketState.Failed -> {
                        handshakeTimeoutJob?.cancel()
                        if (connected) {
                            _state.value = CoordinatorState.Reconnecting(attempt = wsClient.attempt)
                        } else {
                            _state.value = CoordinatorState.Failed(wsState.reason)
                        }
                    }
                    is WebSocketState.Disconnected -> {
                        handshakeTimeoutJob?.cancel()
                        if (connected) {
                            _state.value = CoordinatorState.Reconnecting(attempt = wsClient.attempt)
                        }
                    }
                }
            }
        }

        // Parse inbound messages — drop(1) skips the stale StateFlow replay value
        messageCollectorJob = scope.launch {
            wsClient.lastMessage.drop(1).collect { raw ->
                if (raw == null) return@collect
                val msg = ProtocolParser.parse(raw) ?: return@collect

                // Advance state machine on hello.ok
                if (msg is ProtocolMessage.HelloOk) {
                    handshakeTimeoutJob?.cancel()
                    connected = true
                    currentSessionId = msg.activeSessionId
                    wsClient.resetBackoff()
                    _state.value = CoordinatorState.Connected
                }
                if (msg is ProtocolMessage.Error && msg.code == "AUTH_FAILED") {
                    handshakeTimeoutJob?.cancel()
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
        handshakeTimeoutJob?.cancel()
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

    fun sendInput(sessionId: String, text: String, source: String = "voice") {
        send(ProtocolMessage.SessionInput(sessionId, text, source))
    }

    fun sendSignal(sessionId: String, signal: String) {
        send(ProtocolMessage.SessionSignal(sessionId, signal))
    }

    fun startAudioStream(sessionId: String, sampleRate: Int = 16000, encoding: String = "pcm16") {
        send(ProtocolMessage.AudioStreamStart(sessionId, sampleRate, encoding))
    }

    fun sendAudioChunk(data: String, seq: Int) {
        send(ProtocolMessage.AudioChunk(data, seq))
    }

    fun endAudioStream() {
        send(ProtocolMessage.AudioStreamEnd())
    }

    fun confirmInput(transcriptSeq: Int, action: String) {
        send(ProtocolMessage.InputConfirm(transcriptSeq, action))
    }

    fun claimOperator(force: Boolean = false) {
        send(ProtocolMessage.RoleClaim(force))
    }

    fun sendRaw(sessionId: String, data: String) {
        send(ProtocolMessage.SessionRaw(sessionId, data))
    }

    /** Force-close if hello.ok not received within timeout. Triggers backoff retry. */
    private fun startHandshakeTimeout() {
        handshakeTimeoutJob?.cancel()
        handshakeTimeoutJob = scope.launch {
            delay(handshakeTimeoutMs)
            // Timed out waiting for hello.ok — force close to trigger backoff
            wsClient.forceClose()
        }
    }

    private fun sendHello() {
        val hello = ProtocolMessage.ClientHello(
            token = token,
            cols = cols,
            rows = rows,
            deviceType = deviceType,
        )
        wsClient.send(ProtocolSerializer.serialize(hello))
    }

    private fun send(msg: ProtocolMessage) {
        wsClient.send(ProtocolSerializer.serialize(msg))
    }
}
