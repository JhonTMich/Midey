package com.midey.app.ui.registro

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.midey.app.data.EntryWithShift
import com.midey.app.domain.Money
import com.midey.app.ui.LocalCurrency
import com.midey.app.ui.initial
import com.midey.app.ui.longLabel
import com.midey.app.ui.theme.MideyColors
import java.time.LocalDate

private val Weekdays = listOf("L", "M", "M", "J", "V", "S", "D")

/** El cuadro de turnos del mes: cada día es una casilla con el color de su turno y la caja debajo. */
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
            Row(Modifier.fillMaxWidth().padding(top = if (week == 0) 6.dp else 4.dp)) {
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
            extra = state.summary.extraShifts > 0,
            holiday = state.summary.holidayDays > 0,
            dayOff = state.summary.daysOff > 0,
        )
    }
}

/** Solo explica las marcas que aparecen este mes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend(extra: Boolean, holiday: Boolean, dayOff: Boolean) {
    if (!extra && !holiday && !dayOff) return
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 10.dp, start = 6.dp).clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (extra) LegendItem("Extra") { Icon(Icons.Rounded.Add, null, Modifier.size(14.dp), tint = muted) }
        if (holiday) LegendItem("Feriado") { Icon(Icons.Rounded.Star, null, Modifier.size(14.dp), tint = muted) }
        if (dayOff) LegendItem("No trabajado") { Box(Modifier.size(10.dp, 2.dp).background(muted, CircleShape)) }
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
            .clip(MaterialTheme.shapes.medium)
            .background(if (selected) colors.secondaryContainer else Color.Transparent)
            .selectable(selected = selected, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.clearAndSetSemantics {}, horizontalAlignment = Alignment.CenterHorizontally) {
            // Hoy lleva un anillo alrededor de su casilla.
            Box(
                if (isToday) Modifier.border(2.dp, colors.primary, MaterialTheme.shapes.small).padding(4.dp) else Modifier,
            ) {
                val height = if (isToday) 30.dp else 38.dp
                DayBlock(day, entries, pending, future = day > today, Modifier.fillMaxWidth().heightIn(min = height))
            }
            Box(Modifier.heightIn(min = 14.dp), contentAlignment = Alignment.Center) {
                if (shownCash != 0L) {
                    val style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    // Un importe cortado se leería como otro: con letra grande se reduce hasta caber.
                    Text(
                        (if (shownCash < 0) "−" else "+") + Money.compact(shownCash),
                        color = if (shownCash < 0) colors.error else colors.tertiary,
                        style = style,
                        autoSize = TextAutoSize.StepBased(6.sp, style.fontSize, 0.5.sp),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

/** La casilla del día: el número y, debajo, la inicial del turno, para no depender solo del color. */
@Composable
private fun DayBlock(
    day: LocalDate,
    entries: List<EntryWithShift>,
    pending: Boolean,
    future: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val worked = entries.filter { it.entry.worked }
    val shape = MaterialTheme.shapes.extraSmall
    val content = when {
        worked.size == 1 -> MideyColors.shift(worked.first().colorIndex).content
        entries.isNotEmpty() && worked.isEmpty() || future -> colors.onSurfaceVariant
        else -> colors.onSurface
    }
    Box(
        modifier.clip(shape).then(
            when {
                worked.isNotEmpty() -> Modifier
                entries.isNotEmpty() -> Modifier.background(colors.surfaceContainerHighest)
                pending -> Modifier.border(1.5.dp, colors.outline, shape)
                else -> Modifier
            },
        ),
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.matchParentSize()) {
            worked.forEach {
                Box(Modifier.weight(1f).fillMaxHeight().background(MideyColors.shift(it.colorIndex).fill))
            }
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "${day.dayOfMonth}",
                // Con dos turnos el número queda entre dos colores y necesita su propio fondo.
                if (worked.size > 1) {
                    Modifier.background(colors.surfaceContainerLow, CircleShape).padding(horizontal = 3.dp)
                } else Modifier,
                color = content,
                style = MaterialTheme.typography.titleSmall.copy(lineHeight = 17.sp),
            )
            if (worked.isNotEmpty()) {
                Row(Modifier.fillMaxWidth()) {
                    worked.forEach {
                        Text(
                            initial(it.name),
                            Modifier.weight(1f),
                            color = MideyColors.shift(it.colorIndex).content,
                            style = MaterialTheme.typography.labelSmall.copy(lineHeight = 13.sp),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                }
            } else if (entries.isNotEmpty()) {
                Box(Modifier.padding(vertical = 5.dp).size(10.dp, 2.dp).background(content, CircleShape))
            }
        }
        if (worked.any { it.entry.isExtra }) {
            CornerMark(Icons.Rounded.Add, MideyColors.shift(worked.first().colorIndex).content, Alignment.TopStart, worked.size > 1)
        }
        if (worked.any { it.entry.isHoliday }) {
            CornerMark(Icons.Rounded.Star, MideyColors.shift(worked.last().colorIndex).content, Alignment.TopEnd, worked.size > 1)
        }
    }
}

@Composable
private fun BoxScope.CornerMark(icon: ImageVector, tint: Color, corner: Alignment, narrow: Boolean) {
    Icon(icon, null, Modifier.align(corner).padding(if (narrow) 1.dp else 2.dp).size(if (narrow) 9.dp else 11.dp), tint = tint)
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
