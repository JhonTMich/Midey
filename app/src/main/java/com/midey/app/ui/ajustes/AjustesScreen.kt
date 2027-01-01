package com.midey.app.ui.ajustes

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings as SystemSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.midey.app.Recordatorios
import com.midey.app.data.CloudAccount
import com.midey.app.data.CloudState
import com.midey.app.data.Currencies
import com.midey.app.data.Settings
import com.midey.app.data.SettingsStore
import com.midey.app.data.Updates
import com.midey.app.ui.Panel
import com.midey.app.ui.ScreenTitle
import com.midey.app.ui.actualizar.UpdatePanel
import com.midey.app.ui.contentWidth
import com.midey.app.ui.cuenta.AccountPanel
import com.midey.app.ui.registro.SwitchRow

private val Themes = listOf<Pair<Boolean?, String>>(false to "Claro", true to "Oscuro", null to "Sistema")

@Composable
fun AjustesScreen(
    store: SettingsStore,
    settings: Settings,
    account: CloudAccount?,
    cloud: CloudState?,
    updates: Updates,
) {
    val colors = MaterialTheme.colorScheme
    var pickingCurrency by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.contentWidth().fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            ScreenTitle("Configuración")
            if (account != null && cloud != null) {
                AccountPanel(account, cloud)
                Spacer(Modifier.height(16.dp))
            }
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
            Spacer(Modifier.height(16.dp))
            ReminderPanel(settings.reminder, store::setReminder)
            Spacer(Modifier.height(16.dp))
            UpdatePanel(updates)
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

@Composable
private fun ReminderPanel(enabled: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var allowed by remember { mutableStateOf(Recordatorios.canNotify(context)) }
    var denied by rememberSaveable { mutableStateOf(false) }
    // El permiso puede cambiar en los ajustes del teléfono mientras la app está abierta.
    LifecycleResumeEffect(Unit) {
        allowed = Recordatorios.canNotify(context)
        onPauseOrDispose {}
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = Recordatorios.canNotify(context)
        denied = !granted
        if (granted) onChange(true)
    }
    Panel {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            SwitchRow("Recordar la caja", enabled && allowed) { on ->
                when {
                    !on -> onChange(false)
                    allowed -> onChange(true)
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else -> denied = true
                }
            }
            Text(
                "Un aviso al terminar tu turno si falta anotar el cierre.",
                Modifier.padding(bottom = 8.dp),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (!allowed && (enabled || denied)) {
                Text(
                    "Las notificaciones de Midey están desactivadas en el teléfono.",
                    color = colors.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(
                    {
                        context.startActivity(
                            Intent(SystemSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(SystemSettings.EXTRA_APP_PACKAGE, context.packageName),
                        )
                    },
                    contentPadding = PaddingValues(0.dp),
                ) { Text("Activar notificaciones") }
            }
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
