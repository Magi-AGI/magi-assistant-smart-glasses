package com.magi.phone.state

import com.magi.core.coordinator.CoordinatorClient
import com.magi.core.protocol.ProtocolMessage
import com.magi.core.protocol.SessionInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Phone navigation destinations. */
enum class PhoneNav { Dashboard, Terminal }

/**
 * Central state holder for the phone companion.
 * Subscribes to CoordinatorClient messages and exposes
 * reactive state for the Compose UI.
 */
class PhoneStateManager(
    private val coordinatorClient: CoordinatorClient,
    private val scope: CoroutineScope,
) {
    private val _sessions = MutableStateFlow<List<SessionInfo>>(emptyList())
    val sessions: StateFlow<List<SessionInfo>> = _sessions.asStateFlow()

    private val _currentSessionId = MutableStateFlow("")
    val currentSessionId: StateFlow<String> = _currentSessionId.asStateFlow()

    /** Per-session screen snapshots. Keyed by sessionId. */
    private val screensBySession = mutableMapOf<String, PhoneScreenState>()

    /** Screen state for the currently active session. */
    private val _screen = MutableStateFlow(PhoneScreenState())
    val screen: StateFlow<PhoneScreenState> = _screen.asStateFlow()

    private val _role = MutableStateFlow("viewer")
    val role: StateFlow<String> = _role.asStateFlow()

    /** Explicit navigation state — Dashboard or Terminal. */
    private val _nav = MutableStateFlow(PhoneNav.Dashboard)
    val nav: StateFlow<PhoneNav> = _nav.asStateFlow()

    val isOperator: Boolean get() = _role.value == "operator"

    /** Tracks the latest roleVersion to reject stale role messages. */
    private var lastRoleVersion: Int = -1

    /** Previous session ID before optimistic switch, for rollback on failure. */
    private var previousSessionId: String = ""

    init {
        scope.launch {
            coordinatorClient.messages.collect { msg ->
                handleMessage(msg)
            }
        }
    }

    private fun handleMessage(msg: ProtocolMessage) {
        when (msg) {
            is ProtocolMessage.HelloOk -> {
                _sessions.value = msg.sessions
                _currentSessionId.value = msg.activeSessionId
                _role.value = msg.role
                lastRoleVersion = msg.roleVersion
            }
            is ProtocolMessage.SessionScreen -> {
                val state = PhoneScreenState(
                    sessionId = msg.sessionId,
                    lines = msg.lines,
                    cursorRow = msg.cursorRow,
                    cursorCol = msg.cursorCol,
                    seq = msg.seq,
                    version = msg.version,
                )
                // Store per-session
                screensBySession[msg.sessionId] = state
                // Only update the displayed screen if this is the active session
                if (msg.sessionId == _currentSessionId.value) {
                    _screen.value = state
                }
            }
            is ProtocolMessage.SessionListResult -> {
                _sessions.value = msg.sessions
            }
            is ProtocolMessage.SessionSwitched -> {
                _currentSessionId.value = msg.sessionId
                // Restore cached screen for the new session, or empty
                _screen.value = screensBySession[msg.sessionId] ?: PhoneScreenState()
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
                }
            }
            is ProtocolMessage.Error -> {
                // Rollback optimistic session switch on failure
                if (msg.code == "SESSION_NOT_FOUND" && _nav.value == PhoneNav.Terminal) {
                    _currentSessionId.value = previousSessionId
                    _screen.value = screensBySession[previousSessionId] ?: PhoneScreenState()
                    _nav.value = PhoneNav.Dashboard
                }
            }
            else -> {}
        }
    }

    /** Navigate to the terminal for a session. */
    fun openTerminal(sessionId: String) {
        // Optimistically update local state before server ack to prevent
        // the race where input targets the previous session.
        previousSessionId = _currentSessionId.value
        _currentSessionId.value = sessionId
        _screen.value = screensBySession[sessionId] ?: PhoneScreenState()
        coordinatorClient.switchSession(sessionId)
        _nav.value = PhoneNav.Terminal
    }

    /** Navigate back to the dashboard. */
    fun navigateBack() {
        _nav.value = PhoneNav.Dashboard
    }

    fun switchSession(sessionId: String) {
        coordinatorClient.switchSession(sessionId)
    }

    fun refreshSessions() {
        coordinatorClient.requestSessionList()
    }

    fun sendInput(sessionId: String, text: String) {
        coordinatorClient.sendInput(sessionId, text, "keyboard")
    }

    fun sendRaw(sessionId: String, data: String) {
        coordinatorClient.sendRaw(sessionId, data)
    }

    fun claimOperator(force: Boolean = false) {
        coordinatorClient.claimOperator(force)
    }
}

data class PhoneScreenState(
    val sessionId: String = "",
    val lines: List<String> = emptyList(),
    val cursorRow: Int = 0,
    val cursorCol: Int = 0,
    val seq: Int = 0,
    val version: Int = 0,
)
