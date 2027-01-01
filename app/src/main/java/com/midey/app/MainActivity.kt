package com.midey.app

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.splashscreen.SplashScreenViewProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.midey.app.ui.LocalCurrency
import com.midey.app.ui.LocalIs24Hour
import com.midey.app.ui.MideyRoot
import com.midey.app.ui.registro.RegistroViewModel
import com.midey.app.ui.theme.MideyTheme
import com.midey.app.ui.turnos.TurnosViewModel

class MainActivity : ComponentActivity() {
    private val factory = viewModelFactory {
        initializer { RegistroViewModel((application as MideyApp).dao) }
        initializer { TurnosViewModel((application as MideyApp).dao) }
    }
    private val registro: RegistroViewModel by viewModels { factory }
    private val turnos: TurnosViewModel by viewModels { factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setOnExitAnimationListener(::leaveSplash)
        val app = application as MideyApp
        // Al recrear la actividad, el aviso que la abrió ya se atendió.
        if (savedInstanceState == null) openReminder(intent)
        setContent {
            val settings by app.settings.settings.collectAsStateWithLifecycle()
            val dark = settings.darkTheme ?: isSystemInDarkTheme()
            // También al cambiar la configuración: el sistema repone entonces los iconos de las barras.
            DisposableEffect(dark, LocalConfiguration.current.uiMode) {
                val bars = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(bars, bars)
                onDispose {}
            }
            MideyTheme(dark) {
                CompositionLocalProvider(
                    LocalIs24Hour provides DateFormat.is24HourFormat(this),
                    LocalCurrency provides settings.currency,
                ) {
                    MideyRoot(registro, turnos, app.settings, app.account, app.updates)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openReminder(intent)
    }

    private fun openReminder(intent: Intent) {
        Recordatorios.dayOf(intent)?.let { registro.openDay(it) }
    }

    /** Deja terminar la animación del icono y descubre la app con un fundido breve. */
    private fun leaveSplash(splash: SplashScreenViewProvider) {
        // Antes de Android 12 el icono es fijo y no hay animación que esperar.
        val remaining = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || splash.iconAnimationStartMillis == 0L) 0L
        else splash.iconAnimationStartMillis + splash.iconAnimationDurationMillis - System.currentTimeMillis()
        splash.view.animate()
            .alpha(0f)
            .setStartDelay(remaining.coerceIn(0L, splash.iconAnimationDurationMillis.coerceAtLeast(0L)))
            .setDuration(220L)
            .withEndAction(splash::remove)
    }
}
