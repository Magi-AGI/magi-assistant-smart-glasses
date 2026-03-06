package com.magi.glasses

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.magi.glasses.coordinator.CoordinatorClient
import com.magi.glasses.coordinator.CoordinatorState
import com.magi.glasses.input.HudGestureClassifier
import com.magi.glasses.service.GlassesForegroundService
import com.magi.glasses.state.HudStateManager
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestNotificationPermission()

        hudState = HudStateManager(coordinatorClient, scope)

        // Wire gesture actions to HUD state
        gestureClassifier.setOnActionListener { action ->
            when (action) {
                HudGestureClassifier.HudAction.NEXT_PAGE -> hudState.nextPage()
                HudGestureClassifier.HudAction.PREV_PAGE -> hudState.previousPage()
                HudGestureClassifier.HudAction.NEXT_SESSION -> hudState.nextSession()
                HudGestureClassifier.HudAction.PREV_SESSION -> hudState.previousSession()
                HudGestureClassifier.HudAction.TAP -> hudState.snapToLatest()
                HudGestureClassifier.HudAction.HOLD -> {} // Reserved for Phase 1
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

    private fun connect(url: String, token: String) {
        coordinatorClient.connect(url, token)
        GlassesForegroundService.start(this, url, token)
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
        coordinatorClient.disconnect()
        GlassesForegroundService.stop(this)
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
