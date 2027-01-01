package com.midey.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.YearMonth

/** Mes entre dos flechas. Al tocarlo se elige cualquier otro sin pasar de uno en uno. */
@Composable
fun MonthHeader(month: YearMonth, current: YearMonth, onSelect: (YearMonth) -> Unit, modifier: Modifier = Modifier) {
    var picking by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalIconButton({ onSelect(month.minusMonths(1)) }) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Mes anterior")
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Surface(
                    onClick = { picking = true },
                    modifier = Modifier.semantics { onClick("Elegir otro mes", null) },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.background,
                ) {
                    Row(
                        Modifier.heightIn(min = 48.dp).padding(start = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val style = MaterialTheme.typography.headlineSmall
                        Text(
                            month.label(),
                            Modifier.weight(1f, fill = false).semantics { heading() },
                            style = style,
                            autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = style.fontSize),
                            maxLines = 1,
                            softWrap = false,
                        )
                        Icon(Icons.Rounded.KeyboardArrowDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            FilledTonalIconButton({ onSelect(month.plusMonths(1)) }) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Mes siguiente")
            }
        }
        // Debajo, para que las flechas no se muevan al pasar varios meses seguidos.
        AnimatedVisibility(month != current) {
            TextButton({ onSelect(current) }) { Text("Volver a hoy") }
        }
    }
    if (picking) {
        MonthPickerSheet(month, current, onDismiss = { picking = false }) {
            picking = false
            onSelect(it)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MonthPickerSheet(
    selected: YearMonth,
    current: YearMonth,
    onDismiss: () -> Unit,
    onPick: (YearMonth) -> Unit,
) {
    var year by rememberSaveable { mutableIntStateOf(selected.year) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton({ year-- }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Año anterior")
                }
                Text(
                    "$year",
                    Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                FilledTonalIconButton({ year++ }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Año siguiente")
                }
            }
            (1..12).chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                    row.forEach { number ->
                        val month = YearMonth.of(year, number)
                        MonthOption(month, month == selected, month == current, Modifier.weight(1f)) { onPick(month) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthOption(
    month: YearMonth,
    selected: Boolean,
    current: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.semantics {
            this.selected = selected
            role = Role.Button
            contentDescription = month.label() + if (current) ", mes actual" else ""
        },
        shape = MaterialTheme.shapes.medium,
        color = if (selected) colors.primary else colors.surfaceContainerLow,
        contentColor = if (selected) colors.onPrimary else colors.onSurface,
        border = if (current && !selected) BorderStroke(2.dp, colors.primary) else null,
    ) {
        Box(Modifier.heightIn(min = 52.dp), contentAlignment = Alignment.Center) {
            Text(month.shortLabel(), style = MaterialTheme.typography.titleMedium)
        }
    }
}
