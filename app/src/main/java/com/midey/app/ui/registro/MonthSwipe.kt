package com.midey.app.ui.registro

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** El contenido acompaña al dedo y, al soltar, vuelve a su sitio. [onSwipe] recibe cuántos meses avanzar: 1 o -1. */
@Composable
fun MonthSwipe(onSwipe: (Int) -> Unit, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    // Se mueve al instante: si cada movimiento fuera una tarea aparte, el último podría llegar tras soltar,
    // cortar la vuelta y dejar el calendario a medio camino.
    var offset by remember { mutableFloatStateOf(0f) }
    var settling by remember { mutableStateOf<Job?>(null) }
    val threshold = with(LocalDensity.current) { 56.dp.toPx() }
    Box(
        Modifier
            .draggable(
                orientation = Orientation.Horizontal,
                state = rememberDraggableState { delta ->
                    settling?.cancel()
                    offset += delta
                },
                onDragStopped = { velocity ->
                    settling?.cancel()
                    if (abs(offset) > threshold || (abs(velocity) > 1_000f && offset * velocity > 0)) {
                        onSwipe(if (offset < 0) 1 else -1)
                    }
                    settling = scope.launch { animate(offset, 0f) { value, _ -> offset = value } }
                },
            )
            .graphicsLayer { translationX = offset * 0.5f },
    ) { content() }
}
