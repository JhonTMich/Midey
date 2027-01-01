package com.midey.app.ui.resumen

import android.widget.Toast
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.midey.app.data.EntryWithShift
import com.midey.app.domain.Money
import com.midey.app.domain.CashTotal
import com.midey.app.domain.Difference
import com.midey.app.domain.cashByDay
import com.midey.app.domain.differences
import com.midey.app.ui.LocalCurrency
import com.midey.app.ui.LocalIs24Hour
import com.midey.app.ui.MonthHeader
import com.midey.app.ui.Panel
import com.midey.app.ui.SectionTitle
import com.midey.app.ui.ShiftBlock
import com.midey.app.ui.contentWidth
import com.midey.app.ui.count
import com.midey.app.ui.durationLabel
import com.midey.app.ui.monthName
import com.midey.app.ui.registro.RegistroState
import com.midey.app.ui.shortLabel
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlinx.coroutines.launch

@Composable
fun ResumenScreen(state: RegistroState, onMonthChange: (YearMonth) -> Unit, onOpenDay: (LocalDate) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val month = state.focus.month
    val summary = state.summary
    val entries = state.byDay.values.flatten()
    val movements = entries.flatMap { entry -> entry.entry.differences.map { entry to it } }
    val cashDays = cashByDay(entries)

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.contentWidth().fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            MonthHeader(month, YearMonth.from(state.focus.today), onMonthChange)

            Spacer(Modifier.height(12.dp))
            CashPanel(state)

            if (cashDays.isNotEmpty()) {
                SectionTitle("Caja por día")
                Panel { CashChart(month, cashDays, Modifier.padding(16.dp)) }
            }

            SectionTitle("Días del mes")
            Panel {
                DaysRing(month, summary, Modifier.padding(16.dp))
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outlineVariant)
                Row(Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 8.dp)) {
                    Stat(Icons.Rounded.Schedule, durationLabel(summary.workedMinutes), "de turno", Modifier.weight(1f))
                    Stat(Icons.Rounded.Add, "${summary.extraShifts}", if (summary.extraShifts == 1) "turno extra" else "turnos extra", Modifier.weight(1f))
                    Stat(Icons.Rounded.Star, "${summary.holidayDays}", if (summary.holidayDays == 1) "feriado" else "feriados", Modifier.weight(1f))
                }
            }

            if (summary.byShift.isNotEmpty()) {
                SectionTitle("Por turno")
                Panel {
                    ShiftShare(summary.byShift, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp))
                    summary.byShift.forEach {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ShiftBlock(it.name, it.colorIndex, size = 36.dp)
                            Text(it.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            Text(count(it.count, "turno", "turnos"), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            if (movements.isNotEmpty()) Movements(month, movements, onOpenDay)
            if (state.byDay.isNotEmpty()) ShareButton(state)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ShareButton(state: RegistroState) {
    val context = LocalContext.current
    val currency = LocalCurrency.current
    val is24Hour = LocalIs24Hour.current
    val scope = rememberCoroutineScope()
    var sharing by remember { mutableStateOf(false) }
    OutlinedButton(
        onClick = {
            sharing = true
            scope.launch {
                val shared = shareMonth(context, state, currency, is24Hour)
                sharing = false
                if (!shared) {
                    Toast.makeText(context, "No se pudo crear el PDF. Libera espacio e inténtalo otra vez.", Toast.LENGTH_LONG).show()
                }
            }
        },
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp).heightIn(min = 52.dp),
        enabled = !sharing,
    ) {
        Icon(Icons.Rounded.Share, null, Modifier.size(18.dp))
        Text("Compartir el mes en PDF", Modifier.padding(start = 8.dp))
    }
}

/** La cifra que se vino a buscar. El excedente va aparte: no descuenta el faltante. */
@Composable
private fun CashPanel(state: RegistroState) {
    val colors = MaterialTheme.colorScheme
    val currency = LocalCurrency.current
    val summary = state.summary
    val isCurrent = state.focus.month == YearMonth.from(state.focus.today)
    Panel {
        Column(Modifier.padding(20.dp)) {
            Text(
                if (isCurrent) "Faltante acumulado" else "Faltante del mes",
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
            val style = MaterialTheme.typography.displaySmall
            Text(
                Money.format(summary.shortage.cents, currency),
                color = if (summary.shortage.cents > 0) colors.error else colors.onSurface,
                style = style,
                autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = style.fontSize),
                maxLines = 1,
                softWrap = false,
            )
            if (summary.shortage.cents > 0) {
                Text(summary.shortage.detail(currency), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            state.previousShortageCents?.let { previous ->
                val name = state.focus.month.minusMonths(1).monthName() + if (isCurrent) " a esta fecha" else ""
                val change = summary.shortage.cents - previous
                Text(
                    when {
                        change > 0 -> "${Money.format(change, currency)} más que en $name"
                        change < 0 -> "${Money.format(change, currency)} menos que en $name"
                        else -> "Igual que en $name"
                    },
                    Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = colors.outlineVariant)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp).semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Excedente", style = MaterialTheme.typography.bodyLarge)
                if (summary.surplus.cents > 0) {
                    Text(summary.surplus.detail(currency), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
                Text("No descuenta el faltante", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                Money.format(summary.surplus.cents, currency),
                color = if (summary.surplus.cents > 0) colors.tertiary else colors.onSurface,
                style = MaterialTheme.typography.titleLarge,
            )
        }
    }
}

/** Cuánto de la suma es de cada caja. */
internal fun CashTotal.detail(currency: String): String =
    "Efectivo ${Money.format(cashCents, currency)}, tarjeta ${Money.format(cardCents, currency)}"

@Composable
private fun Stat(icon: ImageVector, value: String, label: String, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier.padding(horizontal = 4.dp).semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = muted)
        Text(value, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(label, color = muted, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
}

private const val TOP_MOVEMENTS = 3

/** Plegado muestra los montos mayores; desplegado, todos por fecha. */
@Composable
private fun Movements(month: YearMonth, movements: List<Pair<EntryWithShift, Difference>>, onOpenDay: (LocalDate) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val currency = LocalCurrency.current
    var all by rememberSaveable(month.toString()) { mutableStateOf(false) }
    val foldable = movements.size > TOP_MOVEMENTS
    val shown = if (all || !foldable) movements
    else movements.sortedByDescending { abs(it.second.cents) }.take(TOP_MOVEMENTS)

    SectionTitle(if (foldable && !all) "Mayores movimientos de caja" else "Movimientos de caja")
    Panel(Modifier.animateContentSize()) {
        shown.forEach { (movement, box) ->
            Row(
                Modifier.fillMaxWidth()
                    .clickable(onClickLabel = "Ver el día") { onOpenDay(movement.entry.date) }
                    .heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ShiftBlock(movement.name, movement.colorIndex, size = 36.dp)
                Column(Modifier.weight(1f)) {
                    Text(movement.entry.date.shortLabel(), style = MaterialTheme.typography.titleMedium)
                    Text(
                        box.label,
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Text(
                    (if (box.isShortage) "−" else "+") + Money.format(box.cents, currency),
                    color = if (box.isShortage) colors.error else colors.tertiary,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        if (foldable) {
            TextButton({ all = !all }, Modifier.padding(start = 4.dp, bottom = 4.dp)) {
                Text(if (all) "Ver menos" else "Ver los ${movements.size}")
            }
        }
    }
}
