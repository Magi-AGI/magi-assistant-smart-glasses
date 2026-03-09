package com.magi.glasses.state

import com.magi.core.coordinator.CoordinatorClient
import com.magi.core.protocol.ProtocolMessage
import com.magi.core.protocol.SessionInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Central state holder for the HUD.
 * Subscribes to CoordinatorClient messages and exposes
 * reactive state for the Compose UI.
 */
class HudStateManager(
    private val coordinatorClient: CoordinatorClient,
    private val scope: CoroutineScope,
) {
    private val _sessions = MutableStateFlow<List<SessionInfo>>(emptyList())
    val sessions: StateFlow<List<SessionInfo>> = _sessions.asStateFlow()

    private val _currentSessionId = MutableStateFlow("")
    val currentSessionId: StateFlow<String> = _currentSessionId.asStateFlow()

    private val _screen = MutableStateFlow(ScreenState())
    val screen: StateFlow<ScreenState> = _screen.asStateFlow()

    private val _currentPage = MutableStateFlow(0)
    val currentPage: StateFlow<Int> = _currentPage.asStateFlow()

    private val _autoSnap = MutableStateFlow(true)
    val autoSnap: StateFlow<Boolean> = _autoSnap.asStateFlow()

    private val _newOutputLines = MutableStateFlow(0)
    val newOutputLines: StateFlow<Int> = _newOutputLines.asStateFlow()

    // Voice input state
    private val _voiceState = MutableStateFlow<VoiceInputState>(VoiceInputState.Idle)
    val voiceState: StateFlow<VoiceInputState> = _voiceState.asStateFlow()

    private val _transcript = MutableStateFlow(TranscriptState())
    val transcript: StateFlow<TranscriptState> = _transcript.asStateFlow()

    private val _signalFeedback = MutableStateFlow<String?>(null)
    val signalFeedback: StateFlow<String?> = _signalFeedback.asStateFlow()

    // Per-session exit tracking
    private val exitedSessions = mutableMapOf<String, Int>() // sessionId → exitCode
    private val _sessionExited = MutableStateFlow<Int?>(null) // derived: current session's exit code
    val sessionExited: StateFlow<Int?> = _sessionExited.asStateFlow()

    val isCurrentSessionExited: Boolean get() = _sessionExited.value != null

    // Role state
    private val _role = MutableStateFlow("operator")
    val role: StateFlow<String> = _role.asStateFlow()

    val isOperator: Boolean get() = _role.value == "operator"

    /** Tracks the latest roleVersion to reject stale role messages. */
    private var lastRoleVersion: Int = -1

    /** Callback to stop active voice capture when role is revoked. */
    var onRoleRevoked: (() -> Unit)? = null
    var onAudioStreamReady: (() -> Unit)? = null
    var autoSendConfidence: Float = 0.9f
    private var signalInFlight = false
    private var dismissJob: Job? = null
    private var signalDismissJob: Job? = null
    private var processingTimeoutJob: Job? = null
    private var autoSendJob: Job? = null

    // How many terminal lines fit on one page (updated by UI)
    private var linesPerPage: Int = 20

    init {
        scope.launch {
            coordinatorClient.messages.collect { msg ->
                handleMessage(msg)
            }
        }
    }

    private fun refreshSessionExited() {
        _sessionExited.value = exitedSessions[_currentSessionId.value]
    }

    private fun handleMessage(msg: ProtocolMessage) {
        when (msg) {
            is ProtocolMessage.HelloOk -> {
                _sessions.value = msg.sessions
                _currentSessionId.value = msg.activeSessionId
                _role.value = msg.role
                lastRoleVersion = msg.roleVersion
                // Seed exit map from session list (sessions that exited before we connected)
                exitedSessions.clear()
                for (s in msg.sessions) {
                    if (s.state == "exited") exitedSessions[s.id] = -1 // exitCode unknown on reconnect
                }
                refreshSessionExited()
            }
            is ProtocolMessage.SessionScreen -> {
                val oldLineCount = _screen.value.lines.size
                _screen.value = ScreenState(
                    sessionId = msg.sessionId,
                    lines = msg.lines,
                    cursorRow = msg.cursorRow,
                    cursorCol = msg.cursorCol,
                    seq = msg.seq,
                    version = msg.version,
                    scrollbackTotalLines = msg.scrollbackTotalLines,
                    scrollbackViewportRow = msg.scrollbackViewportRow,
                )
                if (_autoSnap.value) {
                    // Snap to last page
                    _currentPage.value = maxPage()
                    _newOutputLines.value = 0
                } else {
                    // Track new output the user hasn't seen
                    val newLines = msg.lines.size - oldLineCount
                    if (newLines > 0) {
                        _newOutputLines.value += newLines
                    }
                }
            }
            is ProtocolMessage.SessionScreenDelta -> {
                val current = _screen.value
                if (current.sessionId == msg.sessionId && current.seq == msg.baseSeq) {
                    // Apply delta: copy lines, overwrite changed indices
                    val newLines = MutableList(msg.totalLines) { i ->
                        msg.changedLines[i] ?: if (i < current.lines.size) current.lines[i] else ""
                    }
                    val oldLineCount = current.lines.size
                    _screen.value = ScreenState(
                        sessionId = msg.sessionId,
                        lines = newLines,
                        cursorRow = msg.cursorRow,
                        cursorCol = msg.cursorCol,
                        seq = msg.seq,
                        version = msg.version,
                        scrollbackTotalLines = current.scrollbackTotalLines,
                        scrollbackViewportRow = current.scrollbackViewportRow,
                    )
                    if (_autoSnap.value) {
                        _currentPage.value = maxPage()
                        _newOutputLines.value = 0
                    } else {
                        val newLineCount = newLines.size - oldLineCount
                        if (newLineCount > 0) {
                            _newOutputLines.value += newLineCount
                        }
                    }
                } else {
                    // Seq mismatch — request resync
                    coordinatorClient.requestResync(msg.sessionId)
                }
            }
            is ProtocolMessage.SessionListResult -> {
                _sessions.value = msg.sessions
            }
            is ProtocolMessage.SessionSwitched -> {
                _currentSessionId.value = msg.sessionId
                _currentPage.value = 0
                _autoSnap.value = true
                _newOutputLines.value = 0
                refreshSessionExited()
            }
            is ProtocolMessage.SessionExited -> {
                exitedSessions[msg.sessionId] = msg.exitCode
                if (msg.sessionId == _currentSessionId.value) {
                    refreshSessionExited()
                    // Cancel active voice input
                    autoSendJob?.cancel()
                    processingTimeoutJob?.cancel()
                    _voiceState.value = VoiceInputState.Idle
                    _transcript.value = TranscriptState()
                    onRoleRevoked?.invoke()
                }
                // Update session state in list
                _sessions.value = _sessions.value.map { s ->
                    if (s.id == msg.sessionId) SessionInfo(s.id, s.name, "exited") else s
                }
            }
            is ProtocolMessage.SessionRestarted -> {
                exitedSessions.remove(msg.sessionId)
                refreshSessionExited()
                // Update session state in list: exited → running
                _sessions.value = _sessions.value.map { s ->
                    if (s.id == msg.sessionId) SessionInfo(s.id, s.name, "running") else s
                }
            }
            is ProtocolMessage.SignalAccepted -> {
                // ACK received — optimistic flash already showing
                signalInFlight = false
            }
            is ProtocolMessage.Error -> {
                if (signalInFlight && msg.code == "SESSION_ERROR") {
                    signalInFlight = false
                    _signalFeedback.value = "FAILED"
                    signalDismissJob?.cancel()
                    signalDismissJob = scope.launch {
                        delay(2000)
                        _signalFeedback.value = null
                    }
                }
            }
            is ProtocolMessage.AudioStreamReady -> {
                onAudioStreamReady?.invoke()
            }
            is ProtocolMessage.Transcript -> {
                _transcript.value = TranscriptState(
                    text = msg.text,
                    confidence = msg.confidence,
                    isFinal = msg.isFinal,
                    seq = msg.seq,
                    classification = msg.classification,
                )
                if (msg.isFinal) {
                    processingTimeoutJob?.cancel()
                    handleFinalTranscript(msg)
                }
            }
            is ProtocolMessage.InputAccepted -> {
                showSendingState(msg.text)
            }
            is ProtocolMessage.AudioStreamClosed -> {
                when (_voiceState.value) {
                    is VoiceInputState.Listening -> {
                        _voiceState.value = VoiceInputState.Processing
                        startProcessingTimeout()
                    }
                    is VoiceInputState.Processing -> {
                        // Stream closed but no final transcript arrived — reset
                        if (msg.reason == "timeout" || msg.reason == "error") {
                            _voiceState.value = VoiceInputState.Idle
                            processingTimeoutJob?.cancel()
                        }
                    }
                    else -> {}
                }
            }
            is ProtocolMessage.RoleGranted -> {
                if (msg.roleVersion > lastRoleVersion) {
                    lastRoleVersion = msg.roleVersion
                    _role.value = msg.role
                }
            }
            is ProtocolMessage.RoleRevoked -> {
                if (msg.roleVersion > lastRoleVersion) {
                    lastRoleVersion = msg.roleVersion
                    _role.value = msg.newRole
                    // Auto-cancel any active voice capture
                    autoSendJob?.cancel()
                    processingTimeoutJob?.cancel()
                    _voiceState.value = VoiceInputState.Idle
                    _transcript.value = TranscriptState()
                    onRoleRevoked?.invoke()
                }
            }
            else -> {}
        }
    }

    private fun handleFinalTranscript(msg: ProtocolMessage.Transcript) {
        when (msg.classification) {
            "deny" -> {
                _voiceState.value = VoiceInputState.Denied(msg.text)
                dismissJob?.cancel()
                dismissJob = scope.launch {
                    delay(2000)
                    if (_voiceState.value is VoiceInputState.Denied) {
                        _voiceState.value = VoiceInputState.Idle
                    }
                }
            }
            "confirm" -> {
                _voiceState.value = VoiceInputState.Confirming(
                    text = msg.text,
                    seq = msg.seq,
                    classification = msg.classification,
                )
            }
            else -> { // "safe"
                if (msg.confidence >= autoSendConfidence) {
                    // Show transcript briefly before auto-sending (1.5s grace period)
                    _voiceState.value = VoiceInputState.Confirming(
                        text = msg.text,
                        seq = msg.seq,
                        classification = "auto",
                    )
                    autoSendJob?.cancel()
                    autoSendJob = scope.launch {
                        delay(1500)
                        // Only send if still in the same confirming state (user didn't cancel)
                        val current = _voiceState.value
                        if (current is VoiceInputState.Confirming && current.seq == msg.seq) {
                            coordinatorClient.confirmInput(msg.seq, "send")
                        }
                    }
                } else {
                    // Low confidence — ask for confirmation (no auto-send)
                    _voiceState.value = VoiceInputState.Confirming(
                        text = msg.text,
                        seq = msg.seq,
                        classification = msg.classification,
                    )
                }
            }
        }
    }

    private fun showSendingState(text: String) {
        _voiceState.value = VoiceInputState.Sending(text)
        dismissJob?.cancel()
        dismissJob = scope.launch {
            delay(1500)
            if (_voiceState.value is VoiceInputState.Sending) {
                _voiceState.value = VoiceInputState.Idle
            }
        }
    }

    // ── Voice input actions ──

    fun onPttPressed() {
        _voiceState.value = VoiceInputState.Listening
        _transcript.value = TranscriptState()
        dismissJob?.cancel()
    }

    fun onPttReleased() {
        if (_voiceState.value is VoiceInputState.Listening) {
            _voiceState.value = VoiceInputState.Processing
            startProcessingTimeout()
        }
    }

    private fun startProcessingTimeout() {
        processingTimeoutJob?.cancel()
        processingTimeoutJob = scope.launch {
            delay(10_000) // 10s max wait for final transcript
            if (_voiceState.value is VoiceInputState.Processing) {
                _voiceState.value = VoiceInputState.Idle
            }
        }
    }

    fun confirmTranscript() {
        val state = _voiceState.value
        if (state is VoiceInputState.Confirming) {
            autoSendJob?.cancel()
            coordinatorClient.confirmInput(state.seq, "send")
        }
    }

    fun cancelTranscript() {
        val state = _voiceState.value
        if (state is VoiceInputState.Confirming) {
            autoSendJob?.cancel()
            coordinatorClient.confirmInput(state.seq, "cancel")
            _voiceState.value = VoiceInputState.Idle
        }
    }

    fun sendSignal(signal: String) {
        if (_sessionExited.value != null) return
        val sessionId = _currentSessionId.value
        if (sessionId.isNotEmpty()) {
            coordinatorClient.sendSignal(sessionId, signal)
            signalInFlight = true
            _signalFeedback.value = signal
            signalDismissJob?.cancel()
            signalDismissJob = scope.launch {
                delay(1000)
                if (_signalFeedback.value == signal) {
                    _signalFeedback.value = null
                }
                signalInFlight = false
            }
        }
    }

    fun setLinesPerPage(count: Int) {
        if (count > 0) linesPerPage = count
    }

    fun nextPage() {
        val max = maxPage()
        if (_currentPage.value < max) {
            _currentPage.value++
        }
        if (_currentPage.value >= max) {
            // Reached the end, re-enable auto-snap
            _autoSnap.value = true
            _newOutputLines.value = 0
        }
    }

    fun previousPage() {
        if (_currentPage.value > 0) {
            _currentPage.value--
            _autoSnap.value = false
        }
    }

    fun snapToLatest() {
        _currentPage.value = maxPage()
        _autoSnap.value = true
        _newOutputLines.value = 0
    }

    fun nextSession() {
        val list = _sessions.value
        if (list.size <= 1) return
        val currentIdx = list.indexOfFirst { it.id == _currentSessionId.value }
        val nextIdx = (currentIdx + 1) % list.size
        coordinatorClient.switchSession(list[nextIdx].id)
    }

    fun previousSession() {
        val list = _sessions.value
        if (list.size <= 1) return
        val currentIdx = list.indexOfFirst { it.id == _currentSessionId.value }
        val prevIdx = if (currentIdx <= 0) list.size - 1 else currentIdx - 1
        coordinatorClient.switchSession(list[prevIdx].id)
    }

    /** Total pages for the current screen content. */
    fun totalPages(): Int {
        if (linesPerPage <= 0) return 1
        val lineCount = _screen.value.lines.size
        return ((lineCount + linesPerPage - 1) / linesPerPage).coerceAtLeast(1)
    }

    private fun maxPage(): Int = (totalPages() - 1).coerceAtLeast(0)

    /** Get lines for the current page. */
    fun currentPageLines(): List<String> {
        val allLines = _screen.value.lines
        if (linesPerPage <= 0) return allLines
        val start = _currentPage.value * linesPerPage
        val end = (start + linesPerPage).coerceAtMost(allLines.size)
        return if (start < allLines.size) allLines.subList(start, end) else emptyList()
    }
}
