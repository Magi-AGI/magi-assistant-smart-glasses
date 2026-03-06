package com.magi.glasses.protocol

/** All messages in the Magi coordinator protocol. */
sealed class ProtocolMessage {

    // ── Coordinator → Client ──

    data class HelloOk(
        val sessions: List<SessionInfo>,
        val activeSessionId: String,
    ) : ProtocolMessage()

    data class SessionScreen(
        val sessionId: String,
        val lines: List<String>,
        val version: Int,
        val cursorRow: Int,
        val cursorCol: Int,
        val seq: Int,
        val scrollbackTotalLines: Int,
        val scrollbackViewportRow: Int,
    ) : ProtocolMessage()

    data class SessionListResult(
        val sessions: List<SessionInfo>,
    ) : ProtocolMessage()

    data class SessionSwitched(
        val sessionId: String,
    ) : ProtocolMessage()

    data class Error(
        val code: String,
        val message: String,
    ) : ProtocolMessage()

    // ── Client → Coordinator (serialized outbound, not parsed) ──

    data class ClientHello(
        val token: String,
        val cols: Int,
        val rows: Int,
        val resumeFromSeq: Int? = null,
    ) : ProtocolMessage()

    data class SessionListRequest(val dummy: Unit = Unit) : ProtocolMessage()

    data class SessionSwitch(
        val sessionId: String,
    ) : ProtocolMessage()

    data class ClientGrid(
        val cols: Int,
        val rows: Int,
    ) : ProtocolMessage()
}

data class SessionInfo(
    val id: String,
    val name: String,
    val state: String,
)
