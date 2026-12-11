package com.walkman.neo.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.walkman.neo.ui.theme.Amber
import com.walkman.neo.ui.theme.GraphiteBorder
import kotlinx.coroutines.flow.StateFlow

/** Thin hardware-style progress strip with a rectangular amber slider cap. */
@Composable
fun TapeSeekBar(
    positionFlow: StateFlow<Long>,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val position by positionFlow.collectAsState()
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val dur by rememberUpdatedState(durationMs)
    val commit by rememberUpdatedState(onSeek)

    val fraction = dragFraction ?: if (durationMs > 0) (position.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    Canvas(
        modifier
            .fillMaxWidth()
            .height(32.dp)
            .pointerInput(Unit) {
                detectTapGestures { o -> commit((o.x / size.width * dur).toLong().coerceIn(0, dur)) }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { o -> dragFraction = (o.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = {
                        dragFraction?.let { commit((it * dur).toLong()) }
                        dragFraction = null
                    },
                    onDragCancel = { dragFraction = null }
                ) { change, _ ->
                    change.consume()
                    dragFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                }
            }
    ) {
        val trackH = 4.dp.toPx()
        val y = (size.height - trackH) / 2f
        drawRoundRect(GraphiteBorder, Offset(0f, y), Size(size.width, trackH), CornerRadius(trackH / 2f))
        drawRoundRect(Amber, Offset(0f, y), Size(size.width * fraction, trackH), CornerRadius(trackH / 2f))
        // tick marks
        for (i in 0..20) {
            val x = size.width * i / 20f
            drawLine(Color(0xFF3A3A42), Offset(x, y - 5.dp.toPx()), Offset(x, y - 2.dp.toPx()), strokeWidth = 1.dp.toPx())
        }
        val capW = 10.dp.toPx()
        val capH = 22.dp.toPx()
        val cx = (size.width * fraction).coerceIn(capW / 2f, size.width - capW / 2f)
        drawRoundRect(Color(0xFF0B0B0D), Offset(cx - capW / 2f, (size.height - capH) / 2f), Size(capW, capH), CornerRadius(2.dp.toPx()))
        drawRoundRect(Amber, Offset(cx - capW / 2f, (size.height - capH) / 2f), Size(capW, capH), CornerRadius(2.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
        drawLine(Amber, Offset(cx, (size.height - capH) / 2f + 4.dp.toPx()), Offset(cx, (size.height + capH) / 2f - 4.dp.toPx()), strokeWidth = 1.5.dp.toPx())
    }
}
