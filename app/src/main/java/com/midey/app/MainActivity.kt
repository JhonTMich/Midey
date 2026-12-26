package com.midey.app

import android.graphics.Color
import android.os.Bundle
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.midey.app.ui.LocalCurrency
import com.midey.app.ui.LocalIs24Hour
import com.midey.app.ui.MideyRoot
import com.midey.app.ui.registro.RegistroViewModel
import com.midey.app.ui.theme.MideyTheme
import com.midey.app.ui.turnos.TurnosViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as MideyApp
        val factory = viewModelFactory {
            initializer { RegistroViewModel(app.dao) }
            initializer { TurnosViewModel(app.dao) }
        }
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
                    MideyRoot(viewModel(factory = factory), viewModel(factory = factory), app.settings, dark)
                }
            }
        }
    }
}
