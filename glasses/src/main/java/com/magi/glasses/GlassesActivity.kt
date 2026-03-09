package com.magi.glasses

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.magi.glasses.audio.AudioCaptureService
import com.magi.core.coordinator.CoordinatorClient
import com.magi.core.coordinator.CoordinatorState
import com.magi.glasses.input.HudGestureClassifier
import com.magi.glasses.input.PttKeyHandler
import com.magi.glasses.service.GlassesForegroundService
import com.magi.glasses.state.HudStateManager
import com.magi.glasses.state.VoiceInputState
import com.magi.glasses.ui.connecting.ConnectingScreen
import com.magi.glasses.ui.hud.HudScreen
import com.magi.glasses.ui.settings.GlassesPrefs
import com.magi.glasses.ui.settings.SettingsScreen
import com.magi.glasses.ui.theme.GlassesTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class GlassesActivity : ComponentActivity() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val coordinatorClient = CoordinatorClient()
    private lateinit var hudState: HudStateManager
    private val gestureClassifier = HudGestureClassifier()
    private val pttKeyHandler = PttKeyHandler()
    private lateinit var audioCapture: AudioCaptureService

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestPermissions()

        hudState = HudStateManager(coordinatorClient, scope)
        audioCapture = AudioCaptureService(this, scope)

        // Load preferences
        val savedPttKey = GlassesPrefs.getPttKeyCode(this)
        pttKeyHandler.setKeyCode(savedPttKey)
        hudState.autoSendConfidence = GlassesPrefs.getAutoSendConfidence(this)
        hudState.onAudioStreamReady = { onAudioStreamReady() }
        hudState.onRoleRevoked = { stopVoiceCapture() }

        // Wire PTT → audio capture → coordinator
        pttKeyHandler.setOnPttListener(
            onPressed = { startVoiceCapture() },
            onReleased = { stopVoiceCapture() },
        )

        // Wire audio chunks to coordinator — binary frames, only send after server is ready
        audioCapture.onChunk = { pcmData, seq ->
            if (audioStreamReady) {
                coordinatorClient.sendAudioChunkBinary(pcmData, seq)
            }
        }

        // Wire gesture actions to HUD state
        gestureClassifier.setOnActionListener { action ->
            val voiceState = hudState.voiceState.value
            // In Confirming state: tap=confirm, swipe left=cancel, others ignored
            if (voiceState is VoiceInputState.Confirming) {
                when (action) {
                    HudGestureClassifier.HudAction.TAP -> hudState.confirmTranscript()
                    HudGestureClassifier.HudAction.PREV_PAGE -> hudState.cancelTranscript() // swipe left = cancel
                    else -> {} // ignore other gestures to prevent accidental cancel
                }
                return@setOnActionListener
            }

            when (action) {
                HudGestureClassifier.HudAction.NEXT_PAGE -> hudState.nextPage()
                HudGestureClassifier.HudAction.PREV_PAGE -> hudState.previousPage()
                HudGestureClassifier.HudAction.NEXT_SESSION -> hudState.nextSession()
                HudGestureClassifier.HudAction.PREV_SESSION -> hudState.previousSession()
                HudGestureClassifier.HudAction.TAP -> hudState.snapToLatest()
                HudGestureClassifier.HudAction.HOLD -> hudState.sendSignal("SIGINT")
                HudGestureClassifier.HudAction.LONG_HOLD -> hudState.sendSignal("SIGKILL")
            }
        }

        // Share coordinator client with foreground service
        GlassesForegroundService._coordinatorClient = coordinatorClient

        // Auto-connect if settings are saved
        val savedUrl = GlassesPrefs.getUrl(this)
        val savedToken = GlassesPrefs.getToken(this)

        setContent {
            GlassesTheme {
                val connState by coordinatorClient.state.collectAsState()
                val fontSizeSp = GlassesPrefs.getFontSize(this@GlassesActivity)

                // Calculate lines per page (approximate)
                val linesPerPage = (20 * (16f / fontSizeSp)).toInt().coerceAtLeast(5)
                hudState.setLinesPerPage(linesPerPage)

                when (connState) {
                    is CoordinatorState.Idle -> {
                        SettingsScreen(
                            onConnect = { url, token -> connect(url, token) },
                        )
                    }
                    is CoordinatorState.Connected -> {
                        HudScreen(
                            hudState = hudState,
                            connectionState = connState,
                            fontSizeSp = fontSizeSp,
                        )
                    }
                    else -> {
                        ConnectingScreen(state = connState)
                    }
                }
            }
        }

        // Auto-connect if we have saved settings
        if (savedUrl.isNotEmpty() && savedToken.isNotEmpty()) {
            connect(savedUrl, savedToken)
        }
    }

    private var audioStreamActive = false
    private var audioStreamReady = false

    private fun startVoiceCapture() {
        if (!hudState.isOperator) return
        if (hudState.isCurrentSessionExited) return
        val sessionId = hudState.currentSessionId.value
        if (sessionId.isEmpty()) return

        if (!audioCapture.start()) {
            // Mic unavailable (permission denied or hardware init failed)
            return
        }

        audioStreamActive = true
        audioStreamReady = false
        hudState.onPttPressed()
        coordinatorClient.startAudioStream(sessionId)
    }

    private fun stopVoiceCapture() {
        if (!audioStreamActive) return
        audioStreamActive = false
        audioStreamReady = false

        audioCapture.stop()
        coordinatorClient.endAudioStream()
        hudState.onPttReleased()
    }

    /** Called by HudStateManager when AudioStreamReady is received. */
    fun onAudioStreamReady() {
        audioStreamReady = true
    }

    private fun connect(url: String, token: String) {
        // Refresh runtime settings (may have changed in SettingsScreen)
        pttKeyHandler.setKeyCode(GlassesPrefs.getPttKeyCode(this))
        hudState.autoSendConfidence = GlassesPrefs.getAutoSendConfidence(this)

        coordinatorClient.connect(url, token, device = "glasses")
        GlassesForegroundService.start(this)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (pttKeyHandler.onKeyEvent(event)) return true
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        // Hover events from VITURE touchpad
        if (gestureClassifier.onTouchEvent(event)) return true
        return super.dispatchGenericMotionEvent(event)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        // Touch events from VITURE touchpad
        if (gestureClassifier.onTouchEvent(event)) return true
        return super.dispatchTouchEvent(event)
    }

    override fun onDestroy() {
        audioCapture.stop()
        coordinatorClient.disconnect()
        GlassesForegroundService.stop(this)
        super.onDestroy()
    }

    private fun requestPermissions() {
        val needed = mutableListOf<String>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                needed.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.RECORD_AUDIO)
        }

        if (needed.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, needed.toTypedArray(), 1)
        }
    }
}
