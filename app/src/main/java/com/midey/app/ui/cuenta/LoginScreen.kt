package com.midey.app.ui.cuenta

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.midey.app.R
import com.midey.app.data.CloudAccount
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(account: CloudAccount) {
    var name by rememberSaveable { mutableStateOf("") }
    // La contraseña no se guarda en el estado de la pantalla, que el sistema escribe en disco.
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val submit = {
        if (!busy) {
            if (name.isBlank() || password.isEmpty()) {
                error = "Escribe tu usuario y tu contraseña."
            } else {
                busy = true
                error = null
                scope.launch {
                    error = account.signIn(name, password)
                    busy = false
                }
            }
        }
    }

    BackHandler { account.setSkipped(true) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.safeDrawingPadding(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.widthIn(max = 420.dp).verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(painterResource(R.drawable.ic_logo), null, Modifier.size(144.dp))
                Text("Entra a Midey", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Tus registros se guardan en tu cuenta y los recuperas en cualquier teléfono.",
                    Modifier.padding(top = 8.dp, bottom = 24.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                )
                OutlinedTextField(
                    name,
                    { name = it; error = null },
                    Modifier.fillMaxWidth().semantics { contentType = ContentType.Username },
                    label = { Text("Usuario") },
                    singleLine = true,
                    isError = error != null,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                    ),
                )
                Spacer(Modifier.height(12.dp))
                PasswordField("Contraseña", password, { password = it; error = null }, error, ImeAction.Go, onDone = submit)
                Spacer(Modifier.height(24.dp))
                Button(submit, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !busy) {
                    Text(if (busy) "Entrando…" else "Entrar")
                }
                TextButton({ account.setSkipped(true) }, Modifier.padding(top = 8.dp), enabled = !busy) {
                    Text("Seguir sin cuenta")
                }
            }
        }
    }
}

@Composable
internal fun PasswordField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    error: String?,
    imeAction: ImeAction = ImeAction.Next,
    isNew: Boolean = false,
    hint: String? = null,
    onDone: () -> Unit = {},
) {
    var visible by remember { mutableStateOf(false) }
    val note = error ?: hint
    OutlinedTextField(
        value,
        onChange,
        Modifier.fillMaxWidth().semantics { contentType = if (isNew) ContentType.NewPassword else ContentType.Password },
        label = { Text(label) },
        singleLine = true,
        isError = error != null,
        supportingText = note?.let { { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) } },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton({ visible = !visible }) {
                Icon(
                    if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    if (visible) "Ocultar contraseña" else "Mostrar contraseña",
                )
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
        keyboardActions = KeyboardActions(onGo = { onDone() }, onDone = { onDone() }),
    )
}
