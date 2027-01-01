package com.midey.app.ui.actualizar

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.midey.app.BuildConfig
import com.midey.app.data.Download
import com.midey.app.data.Updates
import com.midey.app.ui.Panel
import java.io.File
import kotlinx.coroutines.launch

/** Avisa una sola vez de cada versión nueva; después queda en Configuración. También muestra la descarga. */
@Composable
fun UpdateNotice(updates: Updates) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by updates.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(updates) {
        scope.launch { updates.checkIfDue() }
        onPauseOrDispose {}
    }
    val update = state.available ?: return
    val download = state.download
    // Android no siempre sigue con la instalación al volver de dar el permiso: se pide aquí y se continúa.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val ready = updates.state.value.download as? Download.Ready
        if (ready != null && context.packageManager.canRequestPackageInstalls()) install(context, ready.apk)
        updates.closeDownload()
    }
    LaunchedEffect(download) {
        if (download !is Download.Ready) return@LaunchedEffect
        if (!context.packageManager.canRequestPackageInstalls()) {
            try {
                permission.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri()))
                return@LaunchedEffect
            } catch (_: ActivityNotFoundException) {
                // Sin esa pantalla, el permiso lo pide el instalador.
            }
        }
        install(context, download.apk)
        updates.closeDownload()
    }
    when (download) {
        is Download.Running -> AlertDialog(
            // Un toque fuera no debe cancelar la descarga.
            onDismissRequest = {},
            title = { Text("Descargando Midey ${update.version}") },
            text = {
                val bar = Modifier.fillMaxWidth()
                download.progress?.let { LinearProgressIndicator({ it }, bar) } ?: LinearProgressIndicator(bar)
            },
            confirmButton = { TextButton(updates::closeDownload) { Text("Cancelar") } },
        )
        Download.Failed -> AlertDialog(
            onDismissRequest = updates::closeDownload,
            title = { Text("No se pudo descargar") },
            text = { Text("Revisa el internet y el espacio libre, e inténtalo de nuevo.") },
            confirmButton = { TextButton({ updates.download(update) }) { Text("Reintentar") } },
            dismissButton = { TextButton(updates::closeDownload) { Text("Cerrar") } },
        )
        is Download.Ready -> Unit
        null -> if (update.version != state.postponed) {
            AlertDialog(
                onDismissRequest = { updates.postpone(update.version) },
                title = { Text("Hay una versión nueva") },
                text = {
                    Text(
                        "Midey ${update.version} está lista. Android te pedirá confirmar la instalación, y la primera vez " +
                            "también permitir que Midey instale apps. Tus registros se conservan.",
                    )
                },
                confirmButton = {
                    TextButton({
                        updates.postpone(update.version)
                        updates.download(update)
                    }) { Text("Actualizar") }
                },
                dismissButton = { TextButton({ updates.postpone(update.version) }) { Text("Después") } },
            )
        }
    }
}

@Composable
fun UpdatePanel(updates: Updates) {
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
                    update != null -> "Ya puedes actualizar a la ${update.version}."
                    state.succeeded == false -> "No se pudo buscar actualizaciones. Revisa el internet."
                    state.succeeded == true -> "Tienes la última versión."
                    else -> "Midey avisa cuando hay una versión nueva."
                },
                Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(
                { if (update != null) updates.download(update) else scope.launch { updates.check() } },
                enabled = !state.checking,
                contentPadding = PaddingValues(0.dp),
            ) { Text(if (update != null) "Actualizar" else "Buscar actualizaciones") }
        }
    }
}

/** Abre el instalador de Android, que pide confirmar y comprueba la firma. */
private fun install(context: Context, apk: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.archivos", apk)
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, "application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "Este teléfono no permite instalar la actualización.", Toast.LENGTH_LONG).show()
    }
}
