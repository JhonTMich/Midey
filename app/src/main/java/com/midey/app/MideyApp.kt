package com.midey.app

import android.app.Application
import com.google.firebase.FirebaseApp
import com.midey.app.data.CloudAccount
import com.midey.app.data.MideyDatabase
import com.midey.app.data.SettingsStore
import com.midey.app.data.Updates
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
    val updates by lazy { Updates(this, scope) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** null si la app se compiló sin los datos de Firebase. */
    val account by lazy { if (FirebaseApp.getApps(this).isEmpty()) null else CloudAccount(this, dao, scope) }

    override fun onCreate() {
        super.onCreate()
        account // Empieza a sincronizar si hay sesión.
        // El aviso se reprograma solo al activarlo o al cambiar los turnos.
        scope.launch {
            combine(settings.settings.map { it.reminder }.distinctUntilChanged(), dao.shifts(), ::Pair)
                .collect { (enabled, shifts) -> Recordatorios.schedule(this@MideyApp, enabled, shifts) }
        }
    }
}
