package com.midey.app.ui

import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.mutableIntStateOf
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
import kotlinx.coroutines.launch

/** Aviso breve con "Deshacer". Ocupa solo lo que mide su texto y se aparta deslizándolo a cualquier lado. */
@Composable
fun Aviso(data: SnackbarData) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    var width by remember { mutableIntStateOf(1) }
    val fling = with(LocalDensity.current) { 400.dp.toPx() }
    Surface(
        Modifier
            // Antes del margen, para que quepa la sombra.
            .graphicsLayer {
                translationX = offset.value
                alpha = (1f - abs(offset.value) / width).coerceIn(0f, 1f)
            }
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .widthIn(max = 480.dp)
            .onSizeChanged { width = it.width.coerceAtLeast(1) }
            .draggable(
                rememberDraggableState { delta -> scope.launch { offset.snapTo(offset.value + delta) } },
                Orientation.Horizontal,
                onDragStopped = { velocity ->
                    val flung = abs(velocity) > fling
                    if (flung || abs(offset.value) > width * 0.3f) {
                        val direction = if (flung) velocity else offset.value
                        offset.animateTo(if (direction > 0) width.toFloat() else -width.toFloat())
                        data.dismiss()
                    } else {
                        offset.animateTo(0f)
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
