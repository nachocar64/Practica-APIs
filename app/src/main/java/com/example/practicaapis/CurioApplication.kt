package com.example.practicaapis

import android.app.Application

class CurioApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: CurioApplication
            private set
    }
}
