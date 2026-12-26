package com.midey.app.ui.registro

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.midey.app.data.EntryWithShift
import com.midey.app.data.Shift
import com.midey.app.domain.Money
import com.midey.app.ui.LocalCurrency
import com.midey.app.ui.LocalIs24Hour
import com.midey.app.ui.MonthHeader
import com.midey.app.ui.Panel
import com.midey.app.ui.ShiftBlock
import com.midey.app.ui.Tag
import com.midey.app.ui.capitalized
import com.midey.app.ui.contentWidth
import com.midey.app.ui.count
import com.midey.app.ui.label
import com.midey.app.ui.longLabel
import com.midey.app.ui.weekday

@Composable
fun RegistroScreen(
    state: RegistroState,
    viewModel: RegistroViewModel,
    onOpenSummary: () -> Unit,
    onCreateShift: () -> Unit,
) {
    val calendar: @Composable () -> Unit = {
        MonthHeader(state.focus.month, viewModel::changeMonth)
        CashLine(state, onOpenSummary)
        Spacer(Modifier.height(12.dp))
        RosterCalendar(state, viewModel::select)
    }
    val day: @Composable () -> Unit = {
        DayPanel(state, viewModel, onCreateShift)
        PendingHint(state, viewModel)
    }

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        if (maxWidth >= 720.dp) {
            Row(Modifier.fillMaxSize().padding(horizontal = 24.dp), Arrangement.spacedBy(24.dp)) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) { calendar() }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 24.dp)) { day() }
            }
        } else {
            Column(
                Modifier.contentWidth().fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                calendar()
                Spacer(Modifier.height(16.dp))
                day()
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** La cuenta del mes, siempre a la vista. Abre el resumen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CashLine(state: RegistroState, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val currency = LocalCurrency.current
    val shortage = state.summary.shortageCents
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = if (shortage > 0) colors.errorContainer else colors.surfaceContainerLow,
        contentColor = if (shortage > 0) colors.onErrorContainer else colors.onSurface,
    ) {
        FlowRow(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "Faltante ${Money.format(shortage, currency)}",
                Modifier.padding(end = 16.dp),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                "Excedente ${Money.format(state.summary.surplusCents, currency)}",
                Modifier.align(Alignment.CenterVertically),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun DayPanel(state: RegistroState, viewModel: RegistroViewModel, onCreateShift: () -> Unit) {
    val (_, day, today) = state.focus
    val entries = state.dayEntries
    val relative = when (day) {
        today -> "Hoy, "
        today.minusDays(1) -> "Ayer, "
        else -> ""
    }
    Panel {
        Text(
            (relative + day.longLabel()).capitalized(),
            Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        when {
            day > today -> Hint("Podrás registrar este día cuando llegue.")
            entries.any { it.entry.worked } -> {
                Spacer(Modifier.height(4.dp))
                entries.forEach { entry -> EntryRow(entry) { viewModel.editEntry(entry) } }
                AddAnotherShift(state, viewModel::startEntry)
            }
            entries.isNotEmpty() -> DayOffRow { viewModel.delete(entries.first().entry) }
            else -> {
                Hint(if (day == today) "¿Qué turno te toca hoy?" else "¿Qué turno trabajaste?")
                val shifts = state.availableShifts()
                shifts.forEach { ShiftOption(it) { viewModel.startEntry(it) } }
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                    Arrangement.spacedBy(8.dp),
                ) {
                    if (shifts.isEmpty()) {
                        Button(onCreateShift, Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Crear turno") }
                    }
                    OutlinedButton(viewModel::markDayOff, Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text("No trabajé")
                    }
                }
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
private fun ShiftOption(shift: Shift, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Registrar", onClick = onClick)
            .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShiftBlock(shift.name, shift.colorIndex)
        Column(Modifier.weight(1f)) {
            Text(shift.name, style = MaterialTheme.typography.titleMedium)
            Text(
                shift.time.label(LocalIs24Hour.current),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryRow(entry: EntryWithShift, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val currency = LocalCurrency.current
    val cents = entry.entry.cashCents
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Editar", onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShiftBlock(entry.name, entry.colorIndex, size = 48.dp)
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(entry.name, style = MaterialTheme.typography.titleMedium)
                if (entry.entry.isExtra) Tag("Extra")
                if (entry.entry.isHoliday) Tag("Feriado")
            }
            Text(
                entry.entry.time.label(LocalIs24Hour.current),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                when {
                    cents < 0 -> "Faltante ${Money.format(cents, currency)}"
                    cents > 0 -> "Excedente ${Money.format(cents, currency)}"
                    else -> "La caja cuadró"
                },
                color = when {
                    cents < 0 -> colors.error
                    cents > 0 -> colors.tertiary
                    else -> colors.onSurfaceVariant
                },
                style = MaterialTheme.typography.titleSmall,
            )
        }
        Icon(Icons.Rounded.Edit, null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
    }
}

/** El doble turno es raro: queda disponible, pero plegado. */
@Composable
private fun AddAnotherShift(state: RegistroState, onPick: (Shift) -> Unit) {
    val available = state.availableShifts()
    if (available.isEmpty()) {
        Spacer(Modifier.height(4.dp))
        return
    }
    var open by rememberSaveable(state.focus.day.toEpochDay(), state.dayEntries.size) { mutableStateOf(false) }
    if (open) {
        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(4.dp))
        available.forEach { ShiftOption(it) { onPick(it) } }
        Spacer(Modifier.height(8.dp))
    } else {
        TextButton({ open = true }, Modifier.padding(start = 4.dp, bottom = 4.dp)) { Text("Añadir otro turno") }
    }
}

@Composable
private fun DayOffRow(onRemove: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "No trabajaste",
            Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
        IconButton(onRemove) { Icon(Icons.Rounded.Close, "Quitar día no trabajado") }
    }
}

/** Para quien se pone al día: lleva al primer día sin registrar. */
@Composable
private fun PendingHint(state: RegistroState, viewModel: RegistroViewModel) {
    val pending = state.summary.pendingDays.filter { it != state.focus.day }
    if (pending.isEmpty()) return
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp, start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            count(pending.size, "día sin registrar", "días sin registrar"),
            Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        TextButton({ viewModel.select(pending.first()) }) {
            Text("Ir al ${pending.first().weekday()} ${pending.first().dayOfMonth}")
        }
    }
}
