package com.magi.glasses.state

/** Voice input state machine states. */
sealed class VoiceInputState {
    data object Idle : VoiceInputState()
    data object Listening : VoiceInputState()
    data object Processing : VoiceInputState()
    data class Confirming(
        val text: String,
        val seq: Int,
        val classification: String,
    ) : VoiceInputState()
    data class Sending(val text: String) : VoiceInputState()
    data class Denied(val text: String) : VoiceInputState()
}

/** Latest transcript from STT. */
data class TranscriptState(
    val text: String = "",
    val confidence: Float = 0f,
    val isFinal: Boolean = false,
    val seq: Int = 0,
    val classification: String = "safe",
)
