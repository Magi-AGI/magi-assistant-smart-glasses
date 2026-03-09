package com.magi.core.protocol

/** All messages in the Magi coordinator protocol. */
sealed class ProtocolMessage {

    // ── Coordinator → Client ──

    data class HelloOk(
        val sessions: List<SessionInfo>,
        val activeSessionId: String,
        val role: String = "operator",            // "operator" | "viewer", default for backward compat
        val clients: List<ClientInfo> = emptyList(),
        val roleVersion: Int = 0,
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

    data class InputAccepted(
        val sessionId: String,
        val text: String,
        val source: String,
    ) : ProtocolMessage()

    data class AudioStreamReady(val dummy: Unit = Unit) : ProtocolMessage()

    data class Transcript(
        val text: String,
        val confidence: Float,
        val isFinal: Boolean,
        val seq: Int,
        val classification: String,
    ) : ProtocolMessage()

    data class AudioStreamClosed(
        val reason: String,
    ) : ProtocolMessage()

    data class RoleGranted(
        val role: String,
        val roleVersion: Int,
    ) : ProtocolMessage()

    data class RoleRevoked(
        val newRole: String,
        val reason: String,
        val roleVersion: Int,
    ) : ProtocolMessage()

    data class ClientJoined(
        val clientId: String,
        val deviceType: String,
        val role: String,
    ) : ProtocolMessage()

    data class ClientLeft(
        val clientId: String,
    ) : ProtocolMessage()

    data class SignalAccepted(
        val sessionId: String,
        val signal: String,
    ) : ProtocolMessage()

    data class SessionExited(
        val sessionId: String,
        val exitCode: Int,
    ) : ProtocolMessage()

    data class SessionScreenDelta(
        val sessionId: String,
        val changedLines: Map<Int, String>,
        val cursorRow: Int,
        val cursorCol: Int,
        val totalLines: Int,
        val baseSeq: Int,
        val seq: Int,
        val version: Int,
    ) : ProtocolMessage()

    data class SessionRestarted(
        val sessionId: String,
    ) : ProtocolMessage()

    // ── Client → Coordinator (serialized outbound, not parsed) ──

    data class ClientHello(
        val token: String,
        val cols: Int,
        val rows: Int,
        val resumeFromSeq: Int? = null,
        val deviceType: String = "glasses",
    ) : ProtocolMessage()

    data class SessionListRequest(val dummy: Unit = Unit) : ProtocolMessage()

    data class SessionSwitch(
        val sessionId: String,
    ) : ProtocolMessage()

    data class ClientGrid(
        val cols: Int,
        val rows: Int,
    ) : ProtocolMessage()

    data class SessionInput(
        val sessionId: String,
        val text: String,
        val source: String,
    ) : ProtocolMessage()

    data class SessionSignal(
        val sessionId: String,
        val signal: String,
    ) : ProtocolMessage()

    data class AudioStreamStart(
        val sessionId: String,
        val sampleRate: Int,
        val encoding: String,
    ) : ProtocolMessage()

    data class AudioChunk(
        val data: String,
        val seq: Int,
    ) : ProtocolMessage()

    data class AudioStreamEnd(val dummy: Unit = Unit) : ProtocolMessage()

    data class InputConfirm(
        val transcriptSeq: Int,
        val action: String,
    ) : ProtocolMessage()

    data class RoleClaim(
        val force: Boolean,
    ) : ProtocolMessage()

    data class SessionRaw(
        val sessionId: String,
        val data: String,
    ) : ProtocolMessage()
}

data class SessionInfo(
    val id: String,
    val name: String,
    val state: String,
)

data class ClientInfo(
    val id: String,
    val deviceType: String,
    val role: String,
)
