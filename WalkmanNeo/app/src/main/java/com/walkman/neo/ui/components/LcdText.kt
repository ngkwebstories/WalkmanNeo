package com.walkman.neo.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.walkman.neo.ui.theme.LcdAmber
import com.walkman.neo.ui.theme.MonoFamily

/** Segmented-LCD style monospace readout with a soft amber glow. */
@Composable
fun LcdText(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 14.sp,
    color: Color = LcdAmber,
    glow: Boolean = true,
    maxLines: Int = 1
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(
            fontFamily = MonoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = size,
            letterSpacing = 1.sp,
            shadow = if (glow) Shadow(color.copy(alpha = 0.55f), Offset.Zero, 14f) else null
        )
    )
}
