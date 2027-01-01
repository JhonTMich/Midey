package com.midey.app.data

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class Currency(val symbol: String, val label: String)

val Currencies = listOf(
    Currency("S/", "Soles"),
    Currency("$", "Pesos"),
    Currency("US$", "Dólares"),
    Currency("Bs", "Bolivianos"),
    Currency("Q", "Quetzales"),
    Currency("L", "Lempiras"),
    Currency("€", "Euros"),
)

data class Settings(
    /** null: se sigue el tema del sistema. */
    val darkTheme: Boolean?,
    val currency: String,
    /** Avisar al terminar un turno si falta anotar la caja. */
    val reminder: Boolean,
)

/** Preferencias leídas de forma síncrona para que el primer cuadro ya salga con el tema correcto. */
class SettingsStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(
        Settings(
            darkTheme = if (prefs.contains(DARK)) prefs.getBoolean(DARK, false) else null,
            currency = prefs.getString(CURRENCY, null) ?: Currencies.first().symbol,
            reminder = prefs.getBoolean(REMINDER, false),
        ),
    )
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    /** null vuelve a seguir el tema del sistema. */
    fun setDarkTheme(dark: Boolean?) {
        prefs.edit().apply { if (dark == null) remove(DARK) else putBoolean(DARK, dark) }.apply()
        _settings.update { it.copy(darkTheme = dark) }
        // Así la pantalla de arranque del sistema también respeta el tema elegido.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(UiModeManager::class.java).setApplicationNightMode(
                when (dark) {
                    true -> UiModeManager.MODE_NIGHT_YES
                    false -> UiModeManager.MODE_NIGHT_NO
                    null -> UiModeManager.MODE_NIGHT_AUTO
                },
            )
        }
    }

    fun setCurrency(symbol: String) {
        prefs.edit().putString(CURRENCY, symbol).apply()
        _settings.update { it.copy(currency = symbol) }
    }

    fun setReminder(on: Boolean) {
        prefs.edit().putBoolean(REMINDER, on).apply()
        _settings.update { it.copy(reminder = on) }
    }

    private companion object {
        const val DARK = "dark_theme"
        const val CURRENCY = "currency"
        const val REMINDER = "reminder"
    }
}
