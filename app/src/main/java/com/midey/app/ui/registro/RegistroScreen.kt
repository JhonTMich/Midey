package com.midey.app.ui.registro

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import java.time.YearMonth
import kotlin.math.abs
import kotlinx.coroutines.launch

@Composable
fun RegistroScreen(
    state: RegistroState,
    viewModel: RegistroViewModel,
    onOpenSummary: () -> Unit,
    onCreateShift: () -> Unit,
) {
    val calendar: @Composable () -> Unit = {
        MonthHeader(state.focus.month, YearMonth.from(state.focus.today), viewModel::showMonth)
        Spacer(Modifier.height(12.dp))
        CashCards(state, onOpenSummary)
        Spacer(Modifier.height(16.dp))
        Panel {
            SwipeableCalendar(state, viewModel)
            PendingHint(state, viewModel)
        }
    }
    val day: @Composable () -> Unit = { DayPanel(state, viewModel, onCreateShift) }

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

/** Deslizar a los lados cambia de mes, igual que las flechas. */
@Composable
private fun SwipeableCalendar(state: RegistroState, viewModel: RegistroViewModel) {
    val scope = rememberCoroutineScope()
    val drag = remember { Animatable(0f) }
    val threshold = with(LocalDensity.current) { 56.dp.toPx() }
    val month by rememberUpdatedState(state.focus.month)
    AnimatedContent(
        targetState = state,
        modifier = Modifier
            .draggable(
                orientation = Orientation.Horizontal,
                state = rememberDraggableState { delta -> scope.launch { drag.snapTo(drag.value + delta) } },
                onDragStopped = { velocity ->
                    val distance = drag.value
                    if (abs(distance) > threshold || (abs(velocity) > 1_000f && distance * velocity > 0)) {
                        viewModel.showMonth(month.plusMonths(if (distance < 0) 1 else -1))
                    }
                    drag.animateTo(0f)
                },
            )
            .graphicsLayer { translationX = drag.value * 0.5f },
        transitionSpec = {
            val side = if (targetState.focus.month > initialState.focus.month) 1 else -1
            (slideInHorizontally(tween(260)) { side * it / 4 } + fadeIn(tween(200))) togetherWith
                (slideOutHorizontally(tween(200)) { -side * it / 4 } + fadeOut(tween(120)))
        },
        contentKey = { it.focus.month },
        label = "mes",
    ) { RosterCalendar(it, viewModel::select, Modifier.padding(start = 10.dp, end = 10.dp, top = 14.dp, bottom = 10.dp)) }
}

/** La cuenta del mes, siempre a la vista. Faltante y excedente van separados porque no se compensan. */
@Composable
private fun CashCards(state: RegistroState, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val (shortage, surplus) = state.summary.run { shortageCents to surplusCents }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(12.dp)) {
        CashCard(
            "Faltante", shortage, onClick,
            container = if (shortage > 0) colors.errorContainer else colors.surfaceContainerLow,
            content = if (shortage > 0) colors.onErrorContainer else colors.onSurface,
            modifier = Modifier.weight(1f),
        )
        CashCard(
            "Excedente", surplus, onClick,
            container = if (surplus > 0) colors.tertiaryContainer else colors.surfaceContainerLow,
            content = if (surplus > 0) colors.onTertiaryContainer else colors.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CashCard(
    label: String,
    cents: Long,
    onClick: () -> Unit,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxHeight().semantics { onClick("Ver el resumen", null) },
        shape = MaterialTheme.shapes.large,
        color = container,
        contentColor = content,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            val style = MaterialTheme.typography.titleLarge
            Text(
                Money.format(cents, LocalCurrency.current),
                // Solo debe encoger por ancho: el alto del panel viene justo y la reduciría de más.
                modifier = Modifier.wrapContentHeight(Alignment.Top, unbounded = true),
                style = style,
                autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = style.fontSize),
                maxLines = 1,
                softWrap = false,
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
                if (shifts.isEmpty()) {
                    Button(onCreateShift, Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 48.dp)) {
                        Text("Crear turno")
                    }
                }
                DayChoices(shifts, viewModel::startEntry, viewModel::markDayOff)
            }
        }
    }
}

/** Las respuestas posibles en una sola fila, para registrar sin desplazar la pantalla. */
@Composable
private fun DayChoices(shifts: List<Shift>, onPick: (Shift) -> Unit, onDayOff: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val is24Hour = LocalIs24Hour.current
    val choices: List<@Composable (Modifier) -> Unit> = shifts.map { shift ->
        @Composable { modifier: Modifier ->
            DayChoice(shift.name, shift.time.label(is24Hour), { onPick(shift) }, modifier) {
                ShiftBlock(shift.name, shift.colorIndex, size = 36.dp)
            }
        }
    } + @Composable { modifier: Modifier ->
        DayChoice("No trabajé", null, onDayOff, modifier) {
            Box(
                Modifier.size(36.dp).background(colors.surfaceContainerHighest, MaterialTheme.shapes.small),
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(12.dp, 2.dp).background(colors.onSurfaceVariant, CircleShape)) }
        }
    }
    val columns = minOf(choices.size, 3)
    Column(
        Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        choices.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) {
                row.forEach { it(Modifier.weight(1f).fillMaxHeight()) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun DayChoice(
    name: String,
    hours: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    mark: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.semantics {
            if (hours != null) stateDescription = hours
            onClick("Registrar", null)
        },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            mark()
            Text(
                name,
                Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 10.dp),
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
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // La misma marca que llevan esos días en el calendario.
        Box(
            Modifier.size(14.dp)
                .border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(3.dp)),
        )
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
