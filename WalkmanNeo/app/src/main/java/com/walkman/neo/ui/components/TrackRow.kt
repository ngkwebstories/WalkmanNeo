package com.walkman.neo.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.walkman.neo.domain.model.Track
import com.walkman.neo.ui.theme.Amber
import com.walkman.neo.ui.theme.OffWhite
import com.walkman.neo.ui.theme.Steel
import com.walkman.neo.ui.theme.Tungsten
import com.walkman.neo.util.formatTime

const val TRACK_ROW_HEIGHT_DP = 64

@Composable
fun FavoriteButton(
    isFavorite: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: androidx.compose.ui.unit.Dp = 22.dp
) {
    val haptic = LocalHapticFeedback.current
    IconButton(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onToggle()
        },
        modifier = modifier.size(44.dp)
    ) {
        Icon(
            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
            tint = if (isFavorite) Tungsten else Steel,
            modifier = Modifier
                .size(iconSize)
                .drawBehind {
                    if (isFavorite) {
                        drawCircle(
                            Brush.radialGradient(listOf(Tungsten.copy(alpha = 0.40f), Color.Transparent)),
                            radius = size.minDimension * 1.1f
                        )
                    }
                }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
    track: Track,
    isCurrent: Boolean,
    isFavorite: Boolean,
    selected: Boolean,
    selectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    showMenu: Boolean = true,
    onPlayNext: () -> Unit = {},
    onAddToQueue: () -> Unit = {},
    onAddToPlaylist: () -> Unit = {},
    onSelect: (() -> Unit)? = null,
    endContent: (@Composable RowScope.() -> Unit)? = null
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier
            .fillMaxWidth()
            .height(TRACK_ROW_HEIGHT_DP.dp)
            .background(if (selected) Amber.copy(alpha = 0.10f) else Color.Transparent)
            .combinedClickable(
                onClick = { if (selectionMode) onLongClick() else onClick() },
                onLongClick = onLongClick
            )
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectionMode) {
            Icon(
                if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (selected) Amber else Steel,
                modifier = Modifier.size(22.dp)
            )
            Box(Modifier.width(10.dp))
        }
        TrackArt(
            trackId = track.id,
            modifier = Modifier
                .size(46.dp)
                .border(1.dp, if (isCurrent) Amber else Color(0xFF242429), RoundedCornerShape(6.dp)),
            sizePx = 128
        )
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                track.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isCurrent) Amber else OffWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${track.artist.uppercase()} • ${formatTime(track.durationMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = Steel,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        FavoriteButton(isFavorite, onToggleFavorite)
        if (showMenu) {
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More", tint = Steel)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Play next") }, onClick = { menuOpen = false; onPlayNext() })
                    DropdownMenuItem(text = { Text("Add to queue") }, onClick = { menuOpen = false; onAddToQueue() })
                    DropdownMenuItem(text = { Text("Add to playlist") }, onClick = { menuOpen = false; onAddToPlaylist() })
                    DropdownMenuItem(
                        text = { Text(if (isFavorite) "Remove favorite" else "Add favorite") },
                        onClick = { menuOpen = false; onToggleFavorite() }
                    )
                    if (onSelect != null) {
                        DropdownMenuItem(text = { Text("Select") }, onClick = { menuOpen = false; onSelect() })
                    }
                }
            }
        }
        endContent?.invoke(this)
    }
}
