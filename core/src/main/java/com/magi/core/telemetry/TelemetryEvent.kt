package com.magi.core.telemetry

/**
 * Sealed interface matching the frozen telemetry schemas from the Hardware Test Contract.
 * Common fields (ts, test, env, event, seq) are handled by [TelemetryLogger].
 */
sealed interface TelemetryEvent {
    val test: String
    val event: String
}

// T1: Button Events
data class KeypressEvent(
    val keycode: Int,
    val keycodeName: String,
    val action: String, // "DOWN" | "UP"
    val source: String, // "neckband" | "glasses" | "unknown"
    val appState: String, // "foreground" | "background"
    val durationMs: Long? // DOWN→UP duration, null for UP events without tracked DOWN
) : TelemetryEvent {
    override val test = "T1"
    override val event = "keypress"
}

// T2: Touchpad Events
data class TouchPoint(
    val action: String,
    val x: Float,
    val y: Float,
    val pressure: Float,
    val tsMs: Long
)

data class GestureEvent(
    val gestureType: String, // tap|double_tap|long_press|swipe_up|swipe_down|swipe_left|swipe_right|unknown
    val rawEvents: List<TouchPoint>,
    val confidence: Float,
    val correct: Boolean? // null = unannotated
) : TelemetryEvent {
    override val test = "T2"
    override val event = "gesture"
}

// T3: Legibility Events
data class LegibilityEvent(
    val fontSizePt: Int,
    val colorScheme: String, // white_on_black|green_on_black|amber_on_black
    val testString: String,
    val charsPerLine: Int,
    val readCorrectly: Boolean,
    val readTimeMs: Long,
    val notes: String
) : TelemetryEvent {
    override val test = "T3"
    override val event = "legibility_reading"
}

// T4: Thermal Events
data class ThermalSampleEvent(
    val cpuTempC: Float,
    val batteryPct: Int,
    val batteryTempC: Float,
    val cpuFreqMhz: Int?,
    val throttled: Boolean,
    val elapsedMin: Float,
    val processAlive: Boolean,
    val memoryMb: Int,
    val trimMemoryLevel: Int?
) : TelemetryEvent {
    override val test = "T4"
    override val event = "thermal_sample"
}

// T5: Network Events
data class NetworkEvent(
    override val event: String, // network_sample|handoff_start|handoff_complete|ws_disconnect|ws_reconnect|route_dump
    val tailscaleType: String, // direct|derp|offline
    val derpRegion: String?,
    val latencyMs: Long?,
    val packetLossPct: Float?,
    val connectionType: String, // wifi|lte|hotspot|unknown
    val reconnectMs: Long?,
    val routeTable: String?
) : TelemetryEvent {
    override val test = "T5"
}

// T6: Service Persistence Events
data class ServiceEvent(
    override val event: String, // service_heartbeat|service_killed|screen_off|screen_on|glasses_unplug|glasses_replug|ws_status
    val uptimeMs: Long,
    val wsConnected: Boolean,
    val foregroundServiceAlive: Boolean,
    val wakelockHeld: Boolean,
    val trigger: String?
) : TelemetryEvent {
    override val test = "T6"
}
