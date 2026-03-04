package com.magi.testapp.navigation

sealed class Screen(val route: String, val title: String, val subtitle: String) {
    data object Home : Screen("home", "Home", "Test Picker")
    data object T1 : Screen("t1", "T1: Buttons", "Keycode Mapping")
    data object T2 : Screen("t2", "T2: Touchpad", "Gesture Mapping")
    data object T3 : Screen("t3", "T3: Legibility", "Font Readability")
    data object T4 : Screen("t4", "T4: Thermal", "Endurance Test")
    data object T5 : Screen("t5", "T5: Network", "Latency & Routing")
    data object T6 : Screen("t6", "T6: Service", "FG Persistence")

    companion object {
        val tests = listOf(T1, T2, T3, T4, T5, T6)
    }
}
