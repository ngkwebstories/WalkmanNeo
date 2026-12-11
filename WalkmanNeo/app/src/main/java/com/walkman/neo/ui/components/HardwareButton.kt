package com.walkman.neo.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.walkman.neo.ui.theme.Amber
import com.walkman.neo.ui.theme.OffWhite

/**
 * Chunky, physical-feeling rectangular key. The face sinks into its well when pressed,
 * lights its edge in [accent] and fires haptic feedback on every press.
 */
@Composable
fun HardwareButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
    accent: Color = Amber,
    haptic: HapticFeedbackType = HapticFeedbackType.TextHandleMove,
    shape: Shape = RoundedCornerShape(10.dp),
    content: @Composable BoxScope.(tint: Color) -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val feedback = LocalHapticFeedback.current
    val lift by animateDpAsState(if (pressed) 0.dp else 4.dp, tween(70), label = "keyLift")

    val top = if (pressed) Color(0xFF0D0D0F) else Color(0xFF26262B)
    val bottom = if (pressed) Color(0xFF09090A) else Color(0xFF141417)
    val edge = when {
        pressed -> accent
        active -> accent.copy(alpha = 0.75f)
        else -> Color(0xFF2E2E34)
    }
    val tint = if (!enabled) Color(0xFF4A4A50) else if (active || pressed) accent else OffWhite

    Box(
        modifier
            .clip(shape)
            .background(Color(0xFF050506))
            .border(1.dp, Color(0xFF1C1C20), shape)
            .padding(2.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled
            ) {
                feedback.performHapticFeedback(haptic)
                onClick()
            }
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(bottom = lift)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(top, bottom)))
                .border(BorderStroke(1.dp, edge), shape)
                .drawBehind {
                    drawLine(
                        Color.White.copy(alpha = if (pressed) 0.02f else 0.09f),
                        Offset(12.dp.toPx(), 1.dp.toPx()),
                        Offset(size.width - 12.dp.toPx(), 1.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )
                },
            contentAlignment = Alignment.Center
        ) { content(tint) }
    }
}
