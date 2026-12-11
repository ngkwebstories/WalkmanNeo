package com.walkman.neo.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.walkman.neo.domain.model.Playlist
import com.walkman.neo.domain.model.SleepTimerState
import com.walkman.neo.playback.QueueItem
import com.walkman.neo.ui.components.HardwareButton
import com.walkman.neo.ui.components.LcdText
import com.walkman.neo.ui.components.TrackArt
import com.walkman.neo.ui.theme.Amber
import com.walkman.neo.ui.theme.Graphite
import com.walkman.neo.ui.theme.GraphiteBorder
import com.walkman.neo.ui.theme.OffWhite
import com.walkman.neo.ui.theme.PitchBlack
import com.walkman.neo.ui.theme.Steel
import com.walkman.neo.ui.theme.Tungsten
import com.walkman.neo.util.formatTime
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    trackCount: Int,
    playlists: List<Playlist>,
    onPick: (Playlist) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var creating by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Graphite,
        contentColor = OffWhite
    ) {
        Column(Modifier.padding(horizontal = 16.dp).navigationBarsPadding()) {
            Text("ADD TO PLAYLIST", style = MaterialTheme.typography.labelLarge, color = Amber)
            Text(
                if (trackCount == 1) "1 TRACK" else "$trackCount TRACKS",
                style = MaterialTheme.typography.labelSmall, color = Steel
            )
            Spacer(Modifier.height(12.dp))
            HardwareButton(
                onClick = { creating = true },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { tint ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Add, null, tint = tint, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("NEW PLAYLIST", style = MaterialTheme.typography.labelLarge, color = tint)
                }
            }
            Spacer(Modifier.height(8.dp))
            if (playlists.isEmpty()) {
                Text(
                    "No playlists yet — create the first one.",
                    style = MaterialTheme.typography.bodyMedium, color = Steel,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            } else {
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(playlists, key = { it.id }) { p ->
                        Row(
                            Modifier.fillMaxWidth().height(56.dp).clickable { onPick(p) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, null, tint = Amber, modifier = Modifier.size(26.dp))
                            Column(Modifier.padding(start = 14.dp)) {
                                Text(p.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${p.trackCount} TRKS", style = MaterialTheme.typography.labelSmall, color = Steel)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (creating) {
        NameDialog(
            title = "New playlist",
            confirmLabel = "CREATE",
            onDismiss = { creating = false },
            onConfirm = { name -> creating = false; onCreate(name) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    state: SleepTimerState,
    onCountdown: (Int) -> Unit,
    onEndOfTrack: () -> Unit,
    onEndOfPlaylist: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var custom by remember { mutableIntStateOf(20) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Graphite,
        contentColor = OffWhite
    ) {
        Column(Modifier.padding(horizontal = 16.dp).navigationBarsPadding()) {
            Text("SLEEP TIMER", style = MaterialTheme.typography.labelLarge, color = Amber)
            Spacer(Modifier.height(10.dp))

            // LCD status window
            Box(
                Modifier.fillMaxWidth().height(72.dp)
                    .background(Color(0xFF060606), RoundedCornerShape(8.dp))
                    .border(1.dp, GraphiteBorder, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                when (state) {
                    is SleepTimerState.Countdown -> LcdText(formatTime(state.remainingMs), size = 36.sp)
                    SleepTimerState.EndOfTrack -> LcdText("END OF TRACK", size = 20.sp)
                    SleepTimerState.EndOfPlaylist -> LcdText("END OF PLAYLIST", size = 20.sp)
                    SleepTimerState.Off -> LcdText("-- : --", size = 30.sp, color = Steel, glow = false)
                }
            }
            Spacer(Modifier.height(14.dp))

            Text("COUNTDOWN", style = MaterialTheme.typography.labelSmall, color = Steel)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 30, 45, 60).forEach { m ->
                    HardwareButton(
                        onClick = { onCountdown(m); onDismiss() },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { tint -> Text("${m}m", style = MaterialTheme.typography.labelLarge, color = tint) }
                }
            }
            Spacer(Modifier.height(10.dp))

            // custom minute picker
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StepKey("-5") { custom = (custom - 5).coerceAtLeast(1) }
                StepKey("-1") { custom = (custom - 1).coerceAtLeast(1) }
                Box(Modifier.weight(1f).height(48.dp), contentAlignment = Alignment.Center) {
                    LcdText("$custom MIN", size = 20.sp)
                }
                StepKey("+1") { custom = (custom + 1).coerceAtMost(600) }
                StepKey("+5") { custom = (custom + 5).coerceAtMost(600) }
            }
            Spacer(Modifier.height(6.dp))
            HardwareButton(
                onClick = { onCountdown(custom); onDismiss() },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                active = true
            ) { tint -> Text("START $custom MIN", style = MaterialTheme.typography.labelLarge, color = tint) }

            Spacer(Modifier.height(16.dp))
            Text("STOP AT", style = MaterialTheme.typography.labelSmall, color = Steel)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HardwareButton(
                    onClick = { onEndOfTrack(); onDismiss() },
                    modifier = Modifier.weight(1f).height(48.dp),
                    active = state == SleepTimerState.EndOfTrack
                ) { tint -> Text("END OF TRACK", style = MaterialTheme.typography.labelMedium, color = tint) }
                HardwareButton(
                    onClick = { onEndOfPlaylist(); onDismiss() },
                    modifier = Modifier.weight(1f).height(48.dp),
                    active = state == SleepTimerState.EndOfPlaylist
                ) { tint -> Text("END OF PLAYLIST", style = MaterialTheme.typography.labelMedium, color = tint) }
            }

            if (state != SleepTimerState.Off) {
                Spacer(Modifier.height(14.dp))
                HardwareButton(
                    onClick = { onCancel(); onDismiss() },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    accent = Tungsten
                ) { tint ->
                    Text("CANCEL TIMER", style = MaterialTheme.typography.labelLarge, color = if (tint == OffWhite) Tungsten else tint)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun StepKey(label: String, onClick: () -> Unit) {
    HardwareButton(onClick = onClick, modifier = Modifier.size(width = 52.dp, height = 48.dp)) { tint ->
        Text(label, style = MaterialTheme.typography.labelMedium, color = tint)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
    queue: List<QueueItem>,
    currentIndex: Int,
    onJump: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val upNext = remember(queue, currentIndex) {
        // stable, unique keys even when the same track is queued twice
        val seen = HashMap<String, Int>()
        (currentIndex + 1 until queue.size).map { idx ->
            val item = queue[idx]
            val n = (seen[item.mediaId] ?: 0) + 1
            seen[item.mediaId] = n
            Triple(idx, item, "${item.mediaId}#$n")
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Graphite,
        contentColor = OffWhite
    ) {
        Column(Modifier.padding(horizontal = 16.dp).navigationBarsPadding()) {
            Text("UP NEXT", style = MaterialTheme.typography.labelLarge, color = Amber)
            Text(
                if (upNext.isEmpty()) "QUEUE ENDS AFTER THIS TRACK" else "${upNext.size} QUEUED • SWIPE TO REMOVE",
                style = MaterialTheme.typography.labelSmall, color = Steel
            )
            Spacer(Modifier.height(8.dp))
            if (upNext.isEmpty()) {
                Spacer(Modifier.height(40.dp))
            } else {
                LazyColumn(Modifier.heightIn(max = 480.dp)) {
                    items(upNext, key = { it.third }) { (idx, item, _) ->
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { v ->
                                if (v != SwipeToDismissBoxValue.Settled) { onRemove(idx); true } else false
                            }
                        )
                        SwipeToDismissBox(
                            state = dismissState,
                            backgroundContent = { DismissBackground() }
                        ) {
                            Row(
                                Modifier.fillMaxWidth().height(60.dp).background(Graphite).clickable { onJump(idx) },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TrackArt(item.mediaId.toLongOrNull(), Modifier.size(42.dp), sizePx = 96)
                                Column(Modifier.padding(start = 12.dp)) {
                                    Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.artist.uppercase(), style = MaterialTheme.typography.labelSmall, color = Steel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun DismissBackground() {
    Box(
        Modifier.fillMaxSize().background(Tungsten.copy(alpha = 0.28f)).padding(horizontal = 20.dp),
        contentAlignment = Alignment.CenterEnd
    ) {
        Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = Tungsten)
    }
}
