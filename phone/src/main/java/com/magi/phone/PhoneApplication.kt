package com.magi.phone

import android.app.Application

class PhoneApplication : Application() {

    companion object {
        lateinit var instance: PhoneApplication
            private set
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
    }
}
