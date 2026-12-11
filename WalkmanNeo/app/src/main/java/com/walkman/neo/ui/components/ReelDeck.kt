package com.walkman.neo.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.walkman.neo.ui.theme.Amber
import com.walkman.neo.ui.theme.Tungsten
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.exp

const val CASSETTE_ASPECT = 1.62f

/**
 * Now-Playing centerpiece: a Canvas-drawn Walkman cassette with two reels.
 *  - Reel speed eases smoothly toward the playback state every display frame (120 fps on the 3a Pro).
 *  - Dragging horizontally "scrubs the tape": reels spin with the finger and the supply/take-up
 *    tape radii follow the scrub position. Release commits the seek.
 *  - Album-art window is inset into the label area.
 *
 * [progressProvider] is read only in the draw phase so position ticks never recompose this tree.
 */
@Composable
fun ReelDeck(
    isPlaying: Boolean,
    trackId: Long?,
    progressProvider: () -> Float,
    onScrubPreview: (Float?) -> Unit,
    onScrubCommit: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val playing by rememberUpdatedState(isPlaying)
    val currentProgress by rememberUpdatedState(progressProvider)
    val haptic = LocalHapticFeedback.current

    var angle by remember { mutableFloatStateOf(0f) }
    var velocity by remember { mutableFloatStateOf(0f) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            if (!playing && !scrubbing && abs(velocity) < 0.05f) {
                velocity = 0f
                last = 0L
                snapshotFlow { playing || scrubbing }.first { it }
                continue
            }
            withFrameNanos { now ->
                if (last != 0L) {
                    val dt = ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                    val target = if (playing && !scrubbing) 240f else 0f
                    velocity += (target - velocity) * (1f - exp(-5f * dt))
                    angle = (angle + velocity * dt) % 360f
                }
                last = now
            }
        }
    }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .aspectRatio(CASSETTE_ASPECT)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        scrubbing = true
                        scrubProgress = currentProgress()
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onDragEnd = {
                        scrubbing = false
                        onScrubPreview(null)
                        onScrubCommit(scrubProgress)
                    },
                    onDragCancel = {
                        scrubbing = false
                        onScrubPreview(null)
                    }
                ) { change, dx ->
                    change.consume()
                    scrubProgress = (scrubProgress + dx / size.width * 0.9f).coerceIn(0f, 1f)
                    angle = (angle + dx * 1.2f) % 360f
                    onScrubPreview(scrubProgress)
                }
            }
    ) {
        val wDp = maxWidth
        val hDp = maxWidth / CASSETTE_ASPECT

        Canvas(Modifier.fillMaxSize()) {
            val progress = if (scrubbing) scrubProgress else currentProgress().coerceIn(0f, 1f)
            drawCassette(progress, angle, scrubbing)
        }

        // Album-art window inset into the cassette label.
        TrackArt(
            trackId = trackId,
            sizePx = 512,
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier
                .offset(x = wDp * 0.095f, y = hDp * 0.095f)
                .size(width = wDp * 0.81f, height = hDp * 0.375f)
        )
    }
}

private fun DrawScope.drawCassette(progress: Float, angle: Float, scrubbing: Boolean) {
    val w = size.width
    val h = size.height
    val bodyCorner = CornerRadius(w * 0.035f)

    // Body
    drawRoundRect(
        Brush.verticalGradient(listOf(Color(0xFF222227), Color(0xFF111113))),
        size = size, cornerRadius = bodyCorner
    )
    drawRoundRect(Color(0xFF36363D), size = size, cornerRadius = bodyCorner, style = Stroke(w * 0.004f))

    // Corner screws
    val screwR = w * 0.011f
    listOf(
        Offset(w * 0.035f, h * 0.06f), Offset(w * 0.965f, h * 0.06f),
        Offset(w * 0.035f, h * 0.94f), Offset(w * 0.965f, h * 0.94f)
    ).forEach { c ->
        drawCircle(Color(0xFF2A2A30), screwR, c)
        drawLine(Color(0xFF55555C), Offset(c.x - screwR * 0.7f, c.y), Offset(c.x + screwR * 0.7f, c.y), strokeWidth = w * 0.002f)
    }

    // Label plate (art window is overlaid by compose Image)
    val lx = w * 0.07f
    val ly = h * 0.07f
    val lw = w * 0.86f
    val lh = h * 0.47f
    drawRoundRect(Color(0xFF08080A), Offset(lx, ly), Size(lw, lh), CornerRadius(w * 0.02f))
    drawRoundRect(Amber.copy(alpha = 0.55f), Offset(lx, ly), Size(lw, lh), CornerRadius(w * 0.02f), style = Stroke(w * 0.003f))
    drawRect(Amber, Offset(lx + lw * 0.03f, ly + lh - h * 0.040f), Size(lw * 0.94f, h * 0.013f))
    drawRect(Tungsten, Offset(lx + lw * 0.03f, ly + lh - h * 0.021f), Size(lw * 0.94f, h * 0.008f))

    // Tape window
    val winW = w * 0.62f
    val winH = h * 0.27f
    val winX = (w - winW) / 2f
    val winY = h * 0.60f
    drawRoundRect(Color.Black, Offset(winX, winY), Size(winW, winH), CornerRadius(winH / 2f))
    drawRoundRect(Color(0xFF3A3A42), Offset(winX, winY), Size(winW, winH), CornerRadius(winH / 2f), style = Stroke(w * 0.003f))

    val cy = winY + winH / 2f
    val leftC = Offset(w * 0.5f - w * 0.15f, cy)
    val rightC = Offset(w * 0.5f + w * 0.15f, cy)
    val maxTape = winH * 0.5f - 2f
    val minTape = winH * 0.5f * 0.58f
    val hubR = winH * 0.5f * 0.46f
    val leftR = maxTape + (minTape - maxTape) * progress
    val rightR = minTape + (maxTape - minTape) * progress
    val hubColor = if (scrubbing) Tungsten else Color(0xFFCFCFD4)

    clipRect(winX, winY, winX + winW, winY + winH) {
        // Tape strand between reels
        drawLine(
            Color(0xFF3B2B1F), Offset(leftC.x, cy + leftR), Offset(rightC.x, cy + rightR),
            strokeWidth = w * 0.003f, cap = StrokeCap.Round
        )
        drawReel(leftC, leftR, hubR, angle, hubColor)
        drawReel(rightC, rightR, hubR, angle, hubColor)
        // Progress arc around the take-up hub
        drawArc(
            color = Amber,
            startAngle = -90f,
            sweepAngle = 360f * progress,
            useCenter = false,
            topLeft = Offset(rightC.x - hubR * 1.22f, rightC.y - hubR * 1.22f),
            size = Size(hubR * 2.44f, hubR * 2.44f),
            style = Stroke(width = w * 0.005f, cap = StrokeCap.Round)
        )
    }

    // Bottom head-gate
    drawRoundRect(Color(0xFF0A0A0C), Offset(w * 0.27f, h * 0.90f), Size(w * 0.46f, h * 0.10f), CornerRadius(w * 0.012f))
    drawCircle(Color(0xFF2A2A30), w * 0.012f, Offset(w * 0.34f, h * 0.95f))
    drawCircle(Color(0xFF2A2A30), w * 0.012f, Offset(w * 0.66f, h * 0.95f))
}

private fun DrawScope.drawReel(center: Offset, tapeR: Float, hubR: Float, angleDeg: Float, hubColor: Color) {
    drawCircle(Color(0xFF2B1E15), tapeR, center)
    drawCircle(Color(0xFF3B2B1F), tapeR, center, style = Stroke(1.2f))
    drawCircle(hubColor, hubR, center)
    drawCircle(Color(0xFF0A0A0C), hubR * 0.72f, center)
    rotate(angleDeg, center) {
        repeat(6) { i ->
            rotate(i * 60f, center) {
                drawRect(
                    hubColor,
                    Offset(center.x - hubR * 0.09f, center.y - hubR * 0.74f),
                    Size(hubR * 0.18f, hubR * 0.40f)
                )
            }
        }
    }
    drawCircle(hubColor, hubR * 0.16f, center)
}
