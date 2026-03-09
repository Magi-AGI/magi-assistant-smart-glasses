package com.magi.phone

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.magi.core.coordinator.CoordinatorClient
import com.magi.core.coordinator.CoordinatorState
import com.magi.phone.service.PhoneForegroundService
import com.magi.phone.state.PhoneNav
import com.magi.phone.state.PhoneStateManager
import com.magi.phone.ui.dashboard.SessionDashboard
import com.magi.phone.ui.settings.PhonePrefs
import com.magi.phone.ui.settings.PhoneSettingsScreen
import com.magi.phone.ui.terminal.PhoneTerminalScreen
import com.magi.phone.ui.theme.PhoneTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class PhoneActivity : ComponentActivity() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val coordinatorClient = CoordinatorClient()
    private lateinit var phoneState: PhoneStateManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestNotificationPermission()

        phoneState = PhoneStateManager(coordinatorClient, scope)

        val savedUrl = PhonePrefs.getUrl(this)
        val savedToken = PhonePrefs.getToken(this)

        setContent {
            PhoneTheme {
                val connState by coordinatorClient.state.collectAsState()
                val sessions by phoneState.sessions.collectAsState()
                val currentSessionId by phoneState.currentSessionId.collectAsState()
                val screen by phoneState.screen.collectAsState()
                val role by phoneState.role.collectAsState()
                val nav by phoneState.nav.collectAsState()
                val sessionExited by phoneState.sessionExited.collectAsState()
                val signalFeedback by phoneState.signalFeedback.collectAsState()

                when (connState) {
                    is CoordinatorState.Idle,
                    is CoordinatorState.Failed -> {
                        PhoneSettingsScreen(
                            onConnect = { url, token -> connect(url, token) },
                        )
                    }
                    is CoordinatorState.Connected -> {
                        when (nav) {
                            PhoneNav.Terminal -> {
                                val sessionName = sessions.find { it.id == currentSessionId }?.name ?: currentSessionId
                                PhoneTerminalScreen(
                                    connectionState = connState,
                                    role = role,
                                    lines = screen.lines,
                                    sessionName = sessionName,
                                    isOperator = role == "operator",
                                    sessionExited = sessionExited,
                                    signalFeedback = signalFeedback,
                                    onSendInput = { text ->
                                        phoneState.sendInput(currentSessionId, text)
                                    },
                                    onSendRaw = { data ->
                                        phoneState.sendRaw(currentSessionId, data)
                                    },
                                    onTakeControl = {
                                        phoneState.claimOperator()
                                    },
                                    onRestart = {
                                        phoneState.restartSession(currentSessionId)
                                    },
                                    onBack = {
                                        phoneState.navigateBack()
                                    },
                                )
                            }
                            PhoneNav.Dashboard -> {
                                SessionDashboard(
                                    connectionState = connState,
                                    role = role,
                                    sessions = sessions,
                                    currentSessionId = currentSessionId,
                                    onSessionClick = { sessionId ->
                                        phoneState.openTerminal(sessionId)
                                    },
                                )
                            }
                        }
                    }
                    else -> {
                        // Connecting/Authenticating/Reconnecting states
                        SessionDashboard(
                            connectionState = connState,
                            role = role,
                            sessions = sessions,
                            currentSessionId = currentSessionId,
                            onSessionClick = {},
                        )
                    }
                }
            }
        }

        if (savedUrl.isNotEmpty() && savedToken.isNotEmpty()) {
            connect(savedUrl, savedToken)
        }
    }

    private fun connect(url: String, token: String) {
        coordinatorClient.connect(url, token, device = "phone")
        PhoneForegroundService.start(this)
    }

    override fun onDestroy() {
        coordinatorClient.disconnect()
        PhoneForegroundService.stop(this)
        super.onDestroy()
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    1,
                )
            }
        }
    }
}
