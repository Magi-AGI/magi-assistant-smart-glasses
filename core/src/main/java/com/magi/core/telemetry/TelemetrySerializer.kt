package com.magi.core.telemetry

/**
 * Manual JSON serialization — zero external dependencies.
 * Produces one JSON line per event with common fields prepended.
 */
object TelemetrySerializer {

    fun serialize(event: TelemetryEvent, ts: String, env: String, seq: Long): String {
        val sb = StringBuilder(256)
        sb.append('{')
        appendString(sb, "ts", ts); sb.append(',')
        appendString(sb, "test", event.test); sb.append(',')
        appendString(sb, "env", env); sb.append(',')
        appendString(sb, "event", event.event); sb.append(',')
        appendLong(sb, "seq", seq)

        when (event) {
            is KeypressEvent -> serializeKeypress(sb, event)
            is GestureEvent -> serializeGesture(sb, event)
            is LegibilityEvent -> serializeLegibility(sb, event)
            is ThermalSampleEvent -> serializeThermal(sb, event)
            is NetworkEvent -> serializeNetwork(sb, event)
            is ServiceEvent -> serializeService(sb, event)
        }

        sb.append('}')
        return sb.toString()
    }

    private fun serializeKeypress(sb: StringBuilder, e: KeypressEvent) {
        sb.append(','); appendInt(sb, "keycode", e.keycode)
        sb.append(','); appendString(sb, "keycode_name", e.keycodeName)
        sb.append(','); appendString(sb, "action", e.action)
        sb.append(','); appendString(sb, "source", e.source)
        sb.append(','); appendString(sb, "app_state", e.appState)
        sb.append(','); appendNullableLong(sb, "duration_ms", e.durationMs)
    }

    private fun serializeGesture(sb: StringBuilder, e: GestureEvent) {
        sb.append(','); appendString(sb, "gesture_type", e.gestureType)
        sb.append(",\"raw_events\":[")
        e.rawEvents.forEachIndexed { i, tp ->
            if (i > 0) sb.append(',')
            sb.append("{\"action\":\"").append(escapeJson(tp.action)).append('"')
            sb.append(",\"x\":").append(tp.x)
            sb.append(",\"y\":").append(tp.y)
            sb.append(",\"pressure\":").append(tp.pressure)
            sb.append(",\"ts_ms\":").append(tp.tsMs)
            sb.append('}')
        }
        sb.append(']')
        sb.append(','); appendFloat(sb, "confidence", e.confidence)
        sb.append(','); appendNullableBoolean(sb, "correct", e.correct)
    }

    private fun serializeLegibility(sb: StringBuilder, e: LegibilityEvent) {
        sb.append(','); appendInt(sb, "font_size_pt", e.fontSizePt)
        sb.append(','); appendString(sb, "color_scheme", e.colorScheme)
        sb.append(','); appendString(sb, "test_string", e.testString)
        sb.append(','); appendInt(sb, "chars_per_line", e.charsPerLine)
        sb.append(','); appendBoolean(sb, "read_correctly", e.readCorrectly)
        sb.append(','); appendLong(sb, "read_time_ms", e.readTimeMs)
        sb.append(','); appendString(sb, "notes", e.notes)
    }

    private fun serializeThermal(sb: StringBuilder, e: ThermalSampleEvent) {
        sb.append(','); appendFloat(sb, "cpu_temp_c", e.cpuTempC)
        sb.append(','); appendInt(sb, "battery_pct", e.batteryPct)
        sb.append(','); appendFloat(sb, "battery_temp_c", e.batteryTempC)
        sb.append(','); appendNullableInt(sb, "cpu_freq_mhz", e.cpuFreqMhz)
        sb.append(','); appendBoolean(sb, "throttled", e.throttled)
        sb.append(','); appendFloat(sb, "elapsed_min", e.elapsedMin)
        sb.append(','); appendBoolean(sb, "process_alive", e.processAlive)
        sb.append(','); appendInt(sb, "memory_mb", e.memoryMb)
        sb.append(','); appendNullableInt(sb, "trim_memory_level", e.trimMemoryLevel)
    }

    private fun serializeNetwork(sb: StringBuilder, e: NetworkEvent) {
        sb.append(','); appendString(sb, "tailscale_type", e.tailscaleType)
        sb.append(','); appendNullableString(sb, "derp_region", e.derpRegion)
        sb.append(','); appendNullableLong(sb, "latency_ms", e.latencyMs)
        sb.append(','); appendNullableFloat(sb, "packet_loss_pct", e.packetLossPct)
        sb.append(','); appendString(sb, "connection_type", e.connectionType)
        sb.append(','); appendNullableLong(sb, "reconnect_ms", e.reconnectMs)
        sb.append(','); appendNullableString(sb, "route_table", e.routeTable)
    }

    private fun serializeService(sb: StringBuilder, e: ServiceEvent) {
        sb.append(','); appendLong(sb, "uptime_ms", e.uptimeMs)
        sb.append(','); appendBoolean(sb, "ws_connected", e.wsConnected)
        sb.append(','); appendBoolean(sb, "foreground_service_alive", e.foregroundServiceAlive)
        sb.append(','); appendBoolean(sb, "wakelock_held", e.wakelockHeld)
        sb.append(','); appendNullableString(sb, "trigger", e.trigger)
    }

    // --- helpers ---

    private fun appendString(sb: StringBuilder, key: String, value: String) {
        sb.append('"').append(key).append("\":\"").append(escapeJson(value)).append('"')
    }

    private fun appendNullableString(sb: StringBuilder, key: String, value: String?) {
        sb.append('"').append(key).append("\":")
        if (value == null) sb.append("null") else sb.append('"').append(escapeJson(value)).append('"')
    }

    private fun appendInt(sb: StringBuilder, key: String, value: Int) {
        sb.append('"').append(key).append("\":").append(value)
    }

    private fun appendNullableInt(sb: StringBuilder, key: String, value: Int?) {
        sb.append('"').append(key).append("\":").append(value ?: "null")
    }

    private fun appendLong(sb: StringBuilder, key: String, value: Long) {
        sb.append('"').append(key).append("\":").append(value)
    }

    private fun appendNullableLong(sb: StringBuilder, key: String, value: Long?) {
        sb.append('"').append(key).append("\":").append(value ?: "null")
    }

    private fun appendFloat(sb: StringBuilder, key: String, value: Float) {
        sb.append('"').append(key).append("\":").append(value)
    }

    private fun appendNullableFloat(sb: StringBuilder, key: String, value: Float?) {
        sb.append('"').append(key).append("\":").append(value ?: "null")
    }

    private fun appendBoolean(sb: StringBuilder, key: String, value: Boolean) {
        sb.append('"').append(key).append("\":").append(value)
    }

    private fun appendNullableBoolean(sb: StringBuilder, key: String, value: Boolean?) {
        sb.append('"').append(key).append("\":").append(value ?: "null")
    }

    private fun escapeJson(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (c.code < 0x20) {
                    sb.append("\\u").append(String.format("%04x", c.code))
                } else {
                    sb.append(c)
                }
            }
        }
        return sb.toString()
    }
}
