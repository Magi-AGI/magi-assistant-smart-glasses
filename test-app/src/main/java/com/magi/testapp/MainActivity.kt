package com.magi.testapp

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.magi.testapp.navigation.NavGraph
import com.magi.testapp.navigation.Screen
import com.magi.testapp.ui.theme.MagiTestTheme
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class MainActivity : ComponentActivity() {

    private val _keyEvents = MutableSharedFlow<KeyEvent>(extraBufferCapacity = 64)
    val keyEvents = _keyEvents.asSharedFlow()

    private val _motionEvents = MutableSharedFlow<MotionEvent>(extraBufferCapacity = 256)
    val motionEvents = _motionEvents.asSharedFlow()

    private var selectedEnv by mutableStateOf("E1")

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* results logged but not blocking — tests degrade gracefully */ }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestRequiredPermissions()

        setContent {
            MagiTestTheme {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route

                val currentScreen = Screen.tests.find { it.route == currentRoute }

                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = {
                                Column {
                                    Text(currentScreen?.title ?: "Magi Test")
                                    if (currentRoute != Screen.Home.route) {
                                        Row {
                                            listOf("E1", "E2", "E3").forEach { env ->
                                                FilterChip(
                                                    selected = selectedEnv == env,
                                                    onClick = {
                                                        selectedEnv = env
                                                        MagiTestApplication.instance.logger.currentEnv = env
                                                    },
                                                    label = { Text(env) },
                                                    modifier = Modifier.padding(end = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        )
                    }
                ) { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        NavGraph(navController = navController, env = selectedEnv)
                    }
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        _keyEvents.tryEmit(event)
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        _motionEvents.tryEmit(MotionEvent.obtain(event))
        return super.dispatchTouchEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        // Hover events (from touchpads) come through here, not dispatchTouchEvent
        _motionEvents.tryEmit(MotionEvent.obtain(event))
        return super.dispatchGenericMotionEvent(event)
    }

    private fun requestRequiredPermissions() {
        val needed = mutableListOf<String>()

        // RECORD_AUDIO — required for T4 thermal audio load
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.RECORD_AUDIO)
        }

        // POST_NOTIFICATIONS — required on API 33+ for foreground service visibility
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }
}
