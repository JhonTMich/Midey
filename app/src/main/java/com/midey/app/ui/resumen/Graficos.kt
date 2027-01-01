package com.midey.app.ui.resumen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.midey.app.domain.DayCash
import com.midey.app.domain.Money
import com.midey.app.domain.MonthSummary
import com.midey.app.domain.ShiftCount
import com.midey.app.ui.LocalCurrency
import com.midey.app.ui.count
import com.midey.app.ui.shortLabel
import com.midey.app.ui.theme.MideyColors
import java.time.YearMonth

/** Crece de 0 a 1 al mostrarse o al cambiar de mes. */
@Composable
private fun rememberGrowth(key: Any): Float {
    val growth = remember(key) { Animatable(0f) }
    LaunchedEffect(key) { growth.animateTo(1f, tween(500, easing = FastOutSlowInEasing)) }
    return growth.value
}

/**
 * Caja de cada día: el excedente sube y el faltante baja desde la misma línea, sin restarse.
 * Al tocar un día se lee su monto.
 */
@Composable
fun CashChart(month: YearMonth, days: List<DayCash>, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val currency = LocalCurrency.current
    val growth = rememberGrowth(month)
    val measurer = rememberTextMeasurer()
    val axisStyle = MaterialTheme.typography.labelSmall.copy(color = colors.onSurfaceVariant)
    var picked by remember(month) { mutableStateOf<Int?>(null) }
    // Sin elección, se lee el día con más faltante.
    val shown = days.find { it.date.dayOfMonth == picked }
        ?: days.maxByOrNull { maxOf(it.shortageCents * 1_000, it.surplusCents) } ?: return
    val length = month.lengthOfMonth()

    Column(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = "Caja por día. " + days.joinToString(". ") { it.text(currency) }
        },
    ) {
        Text(
            shown.text(currency),
            Modifier.clearAndSetSemantics {},
            style = MaterialTheme.typography.titleSmall,
        )
        Canvas(
            Modifier.fillMaxWidth().padding(top = 12.dp).height(150.dp).pointerInput(month, days) {
                detectTapGestures { tap ->
                    val day = (tap.x / size.width * length).toInt() + 1
                    picked = days.minByOrNull { kotlin.math.abs(it.date.dayOfMonth - day) }?.date?.dayOfMonth
                }
            },
        ) {
            val axisHeight = measurer.measure("31", axisStyle).size.height + 6.dp.toPx()
            val plot = size.height - axisHeight
            val top = days.maxOf { it.surplusCents }.toFloat()
            val bottom = days.maxOf { it.shortageCents }.toFloat()
            val perCent = plot / (top + bottom)
            val zero = top * perCent
            val slot = size.width / length
            val width = minOf(slot * 0.7f, 14.dp.toPx())
            val radius = CornerRadius(minOf(width / 2, 4.dp.toPx()))
            val minimum = 3.dp.toPx()

            days.forEach { day ->
                val left = slot * (day.date.dayOfMonth - 0.5f) - width / 2
                if (day == shown) {
                    drawRoundRect(
                        colors.secondaryContainer,
                        Offset(left - 3.dp.toPx(), 0f),
                        Size(width + 6.dp.toPx(), plot),
                        CornerRadius(6.dp.toPx()),
                    )
                }
                if (day.surplusCents > 0) {
                    val height = maxOf(day.surplusCents * perCent, minimum) * growth
                    drawPath(
                        Path().apply {
                            addRoundRect(RoundRect(Rect(left, zero - height, left + width, zero), topLeft = radius, topRight = radius))
                        },
                        colors.tertiary,
                    )
                }
                if (day.shortageCents > 0) {
                    val height = maxOf(day.shortageCents * perCent, minimum) * growth
                    drawPath(
                        Path().apply {
                            addRoundRect(RoundRect(Rect(left, zero, left + width, zero + height), bottomLeft = radius, bottomRight = radius))
                        },
                        colors.error,
                    )
                }
            }
            drawLine(colors.outline, Offset(0f, zero), Offset(size.width, zero), 1.dp.toPx())
            listOf(1, 8, 15, 22, length).forEach { number ->
                val text = measurer.measure("$number", axisStyle)
                val x = slot * (number - 0.5f) - text.size.width / 2
                drawText(text, topLeft = Offset(x.coerceIn(0f, size.width - text.size.width), plot + 6.dp.toPx()))
            }
        }
    }
}

private fun DayCash.text(currency: String): String = date.shortLabel() + ": " + listOfNotNull(
    if (shortageCents > 0) "faltante ${Money.format(shortageCents, currency)}" else null,
    if (surplusCents > 0) "excedente ${Money.format(surplusCents, currency)}" else null,
).joinToString(", ")

/** En qué se fueron los días del mes. Lo que queda del anillo son días que aún no llegan o sin reclamar. */
@Composable
fun DaysRing(month: YearMonth, summary: MonthSummary, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val growth = rememberGrowth(month)
    val parts = listOfNotNull(
        Triple("Trabajados", summary.workedDays, colors.primary),
        Triple("No trabajados", summary.daysOff, colors.outline),
        Triple("Sin registrar", summary.pendingDays.size, colors.outlineVariant).takeIf { it.second > 0 },
    )
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(128.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(128.dp).padding(8.dp)) {
                val stroke = 14.dp.toPx()
                val gap = if (parts.count { it.second > 0 } > 1) 4f else 0f
                drawCircle(colors.surfaceContainerHighest.copy(alpha = 0.5f), style = Stroke(stroke))
                var start = -90f
                parts.filter { it.second > 0 }.forEach { (_, days, color) ->
                    val sweep = 360f * days / month.lengthOfMonth()
                    drawArc(
                        color, start + gap / 2, (sweep - gap) * growth,
                        useCenter = false, style = Stroke(stroke, cap = StrokeCap.Butt),
                    )
                    start += sweep
                }
            }
            Column(Modifier.clearAndSetSemantics {}, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${summary.workedDays}", style = MaterialTheme.typography.headlineSmall)
                Text("de ${month.lengthOfMonth()}", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            }
        }
        Column(Modifier.weight(1f), Arrangement.spacedBy(12.dp)) {
            parts.forEach { (label, days, color) ->
                Row(
                    Modifier.semantics(mergeDescendants = true) {},
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(12.dp).background(color, CircleShape))
                    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text("$days", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

/** Qué parte de los turnos del mes fue de cada tipo. Los nombres y cantidades van en la lista de abajo. */
@Composable
fun ShiftShare(shifts: List<ShiftCount>, modifier: Modifier = Modifier) {
    val description = shifts.joinToString(", ") { "${it.name}: ${count(it.count, "turno", "turnos")}" }
    Row(
        modifier.fillMaxWidth().height(20.dp).clip(MaterialTheme.shapes.extraSmall)
            .semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        shifts.forEach {
            val color: Color = MideyColors.shift(it.colorIndex).fill
            Box(Modifier.weight(it.count.toFloat()).fillMaxHeight().background(color))
        }
    }
}
