package com.midey.app

import android.app.Application
import com.midey.app.data.MideyDatabase
import com.midey.app.data.SettingsStore

class MideyApp : Application() {
    val dao by lazy { MideyDatabase.create(this).dao() }
    val settings by lazy { SettingsStore(this) }
}
