package com.pharmjeed.ilmminalkitab

import android.app.Application
import android.content.Context

class IlmApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        app = this
        Prefs.init(this)
        Settings.load()
    }

    companion object {
        lateinit var app: IlmApplication
            private set
        val context: Context get() = app
    }
}
