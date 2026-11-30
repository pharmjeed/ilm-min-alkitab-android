package com.pharmjeed.ilmminalkitab

import android.app.Application
import android.content.Context
import com.pharmjeed.ilmminalkitab.packs.Content
import com.pharmjeed.ilmminalkitab.packs.PackStore

class IlmApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        app = this
        Prefs.init(this)
        Settings.load()
        com.pharmjeed.ilmminalkitab.account.Account.load()
        com.pharmjeed.ilmminalkitab.account.HiddenStore.load()
        // before any pack is read: apply a version that finished downloading last time, drop stale downloads
        PackStore.prepareAtLaunch()
        Content.warm()
    }

    companion object {
        lateinit var app: IlmApplication
            private set
        val context: Context get() = app
    }
}
