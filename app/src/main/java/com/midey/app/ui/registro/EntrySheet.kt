package com.midey.app.ui.registro

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.midey.app.ui.LocalCurrency
import com.midey.app.ui.LocalIs24Hour
import com.midey.app.ui.ShiftBlock
import com.midey.app.ui.capitalized
import com.midey.app.ui.label
import com.midey.app.ui.longLabel
import com.midey.app.ui.weekday
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val KEYBOARD_MILLIS = 500L
private const val KEYBOARD_REST_MILLIS = 200L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntrySheet(draft: EntryDraft, viewModel: RegistroViewModel) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // En horizontal, con el teclado abierto, un botón fijo no dejaría sitio al formulario.
    val fixedButton = LocalConfiguration.current.screenHeightDp >= 480
    ModalBottomSheet(
        onDismissRequest = viewModel::closeDraft,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
    ) {
        // La hoja es otra ventana: su teclado solo se cierra desde dentro.
        val keyboard = LocalSoftwareKeyboardController.current
        val density = LocalDensity.current
        val ime = WindowInsets.ime
        var closing by remember { mutableStateOf(false) }
        /** Baja la hoja y el teclado a la vez. */
        fun close() {
            closing = true
            val typing = ime.getBottom(density) > 0
            keyboard?.hide()
            scope.launch {
                sheetState.hide()
                // Si la ventana se quita antes de que el teclado acabe de irse, este reaparece un instante.
                if (typing) {
                    withTimeoutOrNull(KEYBOARD_MILLIS) { snapshotFlow { ime.getBottom(density) }.first { it == 0 } }
                    delay(KEYBOARD_REST_MILLIS)
                }
            }.invokeOnCompletion { viewModel.closeDraft() }
        }
        val saveButton: @Composable () -> Unit = {
            Button(
                // Si falta un monto, la hoja sigue abierta y lo señala. Mientras se cierra no se guarda otra vez.
                { if (!closing && viewModel.saveDraft()) close() },
                Modifier.fillMaxWidth().padding(vertical = 12.dp).heightIn(min = 52.dp),
            ) { Text(if (draft.original == null) "Guardar turno" else "Guardar cambios") }
        }
        // Ocupa todo el alto desde el principio: así ni los montos ni el teclado mueven la hoja.
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                EntryForm(draft, viewModel)
                if (!fixedButton) saveButton()
                draft.original?.let { original ->
                    DeleteButton(draft.date.longLabel()) {
                        if (!closing) {
                            viewModel.delete(original)
                            close()
                        }
                    }
                }
            }
            if (fixedButton) saveButton()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryForm(draft: EntryDraft, viewModel: RegistroViewModel) {
    val colors = MaterialTheme.colorScheme
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ShiftBlock(draft.shift.name, draft.shift.colorIndex, size = 48.dp)
            Column {
                Text(
                    draft.date.longLabel().capitalized(),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    "${draft.shift.name}, ${draft.time.label(LocalIs24Hour.current)}",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (draft.time.crossesMidnight) {
            Text(
                "Termina el ${draft.date.plusDays(1).weekday()}, pero cuenta para el ${draft.date.weekday()}.",
                Modifier.padding(top = 12.dp),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (draft.options.size > 1) {
            FlowRow(Modifier.padding(top = 12.dp), Arrangement.spacedBy(8.dp)) {
                draft.options.forEach { shift ->
                    FilterChip(
                        selected = shift.id == draft.shift.id,
                        onClick = { viewModel.updateDraft { it.copy(shift = shift) } },
                        label = { Text(shift.name) },
                    )
                }
            }
        }

        Text(
            "Cierre de caja",
            Modifier.padding(top = 20.dp, bottom = 12.dp).semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        BoxFields("Efectivo", draft.cash) { change -> viewModel.updateDraft { it.copy(cash = change(it.cash)) } }
        Spacer(Modifier.height(16.dp))
        BoxFields("Tarjeta", draft.card) { change -> viewModel.updateDraft { it.copy(card = change(it.card)) } }

        Column(Modifier.padding(top = 12.dp)) {
            SwitchRow("Turno extra", draft.isExtra) { on -> viewModel.updateDraft { it.copy(isExtra = on) } }
            SwitchRow("Feriado", draft.isHoliday) { on -> viewModel.updateDraft { it.copy(isHoliday = on) } }
        }
    }
}

/** Pide confirmar antes de eliminar. */
@Composable
private fun DeleteButton(day: String, onDelete: () -> Unit) {
    val error = MaterialTheme.colorScheme.error
    var confirming by rememberSaveable { mutableStateOf(false) }
    TextButton(
        { confirming = true },
        Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 48.dp),
    ) { Text("Eliminar registro", color = error) }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text("¿Eliminar este registro?") },
            text = { Text("Se borrarán el turno y el cierre de caja del $day.") },
            confirmButton = {
                TextButton({
                    confirming = false
                    onDelete()
                }) { Text("Eliminar", color = error) }
            },
            dismissButton = { TextButton({ confirming = false }) { Text("Cancelar") } },
        )
    }
}

/** Cierre de una de las dos cajas. El monto solo se pide si no cuadró. */
@Composable
private fun BoxFields(name: String, box: BoxDraft, onChange: ((BoxDraft) -> BoxDraft) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column {
        Text(name, Modifier.padding(bottom = 6.dp), color = colors.onSurfaceVariant, style = MaterialTheme.typography.titleSmall)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            CashResult.entries.forEachIndexed { index, result ->
                SegmentedButton(
                    selected = box.result == result,
                    onClick = { onChange { it.copy(result = result, error = false) } },
                    shape = SegmentedButtonDefaults.itemShape(index, CashResult.entries.size),
                    modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "$name: ${result.label}" },
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = colors.primary,
                        activeContentColor = colors.onPrimary,
                    ),
                    icon = {},
                    label = { Text(result.label, Modifier.clearAndSetSemantics {}, maxLines = 1) },
                )
            }
        }
        AnimatedVisibility(box.result != CashResult.Even) {
            val focus = remember { FocusRequester() }
            val view = remember { BringIntoViewRequester() }
            LaunchedEffect(Unit) { if (box.amount.isEmpty()) focus.requestFocus() }
            LaunchedEffect(box.error) {
                if (!box.error) return@LaunchedEffect
                // Un fotograma después, el campo ya mide lo que ocupa con la explicación.
                withFrameNanos {}
                view.bringIntoView()
            }
            val where = name.lowercase()
            OutlinedTextField(
                value = box.amount,
                onValueChange = { text -> onChange { it.copy(amount = text, error = false) } },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).bringIntoViewRequester(view).focusRequester(focus),
                label = { Text(if (box.result == CashResult.Over) "¿Cuánto sobró en $where?" else "¿Cuánto faltó en $where?") },
                prefix = { Text("${LocalCurrency.current} ") },
                placeholder = { Text("0.00") },
                textStyle = MaterialTheme.typography.titleLarge,
                isError = box.error,
                supportingText = if (box.error) {
                    { Text("Escribe un monto mayor que 0, por ejemplo 12.50.") }
                } else null,
                // Cierra el teclado sin guardar: puede faltar la otra caja.
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
            )
        }
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    Row(
        modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked, onCheckedChange = null)
    }
}
