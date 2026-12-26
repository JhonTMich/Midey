package com.midey.app.ui.registro

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.midey.app.data.EntryWithShift
import com.midey.app.domain.Money
import com.midey.app.ui.LocalCurrency
import com.midey.app.ui.initial
import com.midey.app.ui.longLabel
import com.midey.app.ui.theme.MideyColors
import java.time.LocalDate

private val Weekdays = listOf("L", "M", "M", "J", "V", "S", "D")

/** El cuadro de turnos del mes: un bloque de color por turno y la caja debajo. */
@Composable
fun RosterCalendar(state: RegistroState, onSelect: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    val month = state.focus.month
    val offset = month.atDay(1).dayOfWeek.value - 1
    val weeks = (offset + month.lengthOfMonth() + 6) / 7
    val pending = state.summary.pendingDays.toHashSet()

    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
            Weekdays.forEach {
                Text(
                    it,
                    Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
        repeat(weeks) { week ->
            Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                repeat(7) { column ->
                    val number = week * 7 + column - offset + 1
                    if (number in 1..month.lengthOfMonth()) {
                        val day = month.atDay(number)
                        DayCell(
                            day = day,
                            entries = state.byDay[day].orEmpty(),
                            today = state.focus.today,
                            selected = day == state.focus.day,
                            pending = day in pending,
                            onClick = { onSelect(day) },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        Legend(
            special = state.byDay.values.any { day -> day.any { it.entry.isExtra || it.entry.isHoliday } },
            dayOff = state.summary.daysOff > 0,
            pending = pending.isNotEmpty(),
        )
    }
}

/** Solo explica las marcas que aparecen este mes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend(special: Boolean, dayOff: Boolean, pending: Boolean) {
    if (!special && !dayOff && !pending) return
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp).clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (special) LegendItem("Extra o feriado") { Box(Modifier.size(6.dp).background(muted, CircleShape)) }
        if (dayOff) LegendItem("No trabajado") { Box(Modifier.size(10.dp, 2.dp).background(muted, CircleShape)) }
        if (pending) LegendItem("Sin registrar") {
            Box(Modifier.size(12.dp).border(1.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(3.dp)))
        }
    }
}

@Composable
private fun LegendItem(text: String, mark: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        mark()
        Text(
            text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun DayCell(
    day: LocalDate,
    entries: List<EntryWithShift>,
    today: LocalDate,
    selected: Boolean,
    pending: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val isToday = day == today
    val cash = entries.sumOf { it.entry.cashCents }
    // Con doble turno, un faltante no puede quedar tapado por el excedente del otro.
    val shortage = entries.sumOf { minOf(it.entry.cashCents, 0L) }
    val shownCash = if (shortage < 0) shortage else cash
    val description = dayDescription(day, entries, isToday, pending, LocalCurrency.current)

    Column(
        modifier
            .clip(MaterialTheme.shapes.small)
            .background(if (selected) colors.secondaryContainer else Color.Transparent)
            .selectable(selected = selected, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .heightIn(min = 64.dp)
            .padding(horizontal = 3.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.fillMaxWidth().clearAndSetSemantics {},
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .defaultMinSize(minWidth = 20.dp, minHeight = 18.dp)
                    .background(if (isToday) colors.primary else Color.Transparent, CircleShape)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "${day.dayOfMonth}",
                    color = when {
                        isToday -> colors.onPrimary
                        selected -> colors.onSecondaryContainer
                        day > today -> colors.onSurfaceVariant
                        else -> colors.onSurface
                    },
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                when {
                    entries.any { it.entry.worked } -> entries.forEach {
                        ShiftMark(it, narrow = entries.size > 1, Modifier.weight(1f))
                    }
                    entries.isNotEmpty() -> DayOffMark(Modifier.weight(1f))
                    pending -> PendingMark(Modifier.weight(1f))
                    else -> EmptySlot(Modifier.weight(1f))
                }
            }
            if (shownCash != 0L) {
                Text(
                    (if (shownCash < 0) "−" else "+") + Money.compact(shownCash),
                    color = if (shownCash < 0) colors.error else colors.tertiary,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun ShiftMark(entry: EntryWithShift, narrow: Boolean, modifier: Modifier = Modifier) {
    val special = entry.entry.isExtra || entry.entry.isHoliday
    val color = MideyColors.shift(entry.colorIndex)
    Box(
        modifier.heightIn(min = 22.dp).background(color.fill, MaterialTheme.shapes.extraSmall),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initial(entry.name),
            // En un bloque estrecho la letra cede el sitio al punto.
            Modifier.padding(end = if (narrow && special) 6.dp else 0.dp),
            color = color.content,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
        if (special) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(if (narrow) 3.dp else 4.dp).size(if (narrow) 4.dp else 5.dp).background(color.content, CircleShape),
            )
        }
    }
}

@Composable
private fun EmptySlot(modifier: Modifier = Modifier) {
    Box(
        modifier.heightIn(min = 22.dp).background(
            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
            MaterialTheme.shapes.extraSmall,
        ),
    )
}

@Composable
private fun DayOffMark(modifier: Modifier = Modifier) {
    Box(
        modifier.heightIn(min = 22.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.shapes.extraSmall),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(width = 10.dp, height = 2.dp)
                .background(MaterialTheme.colorScheme.onSurfaceVariant, CircleShape),
        )
    }
}

@Composable
private fun PendingMark(modifier: Modifier = Modifier) {
    Box(modifier.heightIn(min = 22.dp).border(1.5.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.extraSmall))
}

private fun dayDescription(
    day: LocalDate,
    entries: List<EntryWithShift>,
    isToday: Boolean,
    pending: Boolean,
    currency: String,
): String = buildList {
    if (isToday) add("Hoy")
    add(day.longLabel())
    when {
        entries.any { it.entry.worked } -> entries.forEach {
            add("turno ${it.name}")
            if (it.entry.isExtra) add("extra")
            if (it.entry.isHoliday) add("feriado")
            if (it.entry.cashCents < 0) add("faltante ${Money.format(it.entry.cashCents, currency)}")
            if (it.entry.cashCents > 0) add("excedente ${Money.format(it.entry.cashCents, currency)}")
        }
        entries.isNotEmpty() -> add("no trabajado")
        pending -> add("sin registrar")
    }
}.joinToString(", ")
