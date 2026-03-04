package com.magi.core.telemetry

import android.content.Context
import android.os.Environment
import com.magi.core.util.Timestamps
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.util.concurrent.atomic.AtomicLong

/**
 * NDJSON file writer backed by a coroutine Channel.
 * One JSON object per line, flushed after every write.
 *
 * Storage strategy:
 *   Primary: app-specific external dir (no permission needed, survives uninstall on most OEMs)
 *            → getExternalFilesDir(null)/magi-test/
 *   Fallback: internal files dir if external storage is unavailable
 *
 * Pull via: adb pull /sdcard/Android/data/com.magi.testapp/files/magi-test/
 */
class TelemetryLogger private constructor(
    private val outputFile: File,
    private val scope: CoroutineScope
) {
    private val seq = AtomicLong(0)
    private val channel = Channel<String>(Channel.UNLIMITED)

    var currentEnv: String = "E1"

    init {
        scope.launch(Dispatchers.IO) {
            outputFile.parentFile?.mkdirs()
            OutputStreamWriter(FileOutputStream(outputFile, true), Charsets.UTF_8).use { writer ->
                for (line in channel) {
                    writer.write(line)
                    writer.write("\n")
                    writer.flush()
                }
            }
        }
    }

    fun log(event: TelemetryEvent) {
        val ts = Timestamps.nowIso()
        val seqNum = seq.getAndIncrement()
        val json = TelemetrySerializer.serialize(event, ts, currentEnv, seqNum)
        channel.trySend(json)
    }

    fun close() {
        channel.close()
    }

    val filePath: String get() = outputFile.absolutePath

    companion object {
        private const val SUB_DIR = "magi-test"

        fun create(context: Context): TelemetryLogger {
            // App-specific external storage — no runtime permissions required
            val extDir = if (Environment.getExternalStorageState() == Environment.MEDIA_MOUNTED) {
                context.getExternalFilesDir(null)
            } else {
                null
            }
            val baseDir = File(extDir ?: context.filesDir, SUB_DIR)
            baseDir.mkdirs()
            val fileName = "test-${Timestamps.fileTimestamp()}.ndjson"
            val file = File(baseDir, fileName)
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            return TelemetryLogger(file, scope)
        }
    }
}
