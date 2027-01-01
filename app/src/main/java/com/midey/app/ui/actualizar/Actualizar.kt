package com.midey.app.ui.actualizar

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.midey.app.BuildConfig
import com.midey.app.data.Update
import com.midey.app.data.Updates
import com.midey.app.ui.Panel
import kotlinx.coroutines.launch

/** Avisa una sola vez de cada versión nueva; después queda en Configuración. */
@Composable
fun UpdateNotice(updates: Updates) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by updates.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(updates) {
        scope.launch { updates.checkIfDue() }
        onPauseOrDispose {}
    }
    val update = state.available?.takeIf { it.version != state.postponed } ?: return
    AlertDialog(
        onDismissRequest = { updates.postpone(update.version) },
        title = { Text("Hay una versión nueva") },
        text = { Text("Midey ${update.version} está lista. Al terminar la descarga, ábrela para instalarla. Tus registros se conservan.") },
        confirmButton = {
            TextButton({
                updates.postpone(update.version)
                download(context, update)
            }) { Text("Descargar") }
        },
        dismissButton = { TextButton({ updates.postpone(update.version) }) { Text("Después") } },
    )
}

@Composable
fun UpdatePanel(updates: Updates) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by updates.state.collectAsStateWithLifecycle()
    val update = state.available
    Panel {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)) {
            Text(
                "Versión ${BuildConfig.VERSION_NAME}",
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                when {
                    state.checking -> "Buscando actualizaciones…"
                    update != null -> "Ya puedes descargar la ${update.version}."
                    state.succeeded == false -> "No se pudo buscar actualizaciones. Revisa el internet."
                    state.succeeded == true -> "Tienes la última versión."
                    else -> "Midey avisa cuando hay una versión nueva."
                },
                Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(
                { if (update != null) download(context, update) else scope.launch { updates.check() } },
                enabled = !state.checking,
                contentPadding = PaddingValues(0.dp),
            ) { Text(if (update != null) "Descargar" else "Buscar actualizaciones") }
        }
    }
}

private fun download(context: Context, update: Update) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, update.url.toUri()))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No hay un navegador para descargarla.", Toast.LENGTH_LONG).show()
    }
}
