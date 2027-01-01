package com.midey.app

import android.app.Application
import com.midey.app.data.MideyDatabase
import com.midey.app.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MideyApp : Application() {
    val dao by lazy { MideyDatabase.create(this).dao() }
    val settings by lazy { SettingsStore(this) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        // El aviso se reprograma solo al activarlo o al cambiar los turnos.
        scope.launch {
            combine(settings.settings.map { it.reminder }.distinctUntilChanged(), dao.shifts(), ::Pair)
                .collect { (enabled, shifts) -> Recordatorios.schedule(this@MideyApp, enabled, shifts) }
        }
    }
}
