package com.walkman.neo.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.walkman.neo.data.scanner.ArtLoader
import com.walkman.neo.ui.theme.Amber
import com.walkman.neo.ui.theme.Tungsten

/** Embedded album art, or the retro cassette glyph when the MP3 has no cover. */
@Composable
fun TrackArt(
    trackId: Long?,
    modifier: Modifier = Modifier,
    sizePx: Int = 160,
    shape: Shape = RoundedCornerShape(6.dp)
) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, trackId, sizePx) {
        value = null
        if (trackId != null) value = ArtLoader.load(context, trackId, sizePx)?.asImageBitmap()
    }
    Box(modifier.clip(shape).background(Color(0xFF0B0B0D)), contentAlignment = Alignment.Center) {
        val b = bitmap
        if (b != null) {
            Image(b, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            CassetteGlyph(Modifier.fillMaxSize().padding(5.dp))
        }
    }
}

/** Minimal line-art cassette used as the no-cover fallback. */
@Composable
fun CassetteGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val bw = w
        val bh = minOf(h, w * 0.66f)
        val top = (h - bh) / 2f
        val stroke = Stroke(width = (w * 0.045f).coerceAtLeast(1.5f))
        drawRoundRect(Amber.copy(alpha = 0.85f), Offset(0f, top), Size(bw, bh), CornerRadius(bw * 0.08f), style = stroke)
        val r = bh * 0.16f
        val cy = top + bh * 0.56f
        drawCircle(Amber.copy(alpha = 0.85f), r, Offset(w * 0.32f, cy), style = stroke)
        drawCircle(Amber.copy(alpha = 0.85f), r, Offset(w * 0.68f, cy), style = stroke)
        drawRect(Tungsten, Offset(w * 0.12f, top + bh * 0.16f), Size(w * 0.76f, bh * 0.07f))
    }
}
