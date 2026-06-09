package com.magi.core.websocket

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString.Companion.toByteString
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.random.Random

class MagiWebSocketClient(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val _state = MutableStateFlow<WebSocketState>(WebSocketState.Disconnected)
    val state: StateFlow<WebSocketState> = _state.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var ws: WebSocket? = null
    private var url: String = ""
    private val shouldReconnect = AtomicBoolean(false)
    private var reconnectJob: Job? = null
    private var reconnectAttempt: Int = 0

    private val baseDelayMs = 1000L
    private val maxDelayMs = 30_000L
    private val jitterMs = 500L

    /** Current reconnect attempt number. Resets on successful protocol handshake. */
    val attempt: Int get() = reconnectAttempt

    /** Reset backoff counter. Call after successful protocol handshake (hello.ok), not on socket open. */
    fun resetBackoff() {
        reconnectAttempt = 0
    }

    private var onPong: ((Long) -> Unit)? = null

    fun connect(serverUrl: String, onPongCallback: ((Long) -> Unit)? = null) {
        url = serverUrl
        onPong = onPongCallback
        shouldReconnect.set(true)
        doConnect()
    }

    private fun doConnect() {
        _state.value = WebSocketState.Connecting
        val request = Request.Builder().url(url).build()
        ws = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _state.value = WebSocketState.Connected
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                _messages.tryEmit(text)
                // Simple ping/pong RTT: if message starts with "pong:" extract send timestamp
                if (text.startsWith("pong:")) {
                    val sendTime = text.removePrefix("pong:").trim().toLongOrNull()
                    if (sendTime != null) {
                        onPong?.invoke(System.currentTimeMillis() - sendTime)
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _state.value = WebSocketState.Failed(t.message ?: "Unknown error")
                scheduleReconnect()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _state.value = WebSocketState.Disconnected
                scheduleReconnect()
            }
        })
    }

    fun sendPing(): Long {
        val ts = System.currentTimeMillis()
        ws?.send("ping:$ts")
        return ts
    }

    fun send(text: String): Boolean = ws?.send(text) ?: false

    fun sendBinary(data: ByteArray): Boolean =
        ws?.send(data.toByteString(0, data.size)) ?: false

    fun disconnect() {
        shouldReconnect.set(false)
        reconnectJob?.cancel()
        reconnectAttempt = 0
        ws?.close(1000, "Client disconnect")
        ws = null
        _state.value = WebSocketState.Disconnected
    }

    /** Deliberately close without clean shutdown — for testing reconnect */
    fun forceClose() {
        ws?.cancel()
        ws = null
    }

    private fun scheduleReconnect() {
        if (!shouldReconnect.get()) return
        reconnectJob?.cancel()
        val exponentialDelay = baseDelayMs * (1L shl reconnectAttempt.coerceAtMost(14))
        val cappedDelay = exponentialDelay.coerceAtMost(maxDelayMs)
        val jitter = Random.nextLong(-jitterMs, jitterMs + 1)
        val delayMs = (cappedDelay + jitter).coerceAtLeast(0)
        reconnectAttempt++
        reconnectJob = scope.launch {
            delay(delayMs)
            if (shouldReconnect.get()) {
                doConnect()
            }
        }
    }
}
