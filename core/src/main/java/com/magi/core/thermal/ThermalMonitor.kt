package com.magi.core.thermal

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import java.io.File

/**
 * Reads CPU temperature from /sys/class/thermal/thermal_zone* /temp
 * Falls back to PowerManager.getCurrentThermalStatus() on API 29+.
 */
class ThermalMonitor(private val context: Context) {

    private val thermalDir = File("/sys/class/thermal")

    /** Read CPU temp in °C from sysfs. Returns null if unavailable. */
    fun readCpuTempC(): Float? {
        if (!thermalDir.exists()) return null
        val zones = thermalDir.listFiles { f -> f.name.startsWith("thermal_zone") } ?: return null
        for (zone in zones) {
            try {
                val tempFile = File(zone, "temp")
                if (tempFile.canRead()) {
                    val raw = tempFile.readText().trim().toIntOrNull() ?: continue
                    // Values > 1000 are millidegrees; values < 200 are already °C
                    return if (raw > 1000) raw / 1000f else raw.toFloat()
                }
            } catch (_: Exception) {
                continue
            }
        }
        return null
    }

    /** Read first available CPU frequency in MHz, or null. */
    fun readCpuFreqMhz(): Int? {
        try {
            val file = File("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq")
            if (file.canRead()) {
                val khz = file.readText().trim().toIntOrNull() ?: return null
                return khz / 1000
            }
        } catch (_: Exception) {}
        return null
    }

    /** PowerManager thermal status (API 29+): 0=None, 1=Light...6=Shutdown */
    fun getThermalStatus(): Int {
        if (Build.VERSION.SDK_INT < 29) return 0
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.currentThermalStatus
    }

    /** Battery percentage 0-100 */
    fun getBatteryPct(): Int {
        return try {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            if (level >= 0 && scale > 0) (level * 100) / scale else -1
        } catch (_: Exception) {
            -1
        }
    }

    /** Battery temperature in °C */
    fun getBatteryTempC(): Float {
        return try {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val tenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
            tenths / 10f
        } catch (_: Exception) {
            0f
        }
    }

    /** Runtime memory usage in MB */
    fun getMemoryMb(): Int {
        val rt = Runtime.getRuntime()
        val used = rt.totalMemory() - rt.freeMemory()
        return (used / (1024 * 1024)).toInt()
    }
}
