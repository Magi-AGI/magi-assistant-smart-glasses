package com.magi.core.coordinator

sealed class CoordinatorState {
    data object Idle : CoordinatorState()
    data object Connecting : CoordinatorState()
    data object Authenticating : CoordinatorState()
    data object Connected : CoordinatorState()
    data class Reconnecting(val attempt: Int = 0) : CoordinatorState()
    data class Failed(val reason: String) : CoordinatorState()
}
