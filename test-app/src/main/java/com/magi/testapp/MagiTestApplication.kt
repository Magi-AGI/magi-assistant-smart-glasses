package com.magi.testapp

import android.app.Application
import com.magi.core.telemetry.TelemetryLogger

class MagiTestApplication : Application() {

    lateinit var logger: TelemetryLogger
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        logger = TelemetryLogger.create(this)
    }

    companion object {
        lateinit var instance: MagiTestApplication
            private set
    }
}
