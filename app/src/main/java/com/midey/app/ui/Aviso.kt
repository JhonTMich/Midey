package com.midey.app.ui

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val SETTLE_MILLIS = 180

/** Aviso breve con "Deshacer". Ocupa solo lo que mide su texto y se aparta deslizándolo a cualquier lado. */
@Composable
fun Aviso(data: SnackbarData) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    // El dedo mueve el aviso al instante. Si cada movimiento fuera una tarea aparte, el último podría llegar tras
    // soltar, cortar la salida y dejar el aviso a medio camino.
    var offset by remember { mutableFloatStateOf(0f) }
    var settling by remember { mutableStateOf<Job?>(null) }
    var width by remember { mutableIntStateOf(1) }
    val fling = with(LocalDensity.current) { 400.dp.toPx() }
    Surface(
        Modifier
            // Antes del margen, para que quepa la sombra.
            .graphicsLayer {
                translationX = offset
                alpha = (1f - abs(offset) / width).coerceIn(0f, 1f)
            }
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .widthIn(max = 480.dp)
            .onSizeChanged { width = it.width.coerceAtLeast(1) }
            .draggable(
                rememberDraggableState { delta ->
                    settling?.cancel()
                    offset += delta
                },
                Orientation.Horizontal,
                onDragStopped = { velocity ->
                    val flung = abs(velocity) > fling
                    val leaves = flung || abs(offset) > width * 0.25f
                    val target = if (leaves) width * sign(if (flung) velocity else offset) else 0f
                    settling = scope.launch {
                        animate(offset, target, animationSpec = tween(SETTLE_MILLIS, easing = LinearOutSlowInEasing)) { value, _ ->
                            offset = value
                        }
                        if (leaves) data.dismiss()
                    }
                },
            )
            .semantics { dismiss { data.dismiss(); true } },
        shape = RoundedCornerShape(24.dp),
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
        shadowElevation = 3.dp,
    ) {
        Row(Modifier.heightIn(min = 48.dp).padding(start = 20.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                data.visuals.message,
                Modifier.weight(1f, fill = false).padding(vertical = 6.dp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
            )
            data.visuals.actionLabel?.let {
                TextButton(
                    data::performAction,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.primary),
                ) { Text(it) }
            }
        }
    }
}
