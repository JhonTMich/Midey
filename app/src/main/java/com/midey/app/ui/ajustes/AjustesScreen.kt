package com.midey.app.ui.ajustes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.midey.app.data.Currencies
import com.midey.app.data.SettingsStore
import com.midey.app.ui.Panel
import com.midey.app.ui.ScreenTitle
import com.midey.app.ui.SectionTitle
import com.midey.app.ui.contentWidth
import com.midey.app.ui.registro.SwitchRow

@Composable
fun AjustesScreen(store: SettingsStore, dark: Boolean, currency: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.contentWidth().fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            ScreenTitle("Configuración")
            Panel {
                SwitchRow("Modo oscuro", dark, Modifier.padding(horizontal = 16.dp), store::setDarkTheme)
            }
            SectionTitle("Moneda")
            Panel(Modifier.selectableGroup()) {
                Currencies.forEach { option ->
                    val selected = option.symbol == currency
                    Row(
                        Modifier.fillMaxWidth()
                            .selectable(selected, role = Role.RadioButton) { store.setCurrency(option.symbol) }
                            .heightIn(min = 52.dp).padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(option.symbol, Modifier.widthIn(min = 48.dp), style = MaterialTheme.typography.titleMedium)
                        Text(option.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        RadioButton(selected, onClick = null)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
