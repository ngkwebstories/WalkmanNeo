package com.walkman.neo.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.walkman.neo.playback.PlayerState
import com.walkman.neo.ui.components.FavoriteButton
import com.walkman.neo.ui.components.HardwareButton
import com.walkman.neo.ui.components.TrackArt
import com.walkman.neo.ui.theme.Amber
import com.walkman.neo.ui.theme.Graphite
import com.walkman.neo.ui.theme.GraphiteBorder
import com.walkman.neo.ui.theme.OffWhite
import com.walkman.neo.ui.theme.Steel
import kotlinx.coroutines.flow.StateFlow

@Composable
fun MiniPlayer(
    player: PlayerState,
    isFavorite: Boolean,
    positionFlow: StateFlow<Long>,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth().background(Graphite)) {
        val pos by positionFlow.collectAsState()
        Canvas(Modifier.fillMaxWidth().height(2.dp)) {
            drawRect(GraphiteBorder, Offset.Zero, size)
            val f = if (player.durationMs > 0) (pos.toFloat() / player.durationMs).coerceIn(0f, 1f) else 0f
            drawRect(Amber, Offset.Zero, Size(size.width * f, size.height))
        }
        Row(
            Modifier.fillMaxWidth().height(64.dp).clickable(onClick = onOpen).padding(start = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TrackArt(player.trackId, Modifier.size(44.dp), sizePx = 128)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(player.title, style = MaterialTheme.typography.titleSmall, color = OffWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(player.artist.uppercase(), style = MaterialTheme.typography.labelSmall, color = Steel, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            FavoriteButton(isFavorite, onToggleFavorite)
            HardwareButton(onClick = onPlayPause, modifier = Modifier.size(44.dp), active = player.isPlaying) { tint ->
                Icon(if (player.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause", tint = tint)
            }
            HardwareButton(onClick = onNext, modifier = Modifier.padding(start = 6.dp).size(44.dp)) { tint ->
                Icon(Icons.Rounded.SkipNext, "Next", tint = tint)
            }
        }
    }
}
