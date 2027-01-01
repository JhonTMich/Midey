package com.midey.app.ui.resumen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.midey.app.domain.Money
import com.midey.app.ui.LabeledValue
import com.midey.app.ui.LocalCurrency
import com.midey.app.ui.MonthHeader
import com.midey.app.ui.Panel
import com.midey.app.ui.SectionTitle
import com.midey.app.ui.ShiftBlock
import com.midey.app.ui.contentWidth
import com.midey.app.ui.count
import com.midey.app.ui.durationLabel
import com.midey.app.ui.registro.RegistroState
import com.midey.app.ui.shortLabel
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun ResumenScreen(state: RegistroState, onMonthChange: (YearMonth) -> Unit, onOpenDay: (LocalDate) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val currency = LocalCurrency.current
    val summary = state.summary
    val movements = state.byDay.values.flatten().filter { it.entry.cashCents != 0L }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.contentWidth().fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            MonthHeader(state.focus.month, YearMonth.from(state.focus.today), onMonthChange)

            Text(
                if (state.focus.month == YearMonth.from(state.focus.today)) "Faltante acumulado" else "Faltante del mes",
                Modifier.padding(top = 8.dp),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                Money.format(summary.shortageCents, currency),
                color = if (summary.shortageCents > 0) colors.error else colors.onSurface,
                style = MaterialTheme.typography.displaySmall,
            )
            Text(
                "Excedente ${Money.format(summary.surplusCents, currency)}. No descuenta el faltante.",
                Modifier.padding(top = 4.dp),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )

            SectionTitle("Movimientos de caja")
            Panel {
                if (movements.isEmpty()) {
                    Text(
                        "Sin faltantes ni excedentes este mes. Se anotan al registrar el cierre de caja de un turno.",
                        Modifier.padding(16.dp),
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                movements.forEach { movement ->
                    val cents = movement.entry.cashCents
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable(onClickLabel = "Ver el día") { onOpenDay(movement.entry.date) }
                            .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ShiftBlock(movement.name, movement.colorIndex, size = 36.dp)
                        Column(Modifier.weight(1f)) {
                            Text(movement.entry.date.shortLabel(), style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (cents < 0) "Faltante" else "Excedente",
                                color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Text(
                            (if (cents < 0) "−" else "+") + Money.format(cents, currency),
                            color = if (cents < 0) colors.error else colors.tertiary,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }

            SectionTitle("Días")
            Panel {
                LabeledValue("Trabajados", "${summary.workedDays}")
                LabeledValue("No trabajados", "${summary.daysOff}")
                if (summary.pendingDays.isNotEmpty()) LabeledValue("Sin registrar", "${summary.pendingDays.size}")
                LabeledValue("Turnos extra", "${summary.extraShifts}")
                LabeledValue("Feriados trabajados", "${summary.holidayDays}")
                LabeledValue("Horas de turno", durationLabel(summary.workedMinutes))
            }

            if (summary.byShift.isNotEmpty()) {
                SectionTitle("Por turno")
                Panel {
                    summary.byShift.forEach {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ShiftBlock(it.name, it.colorIndex, size = 36.dp)
                            Text(it.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            Text(count(it.count, "turno", "turnos"), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
