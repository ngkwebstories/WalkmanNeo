package com.walkman.neo.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.walkman.neo.domain.model.FolderItem
import com.walkman.neo.domain.model.Playlist
import com.walkman.neo.domain.model.Track
import com.walkman.neo.playback.PlayerState
import com.walkman.neo.ui.components.LcdText
import com.walkman.neo.ui.components.TRACK_ROW_HEIGHT_DP
import com.walkman.neo.ui.components.TrackRow
import com.walkman.neo.ui.theme.OffWhite
import com.walkman.neo.ui.theme.PitchBlack
import com.walkman.neo.ui.theme.Steel
import com.walkman.neo.ui.theme.Amber
import com.walkman.neo.util.formatTime
import com.walkman.neo.viewmodel.LibraryUiState
import com.walkman.neo.viewmodel.LibraryViewModel
import com.walkman.neo.viewmodel.PlayerViewModel
import kotlin.math.roundToInt

@Composable
private fun DetailTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = OffWhite) }
        Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = OffWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
            LcdText(subtitle, size = 11.sp, glow = false)
        }
        IconButton(onClick = onShuffle) { Icon(Icons.Rounded.Shuffle, "Shuffle", tint = OffWhite) }
        IconButton(onClick = onPlay) { Icon(Icons.Rounded.PlayArrow, "Play", tint = Amber) }
    }
}

@Composable
fun FolderDetailScreen(
    folder: FolderItem?,
    state: LibraryUiState,
    player: PlayerState,
    libVm: LibraryViewModel,
    playerVm: PlayerViewModel,
    onBack: () -> Unit,
    onAddToPlaylist: (List<Long>) -> Unit
) {
    LaunchedEffect(folder == null) { if (folder == null) onBack() }
    if (folder == null) return

    Column(Modifier.fillMaxSize()) {
        DetailTopBar(
            title = folder.name,
            subtitle = "${folder.trackCount} TRKS • ${formatTime(folder.totalDurationMs)}",
            onBack = onBack,
            onPlay = { playerVm.playTracks(folder.tracks, 0) },
            onShuffle = { playerVm.shuffleTracks(folder.tracks) }
        )
        Text(
            folder.path, style = MaterialTheme.typography.labelSmall, color = Steel,
            modifier = Modifier.padding(horizontal = 18.dp), maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.fillMaxSize()) {
            items(folder.tracks, key = { it.id }) { track ->
                TrackRow(
                    track = track,
                    isCurrent = player.mediaId == track.mediaId,
                    isFavorite = track.id in state.favoriteIds,
                    selected = false,
                    selectionMode = false,
                    onClick = { playerVm.playTracks(folder.tracks, folder.tracks.indexOf(track)) },
                    onLongClick = {},
                    onToggleFavorite = { libVm.toggleFavorite(track.id) },
                    onPlayNext = { playerVm.playNext(track) },
                    onAddToQueue = { playerVm.addToQueue(listOf(track)) },
                    onAddToPlaylist = { onAddToPlaylist(listOf(track.id)) }
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

/**
 * Playlist editor: long-press-free drag handle to reorder (fixed row height makes the swap maths
 * exact) and swipe either way to remove. Order is persisted when the drag ends.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlist: Playlist?,
    state: LibraryUiState,
    player: PlayerState,
    libVm: LibraryViewModel,
    playerVm: PlayerViewModel,
    onBack: () -> Unit
) {
    LaunchedEffect(playlist == null) { if (playlist == null) onBack() }
    if (playlist == null) return

    val haptic = LocalHapticFeedback.current
    val rowPx = with(LocalDensity.current) { TRACK_ROW_HEIGHT_DP.dp.toPx() }
    val dbTracks: List<Track>? by remember(playlist.id) { libVm.playlistTracks(playlist.id) }
        .collectAsState(initial = null)

    var items by remember(playlist.id) { mutableStateOf<List<Track>>(emptyList()) }
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(dbTracks) {
        val fresh = dbTracks
        if (draggingId == null && fresh != null) items = fresh
    }

    Column(Modifier.fillMaxSize()) {
        DetailTopBar(
            title = playlist.name,
            subtitle = "${items.size} TRKS • ${formatTime(items.sumOf { it.durationMs })}",
            onBack = onBack,
            onPlay = { playerVm.playTracks(items, 0) },
            onShuffle = { playerVm.shuffleTracks(items) }
        )
        if (dbTracks != null && items.isEmpty()) {
            EmptyState("This playlist is empty.\nUse ⋮ → Add to playlist on any track.")
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(items, key = { it.id }) { track ->
                val isDragging = draggingId == track.id
                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = { v ->
                        if (v != SwipeToDismissBoxValue.Settled) {
                            libVm.removeFromPlaylist(playlist.id, track.id)
                            true
                        } else false
                    }
                )
                SwipeToDismissBox(
                    state = dismissState,
                    gesturesEnabled = draggingId == null,
                    backgroundContent = { DismissBackground() },
                    modifier = Modifier
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer { translationY = if (isDragging) dragOffset else 0f }
                        .then(if (isDragging) Modifier else Modifier.animateItem())
                ) {
                    TrackRow(
                        track = track,
                        isCurrent = player.mediaId == track.mediaId,
                        isFavorite = track.id in state.favoriteIds,
                        selected = false,
                        selectionMode = false,
                        onClick = { playerVm.playTracks(items, items.indexOf(track)) },
                        onLongClick = {},
                        onToggleFavorite = { libVm.toggleFavorite(track.id) },
                        showMenu = false,
                        modifier = Modifier.background(if (isDragging) Color(0xFF16161A) else PitchBlack),
                        endContent = {
                            Icon(
                                Icons.Rounded.DragHandle,
                                contentDescription = "Drag to reorder",
                                tint = if (isDragging) Amber else Steel,
                                modifier = Modifier
                                    .size(44.dp)
                                    .padding(10.dp)
                                    .pointerInput(track.id) {
                                        detectDragGestures(
                                            onDragStart = {
                                                draggingId = track.id
                                                dragOffset = 0f
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            },
                                            onDrag = { change, amount ->
                                                change.consume()
                                                dragOffset += amount.y
                                                val from = items.indexOfFirst { it.id == track.id }
                                                if (from >= 0) {
                                                    val steps = (dragOffset / rowPx).roundToInt()
                                                    val to = (from + steps).coerceIn(0, items.lastIndex)
                                                    if (to != from) {
                                                        val m = items.toMutableList()
                                                        m.add(to, m.removeAt(from))
                                                        items = m
                                                        dragOffset -= (to - from) * rowPx
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                }
                                            },
                                            onDragEnd = {
                                                libVm.reorderPlaylist(playlist.id, items.map { it.id })
                                                draggingId = null
                                                dragOffset = 0f
                                            },
                                            onDragCancel = {
                                                libVm.reorderPlaylist(playlist.id, items.map { it.id })
                                                draggingId = null
                                                dragOffset = 0f
                                            }
                                        )
                                    }
                            )
                        }
                    )
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
