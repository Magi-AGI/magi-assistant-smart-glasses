package com.magi.glasses.coordinator

sealed class CoordinatorState {
    data object Idle : CoordinatorState()
    data object Connecting : CoordinatorState()
    data object Authenticating : CoordinatorState()
    data object Connected : CoordinatorState()
    data object Reconnecting : CoordinatorState()
    data class Failed(val reason: String) : CoordinatorState()
}
