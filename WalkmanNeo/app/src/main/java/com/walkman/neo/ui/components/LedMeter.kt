package com.walkman.neo.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import com.walkman.neo.ui.theme.Amber
import com.walkman.neo.ui.theme.Tungsten
import kotlinx.coroutines.flow.first
import kotlin.math.exp
import kotlin.math.sin

/**
 * Two-channel amber LED level indicator with peak-hold. The level is a smoothed procedural
 * signal (a true tap would need a custom AudioProcessor); it rises and falls with play state.
 */
@Composable
fun LedMeter(isPlaying: Boolean, modifier: Modifier = Modifier, segments: Int = 18) {
    val playing by rememberUpdatedState(isPlaying)
    var left by remember { mutableFloatStateOf(0f) }
    var right by remember { mutableFloatStateOf(0f) }
    var peakL by remember { mutableFloatStateOf(0f) }
    var peakR by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            if (!playing && left < 0.01f && right < 0.01f && peakL < 0.01f && peakR < 0.01f) {
                left = 0f; right = 0f; peakL = 0f; peakR = 0f
                last = 0L
                snapshotFlow { playing }.first { it }
                continue
            }
            withFrameNanos { now ->
                if (last != 0L) {
                    val dt = ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                    val t = now / 1_000_000_000f
                    val tl = if (playing) (0.52f + 0.22f * sin(t * 7.3f) + 0.14f * sin(t * 13.1f + 1f) + 0.12f * sin(t * 23.7f + 2f)).coerceIn(0.04f, 1f) else 0f
                    val tr = if (playing) (0.50f + 0.24f * sin(t * 6.1f + 0.7f) + 0.13f * sin(t * 15.9f) + 0.13f * sin(t * 21.3f + 4f)).coerceIn(0.04f, 1f) else 0f
                    left += (tl - left) * (1f - exp(-(if (tl > left) 28f else 7f) * dt))
                    right += (tr - right) * (1f - exp(-(if (tr > right) 28f else 7f) * dt))
                    peakL = if (left > peakL) left else (peakL - 0.35f * dt).coerceAtLeast(0f)
                    peakR = if (right > peakR) right else (peakR - 0.35f * dt).coerceAtLeast(0f)
                }
                last = now
            }
        }
    }

    Canvas(modifier) {
        val rowH = size.height / 2f - 2f
        val gap = size.width * 0.008f
        val segW = (size.width - gap * (segments - 1)) / segments
        fun row(y: Float, level: Float, peak: Float) {
            val lit = (level * segments).toInt()
            val peakIdx = (peak * segments).toInt().coerceAtMost(segments - 1)
            for (i in 0 until segments) {
                val frac = i / (segments - 1f)
                val on = if (frac > 0.88f) Color(0xFFFF3D00) else if (frac > 0.70f) Tungsten else Amber
                val isOn = i < lit || i == peakIdx && peak > 0.02f
                drawRoundRect(
                    color = if (isOn) on else on.copy(alpha = 0.11f),
                    topLeft = Offset(i * (segW + gap), y),
                    size = Size(segW, rowH),
                    cornerRadius = CornerRadius(2f)
                )
            }
        }
        row(0f, left, peakL)
        row(rowH + 4f, right, peakR)
    }
}
