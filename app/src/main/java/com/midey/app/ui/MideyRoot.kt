package com.midey.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.midey.app.data.CloudAccount
import com.midey.app.data.SettingsStore
import com.midey.app.data.Updates
import com.midey.app.ui.actualizar.UpdateNotice
import com.midey.app.ui.ajustes.AjustesScreen
import com.midey.app.ui.cuenta.LoginScreen
import com.midey.app.ui.registro.EntrySheet
import com.midey.app.ui.registro.RegistroScreen
import com.midey.app.ui.registro.RegistroViewModel
import com.midey.app.ui.resumen.ResumenScreen
import com.midey.app.ui.theme.MideyColors
import com.midey.app.ui.turnos.NewShiftButton
import com.midey.app.ui.turnos.ShiftSheet
import com.midey.app.ui.turnos.TurnosScreen
import com.midey.app.ui.turnos.TurnosViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.merge

private const val TAB_MILLIS = 320
private const val BUTTON_MILLIS = 180

private enum class Tab(val label: String, val icon: ImageVector) {
    Registro("Registro", Icons.Rounded.CalendarMonth),
    Resumen("Resumen", Icons.Rounded.Payments),
    Turnos("Turnos", Icons.Rounded.Schedule),
    Ajustes("Configuración", Icons.Rounded.Settings),
}

@Composable
fun MideyRoot(
    registro: RegistroViewModel,
    turnos: TurnosViewModel,
    settings: SettingsStore,
    account: CloudAccount?,
    updates: Updates,
) {
    UpdateNotice(updates)
    val cloud = account?.state?.collectAsStateWithLifecycle()?.value
    if (account != null && cloud != null && cloud.user == null && !cloud.skipped) {
        LoginScreen(account)
        return
    }
    var tab by rememberSaveable { mutableStateOf(Tab.Registro) }
    val snackbar = remember { SnackbarHostState() }
    val labelSize = MaterialTheme.typography.labelMedium.fontSize
    val colorCount = MideyColors.shifts.size

    BackHandler(enabled = tab != Tab.Registro) { tab = Tab.Registro }
    LifecycleResumeEffect(registro) {
        registro.onResume()
        onPauseOrDispose {}
    }
    LaunchedEffect(registro) { registro.openings.collect { tab = Tab.Registro } }
    LaunchedEffect(registro, turnos) {
        merge(registro.messages, turnos.messages).collectLatest { message ->
            val result = snackbar.showSnackbar(message.text, "Deshacer", duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) message.undo()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbar) { Aviso(it) } },
            // En la ranura del Scaffold, el aviso de "Deshacer" sale encima del botón y no sobre él.
            floatingActionButton = {
                AnimatedVisibility(
                    tab == Tab.Turnos,
                    // Espera a que Turnos termine de deslizarse; al salir se va antes que la pantalla.
                    enter = scaleIn(tween(BUTTON_MILLIS, delayMillis = TAB_MILLIS)),
                    exit = scaleOut(tween(BUTTON_MILLIS)),
                ) { NewShiftButton(turnos) }
            },
            bottomBar = {
                if (!wide) NavigationBar {
                    Tab.entries.forEach {
                        NavigationBarItem(
                            selected = tab == it,
                            onClick = { tab = it },
                            icon = { Icon(it.icon, null) },
                            label = { Text(
                                    it.label,
                                    // Con letra grande, el texto más largo se ajusta en vez de cortarse.
                                    autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = labelSize),
                                    maxLines = 1,
                                    softWrap = false,
                                ) },
                        )
                    }
                }
            },
        ) { padding ->
            Row(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                if (wide) NavigationRail(windowInsets = WindowInsets(0)) {
                    Tab.entries.forEach {
                        NavigationRailItem(
                            selected = tab == it,
                            onClick = { tab = it },
                            icon = { Icon(it.icon, null) },
                            label = { Text(it.label) },
                        )
                    }
                }
                AnimatedContent(
                    tab,
                    Modifier.weight(1f).clipToBounds(),
                    transitionSpec = {
                        // Se avanza hacia la derecha y se vuelve hacia la izquierda, en el orden de la barra.
                        val direction = if (targetState > initialState) SlideDirection.Start else SlideDirection.End
                        slideIntoContainer(direction, tween(TAB_MILLIS)) togetherWith
                            slideOutOfContainer(direction, tween(TAB_MILLIS)) using null
                    },
                    label = "pestaña",
                ) { current ->
                    val state by registro.state.collectAsStateWithLifecycle()
                    val shifts by turnos.shifts.collectAsStateWithLifecycle()
                    val preferences by settings.settings.collectAsStateWithLifecycle()
                    Box(Modifier.fillMaxSize()) {
                        when (current) {
                            Tab.Registro -> state?.let {
                                RegistroScreen(
                                    state = it,
                                    viewModel = registro,
                                    onOpenSummary = { tab = Tab.Resumen },
                                    onCreateShift = {
                                        tab = Tab.Turnos
                                        turnos.create(colorCount)
                                    },
                                )
                            }
                            Tab.Resumen -> state?.let {
                                ResumenScreen(it, registro::showMonth) { day ->
                                    registro.select(day)
                                    tab = Tab.Registro
                                }
                            }
                            Tab.Turnos -> shifts?.let { TurnosScreen(it, turnos) }
                            Tab.Ajustes -> AjustesScreen(settings, preferences, account, cloud, updates)
                        }
                    }
                }
            }
        }
    }

    val entryDraft by registro.draft.collectAsStateWithLifecycle()
    entryDraft?.let { EntrySheet(it, registro) }
    val shiftDraft by turnos.draft.collectAsStateWithLifecycle()
    shiftDraft?.let { ShiftSheet(it, turnos) }
}
