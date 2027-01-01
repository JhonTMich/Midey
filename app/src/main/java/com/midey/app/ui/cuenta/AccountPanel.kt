package com.midey.app.ui.cuenta

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.midey.app.data.CloudAccount
import com.midey.app.data.CloudState
import com.midey.app.ui.Panel
import kotlinx.coroutines.launch

private const val MIN_PASSWORD = 8

@Composable
fun AccountPanel(account: CloudAccount, state: CloudState) {
    var leaving by rememberSaveable { mutableStateOf(false) }
    var changingPassword by rememberSaveable { mutableStateOf(false) }
    Panel {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)) {
            Text(state.user ?: "Sin cuenta", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            Text(
                when {
                    state.user == null -> "Tus registros están solo en este teléfono. Si lo pierdes o quitas la app, se borran."
                    state.pending == 0 && state.connected -> "Todo está guardado en la nube."
                    state.pending == 0 -> "Sin conexión. No hay cambios por subir."
                    state.connected -> "Guardando en la nube…"
                    state.pending == 1 -> "Sin conexión. 1 cambio por subir."
                    else -> "Sin conexión. ${state.pending} cambios por subir."
                },
                Modifier.padding(top = 4.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                val flat = PaddingValues(0.dp)
                if (state.user == null) {
                    TextButton({ account.setSkipped(false) }, contentPadding = flat) { Text("Iniciar sesión") }
                } else {
                    TextButton({ changingPassword = true }, contentPadding = flat) { Text("Cambiar contraseña") }
                    TextButton({ leaving = true }, contentPadding = flat) { Text("Cerrar sesión") }
                }
            }
        }
    }
    if (leaving) SignOutDialog(account) { leaving = false }
    if (changingPassword) PasswordDialog(account) { changingPassword = false }
}

@Composable
private fun SignOutDialog(account: CloudAccount, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("¿Cerrar sesión?") },
        text = {
            Text(
                error ?: "Tus registros se quitan de este teléfono y siguen guardados en tu cuenta.",
                color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            TextButton(
                {
                    busy = true
                    scope.launch {
                        error = account.signOut()
                        busy = false
                    }
                },
                enabled = !busy,
            ) { Text("Cerrar sesión") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun PasswordDialog(account: CloudAccount, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var currentError by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cambiar contraseña") },
        text = {
            Column {
                PasswordField("Contraseña actual", current, { current = it; currentError = null }, currentError)
                PasswordField(
                    "Contraseña nueva", new, { new = it }, null, ImeAction.Done,
                    isNew = true, hint = "Al menos $MIN_PASSWORD caracteres.",
                )
            }
        },
        confirmButton = {
            TextButton(
                {
                    busy = true
                    scope.launch {
                        val error = account.changePassword(current, new)
                        busy = false
                        if (error == null) onDismiss() else currentError = error
                    }
                },
                enabled = !busy && current.isNotEmpty() && new.length >= MIN_PASSWORD,
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}
