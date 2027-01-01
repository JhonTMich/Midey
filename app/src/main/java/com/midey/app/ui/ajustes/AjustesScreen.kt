package com.midey.app.ui.ajustes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.midey.app.data.Currencies
import com.midey.app.data.Settings
import com.midey.app.data.SettingsStore
import com.midey.app.ui.Panel
import com.midey.app.ui.ScreenTitle
import com.midey.app.ui.contentWidth

private val Themes = listOf<Pair<Boolean?, String>>(false to "Claro", true to "Oscuro", null to "Sistema")

@Composable
fun AjustesScreen(store: SettingsStore, settings: Settings) {
    val colors = MaterialTheme.colorScheme
    var pickingCurrency by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.contentWidth().fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            ScreenTitle("Configuración")
            Panel {
                Column(Modifier.padding(16.dp)) {
                    Text("Tema", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        Themes.forEachIndexed { index, (dark, label) ->
                            SegmentedButton(
                                selected = settings.darkTheme == dark,
                                onClick = { store.setDarkTheme(dark) },
                                shape = SegmentedButtonDefaults.itemShape(index, Themes.size),
                                modifier = Modifier.heightIn(min = 48.dp),
                                colors = SegmentedButtonDefaults.colors(
                                    activeContainerColor = colors.primary,
                                    activeContentColor = colors.onPrimary,
                                ),
                                icon = {},
                                label = { Text(label, maxLines = 1) },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Panel {
                Row(
                    Modifier.fillMaxWidth().clickable(onClickLabel = "Cambiar") { pickingCurrency = true }
                        .heightIn(min = 64.dp).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Moneda", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    val name = Currencies.find { it.symbol == settings.currency }?.label.orEmpty()
                    Text("$name (${settings.currency})", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = colors.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (pickingCurrency) {
        CurrencySheet(settings.currency, onDismiss = { pickingCurrency = false }) {
            store.setCurrency(it)
            pickingCurrency = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CurrencySheet(currency: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).selectableGroup().padding(bottom = 16.dp)) {
            Text(
                "Moneda",
                Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            Currencies.forEach { option ->
                val selected = option.symbol == currency
                Row(
                    Modifier.fillMaxWidth()
                        .selectable(selected, role = Role.RadioButton) { onPick(option.symbol) }
                        .heightIn(min = 56.dp).padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(option.symbol, Modifier.widthIn(min = 56.dp), style = MaterialTheme.typography.titleMedium)
                    Text(option.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    RadioButton(selected, onClick = null)
                }
            }
        }
    }
}
