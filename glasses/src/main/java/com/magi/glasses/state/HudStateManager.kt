package com.magi.glasses.state

import com.magi.glasses.coordinator.CoordinatorClient
import com.magi.glasses.protocol.ProtocolMessage
import com.magi.glasses.protocol.SessionInfo
import kotlinx.coroutines.CoroutineScope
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

    // How many terminal lines fit on one page (updated by UI)
    private var linesPerPage: Int = 20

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
            is ProtocolMessage.SessionListResult -> {
                _sessions.value = msg.sessions
            }
            is ProtocolMessage.SessionSwitched -> {
                _currentSessionId.value = msg.sessionId
                _currentPage.value = 0
                _autoSnap.value = true
                _newOutputLines.value = 0
            }
            is ProtocolMessage.Error -> {
                // UI will observe coordinator state for errors
            }
            else -> {}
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
