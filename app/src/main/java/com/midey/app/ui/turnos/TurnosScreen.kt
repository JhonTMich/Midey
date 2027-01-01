package com.midey.app.ui.turnos

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.midey.app.data.Shift
import com.midey.app.domain.MINUTES_PER_DAY
import com.midey.app.domain.ShiftTime
import com.midey.app.ui.LocalIs24Hour
import com.midey.app.ui.Panel
import com.midey.app.ui.ScreenTitle
import com.midey.app.ui.ShiftBlock
import com.midey.app.ui.contentWidth
import com.midey.app.ui.durationLabel
import com.midey.app.ui.label
import com.midey.app.ui.theme.MideyColors
import com.midey.app.ui.timeLabel

@Composable
fun TurnosScreen(shifts: List<Shift>, viewModel: TurnosViewModel) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.contentWidth().fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 96.dp),
        ) {
            ScreenTitle("Turnos")
            Text(
                "Un turno cuenta para el día en que empieza, aunque termine al día siguiente.",
                Modifier.padding(bottom = 16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
            if (shifts.isEmpty()) {
                Panel {
                    Text(
                        "Crea tu primer turno con su hora de inicio y de fin. Después lo eliges en Registro al anotar tu día.",
                        Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                shifts.forEach { shift -> Panel { ShiftRow(shift) { viewModel.edit(shift) } } }
            }
        }
    }
}

@Composable
fun NewShiftButton(viewModel: TurnosViewModel) {
    val colorCount = MideyColors.shifts.size
    ExtendedFloatingActionButton(
        text = { Text("Nuevo turno") },
        // El componente oculta su texto a los lectores de pantalla: el nombre lo da el icono.
        icon = { Icon(Icons.Rounded.Add, "Nuevo turno") },
        onClick = { viewModel.create(colorCount) },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    )
}

@Composable
private fun ShiftRow(shift: Shift, onClick: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Editar", onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            ShiftBlock(shift.name, shift.colorIndex, size = 48.dp)
            Column(Modifier.weight(1f)) {
                Text(shift.name, style = MaterialTheme.typography.titleMedium)
                Text(shift.time.label(LocalIs24Hour.current), color = muted, style = MaterialTheme.typography.bodyMedium)
                Text(durationText(shift.time), color = muted, style = MaterialTheme.typography.bodyMedium)
            }
            Icon(Icons.Rounded.Edit, null, Modifier.size(20.dp), tint = muted)
        }
        DayBar(shift.time, MideyColors.shift(shift.colorIndex).fill)
    }
}

/** El turno sobre las 24 horas del día. Si cruza la medianoche, sale por la derecha y entra por la izquierda. */
@Composable
private fun DayBar(time: ShiftTime, color: Color) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val is24Hour = LocalIs24Hour.current
    Column(Modifier.fillMaxWidth().clearAndSetSemantics {}, Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape)) {
            drawRect(track)
            fun segment(from: Int, to: Int) = drawRect(
                color,
                Offset(size.width * from / MINUTES_PER_DAY, 0f),
                Size(size.width * (to - from) / MINUTES_PER_DAY, size.height),
            )
            if (time.crossesMidnight) {
                segment(time.startMinute, MINUTES_PER_DAY)
                segment(0, time.endMinute)
            } else {
                segment(time.startMinute, time.endMinute)
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            listOf(0, MINUTES_PER_DAY / 2, 0).forEach {
                Text(
                    timeLabel(it, is24Hour),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

private fun durationText(time: ShiftTime): String =
    durationLabel(time.durationMinutes) + if (time.crossesMidnight) ", termina al día siguiente" else ""

private enum class Picking { Start, End }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShiftSheet(draft: ShiftDraft, viewModel: TurnosViewModel) {
    val colors = MaterialTheme.colorScheme
    var picking by rememberSaveable { mutableStateOf<Picking?>(null) }

    ModalBottomSheet(
        onDismissRequest = viewModel::closeDraft,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surfaceContainerLow,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
        ) {
            Text(
                if (draft.id == 0L) "Nuevo turno" else "Editar turno",
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            OutlinedTextField(
                value = draft.name,
                onValueChange = { text ->
                    viewModel.updateDraft { it.copy(name = text.take(MAX_SHIFT_NAME), nameError = null) }
                },
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                label = { Text("Nombre") },
                placeholder = { Text("Tarde") },
                isError = draft.nameError != null,
                supportingText = draft.nameError?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
            )
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), Arrangement.spacedBy(12.dp)) {
                TimeField("Empieza", draft.startMinute, Modifier.weight(1f)) { picking = Picking.Start }
                TimeField("Termina", draft.endMinute, Modifier.weight(1f)) { picking = Picking.End }
            }
            Text(
                "Dura ${durationText(draft.time)}",
                Modifier.padding(top = 8.dp),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "Color",
                Modifier.padding(top = 20.dp, bottom = 8.dp).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 4) {
                MideyColors.shifts.forEachIndexed { index, color ->
                    val selected = index == draft.colorIndex
                    Box(
                        Modifier.weight(1f).height(48.dp).clip(MaterialTheme.shapes.small)
                            .selectable(selected, role = Role.RadioButton) {
                                viewModel.updateDraft { it.copy(colorIndex = index) }
                            }
                            .semantics { contentDescription = color.name },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.fillMaxWidth().height(38.dp).background(color.fill, MaterialTheme.shapes.small),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) Icon(Icons.Rounded.Check, null, tint = color.content)
                        }
                    }
                }
            }
            if (draft.id != 0L) {
                Text(
                    "Los días ya registrados conservan el horario que tenían.",
                    Modifier.padding(top = 12.dp),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Button(viewModel::save, Modifier.fillMaxWidth().padding(top = 20.dp).heightIn(min = 52.dp)) {
                Text(if (draft.id == 0L) "Crear turno" else "Guardar cambios")
            }
            if (draft.id != 0L) {
                TextButton(
                    { viewModel.delete(draft.id) },
                    Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 48.dp),
                ) { Text("Eliminar turno", color = colors.error) }
            }
        }
    }

    picking?.let { which ->
        TimeDialog(
            title = if (which == Picking.Start) "¿A qué hora empieza?" else "¿A qué hora termina?",
            minute = if (which == Picking.Start) draft.startMinute else draft.endMinute,
            onDismiss = { picking = null },
            onConfirm = { minute ->
                viewModel.updateDraft {
                    if (which == Picking.Start) it.copy(startMinute = minute) else it.copy(endMinute = minute)
                }
                picking = null
            },
        )
    }
}

@Composable
private fun TimeField(label: String, minute: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            Text(timeLabel(minute, LocalIs24Hour.current), style = MaterialTheme.typography.titleLarge)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(title: String, minute: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val state = rememberTimePickerState(minute / 60, minute % 60, LocalIs24Hour.current)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                TimePicker(state)
            }
        },
        confirmButton = { TextButton({ onConfirm(state.hour * 60 + state.minute) }) { Text("Aceptar") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancelar") } },
    )
}
