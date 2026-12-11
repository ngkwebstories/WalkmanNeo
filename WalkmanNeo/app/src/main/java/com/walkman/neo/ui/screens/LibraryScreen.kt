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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.walkman.neo.domain.model.FolderItem
import com.walkman.neo.domain.model.LibraryTab
import com.walkman.neo.domain.model.Playlist
import com.walkman.neo.domain.model.SortOption
import com.walkman.neo.domain.model.Track
import com.walkman.neo.playback.PlayerState
import com.walkman.neo.ui.components.LcdText
import com.walkman.neo.ui.components.TrackRow
import com.walkman.neo.ui.theme.Amber
import com.walkman.neo.ui.theme.Graphite
import com.walkman.neo.ui.theme.GraphiteBorder
import com.walkman.neo.ui.theme.MonoFamily
import com.walkman.neo.ui.theme.OffWhite
import com.walkman.neo.ui.theme.Steel
import com.walkman.neo.ui.theme.Tungsten
import com.walkman.neo.util.formatTime
import com.walkman.neo.viewmodel.LibraryUiState
import com.walkman.neo.viewmodel.LibraryViewModel
import com.walkman.neo.viewmodel.PlayerViewModel

@Composable
fun LibraryScreen(
    state: LibraryUiState,
    player: PlayerState,
    libVm: LibraryViewModel,
    playerVm: PlayerViewModel,
    onOpenFolder: (String) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onAddToPlaylist: (List<Long>) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var showSettings by remember { mutableStateOf(false) }

    Column(modifier.fillMaxSize()) {
        if (state.selection.isNotEmpty()) {
            SelectionBar(
                count = state.selection.size,
                onClose = libVm::clearSelection,
                onPlay = {
                    val picked = state.tracks.filter { it.id in state.selection }
                    playerVm.playTracks(picked, 0)
                    libVm.clearSelection()
                },
                onFavorite = libVm::favoriteSelection,
                onAddToPlaylist = { onAddToPlaylist(state.selection.toList()) }
            )
        } else {
            HeaderBar(
                totalTracks = state.totalTracks,
                sort = state.sort,
                onSort = libVm::setSort,
                onSettings = { showSettings = true }
            )
        }
        SearchField(state.query, libVm::setQuery)
        Spacer(Modifier.height(10.dp))
        TabStrip(state.tab, libVm::setTab)
        Spacer(Modifier.height(4.dp))

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (state.tab) {
                LibraryTab.TRACKS -> TrackList(
                    tracks = state.tracks, state = state, player = player, libVm = libVm, playerVm = playerVm,
                    onAddToPlaylist = onAddToPlaylist, haptic = haptic, emptyText = emptyTrackText(state)
                )
                LibraryTab.FAVORITES -> TrackList(
                    tracks = state.favorites, state = state, player = player, libVm = libVm, playerVm = playerVm,
                    onAddToPlaylist = onAddToPlaylist, haptic = haptic,
                    emptyText = if (state.query.isBlank()) "No favorites yet.\nTap the heart on any track." else "No favorites match “${state.query}”."
                )
                LibraryTab.FOLDERS -> FolderList(state.folders, playerVm, libVm, onOpenFolder)
                LibraryTab.PLAYLISTS -> PlaylistList(state.playlists, libVm, onOpenPlaylist)
            }
        }
    }

    if (showSettings) {
        SettingsDialog(
            filterShort = state.filterShortAudio,
            hidden = state.hiddenFolders,
            onFilterShort = libVm::setFilterShortAudio,
            onUnhide = libVm::unhideFolder,
            onRescan = libVm::rescan,
            onDismiss = { showSettings = false }
        )
    }
}

private fun emptyTrackText(state: LibraryUiState): String = when {
    state.isScanning && state.totalTracks == 0 -> "SCANNING FOR MP3 FILES…"
    state.query.isNotBlank() -> "No tracks match “${state.query}”."
    else -> "No MP3 files found.\nOnly .mp3 (audio/mpeg) files are indexed."
}

// ---- Header ---------------------------------------------------------------------------------

@Composable
private fun HeaderBar(totalTracks: Int, sort: SortOption, onSort: (SortOption) -> Unit, onSettings: () -> Unit) {
    var sortOpen by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("WALKMAN", style = MaterialTheme.typography.displaySmall, color = OffWhite)
                Spacer(Modifier.width(8.dp))
                Text("NEO", style = MaterialTheme.typography.labelLarge, color = Amber, modifier = Modifier.padding(bottom = 6.dp))
            }
            LcdText("$totalTracks MP3 TRACKS", size = 11.sp)
        }
        Box {
            IconButton(onClick = { sortOpen = true }) {
                Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort", tint = OffWhite)
            }
            DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }) {
                SortOption.entries.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(option.label, color = if (option == sort) Amber else OffWhite)
                        },
                        trailingIcon = {
                            if (option == sort) Icon(Icons.Rounded.Check, null, tint = Amber, modifier = Modifier.size(18.dp))
                        },
                        onClick = { sortOpen = false; onSort(option) }
                    )
                }
            }
        }
        IconButton(onClick = onSettings) {
            Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = OffWhite)
        }
    }
}

@Composable
private fun SelectionBar(
    count: Int,
    onClose: () -> Unit,
    onPlay: () -> Unit,
    onFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Cancel selection", tint = OffWhite) }
        LcdText("$count SELECTED", modifier = Modifier.weight(1f), size = 16.sp)
        IconButton(onClick = onPlay) { Icon(Icons.Rounded.PlayArrow, "Play selected", tint = Amber) }
        IconButton(onClick = onFavorite) { Icon(Icons.Rounded.Favorite, "Favorite selected", tint = Tungsten) }
        IconButton(onClick = onAddToPlaylist) { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist", tint = OffWhite) }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .height(44.dp)
            .background(Graphite, shape)
            .border(1.dp, GraphiteBorder, shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Search, null, tint = Steel, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text("Search title, artist, album, folder", color = Steel, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            }
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = OffWhite, fontSize = 14.sp, fontFamily = MonoFamily),
                cursorBrush = SolidColor(Amber),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onChange("") }, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.Close, "Clear search", tint = Steel, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun TabStrip(selected: LibraryTab, onSelect: (LibraryTab) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .height(40.dp)
            .background(Graphite, shape)
            .border(1.dp, GraphiteBorder, shape)
    ) {
        LibraryTab.entries.forEach { tab ->
            val isSel = tab == selected
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(tab)
                    }
                    .drawBehind {
                        if (isSel) {
                            drawLine(
                                Amber,
                                Offset(10.dp.toPx(), size.height - 2.dp.toPx()),
                                Offset(size.width - 10.dp.toPx(), size.height - 2.dp.toPx()),
                                strokeWidth = 2.dp.toPx()
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    tab.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isSel) Amber else Steel,
                    maxLines = 1
                )
            }
        }
    }
}

// ---- Tracks / Favorites ---------------------------------------------------------------------

@Composable
private fun TrackList(
    tracks: List<Track>,
    state: LibraryUiState,
    player: PlayerState,
    libVm: LibraryViewModel,
    playerVm: PlayerViewModel,
    onAddToPlaylist: (List<Long>) -> Unit,
    haptic: androidx.compose.ui.hapticfeedback.HapticFeedback,
    emptyText: String
) {
    if (tracks.isEmpty()) {
        EmptyState(emptyText)
        return
    }
    val selectionMode = state.selection.isNotEmpty()
    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "actions") {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                KeyLabelButton("PLAY ALL", Icons.Rounded.PlayArrow, onClick = { playerVm.playTracks(tracks, 0) })
                KeyLabelButton("SHUFFLE", Icons.Rounded.Shuffle, onClick = { playerVm.shuffleTracks(tracks) })
                Spacer(Modifier.weight(1f))
                LcdText("${tracks.size}", size = 14.sp)
            }
        }
        items(tracks, key = { it.id }) { track ->
            TrackRow(
                track = track,
                isCurrent = player.mediaId == track.mediaId,
                isFavorite = track.id in state.favoriteIds,
                selected = track.id in state.selection,
                selectionMode = selectionMode,
                onClick = { playerVm.playTracks(tracks, tracks.indexOf(track)) },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    libVm.toggleSelect(track.id)
                },
                onToggleFavorite = { libVm.toggleFavorite(track.id) },
                onPlayNext = { playerVm.playNext(track) },
                onAddToQueue = { playerVm.addToQueue(listOf(track)) },
                onAddToPlaylist = { onAddToPlaylist(listOf(track.id)) },
                onSelect = { libVm.toggleSelect(track.id) }
            )
        }
        item(key = "bottomSpace") { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun EmptyState(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = Steel,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

// ---- Folders --------------------------------------------------------------------------------

@Composable
private fun FolderList(
    folders: List<FolderItem>,
    playerVm: PlayerViewModel,
    libVm: LibraryViewModel,
    onOpenFolder: (String) -> Unit
) {
    if (folders.isEmpty()) {
        EmptyState("No folders with MP3 files.")
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        items(folders, key = { it.path }) { folder ->
            var menuOpen by remember { mutableStateOf(false) }
            Row(
                Modifier.fillMaxWidth().height(72.dp).clickable { onOpenFolder(folder.path) }.padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(46.dp).background(Graphite, RoundedCornerShape(8.dp)).border(1.dp, GraphiteBorder, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.Folder, null, tint = Amber) }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(folder.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(folder.path, style = MaterialTheme.typography.labelSmall, color = Steel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    LcdText("${folder.trackCount} TRKS • ${formatTime(folder.totalDurationMs)}", size = 11.sp, glow = false)
                }
                IconButton(onClick = { playerVm.playTracks(folder.tracks, 0) }) {
                    Icon(Icons.Rounded.PlayArrow, "Play folder", tint = Amber)
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Rounded.MoreVert, "More", tint = Steel) }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("Play folder") }, onClick = { menuOpen = false; playerVm.playTracks(folder.tracks, 0) })
                        DropdownMenuItem(text = { Text("Shuffle folder") }, onClick = { menuOpen = false; playerVm.shuffleTracks(folder.tracks) })
                        DropdownMenuItem(text = { Text("Add to queue") }, onClick = { menuOpen = false; playerVm.addToQueue(folder.tracks) })
                        DropdownMenuItem(text = { Text("Hide folder") }, onClick = { menuOpen = false; libVm.hideFolder(folder.path) })
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

// ---- Playlists ------------------------------------------------------------------------------

@Composable
private fun PlaylistList(
    playlists: List<Playlist>,
    libVm: LibraryViewModel,
    onOpenPlaylist: (Long) -> Unit
) {
    var creating by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Playlist?>(null) }
    var deleting by remember { mutableStateOf<Playlist?>(null) }

    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "new") {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                KeyLabelButton("NEW PLAYLIST", Icons.Rounded.Add, onClick = { creating = true })
            }
        }
        if (playlists.isEmpty()) {
            item(key = "empty") { Box(Modifier.fillParentMaxHeightCompat()) { EmptyState("No playlists yet.") } }
        }
        items(playlists, key = { it.id }) { p ->
            var menuOpen by remember { mutableStateOf(false) }
            Row(
                Modifier.fillMaxWidth().height(68.dp).clickable { onOpenPlaylist(p.id) }.padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(46.dp).background(Graphite, RoundedCornerShape(8.dp)).border(1.dp, GraphiteBorder, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, null, tint = Amber) }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(p.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    LcdText("${p.trackCount} TRKS", size = 11.sp, glow = false)
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Rounded.MoreVert, "More", tint = Steel) }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Rename") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                            onClick = { menuOpen = false; renaming = p }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete") },
                            leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                            onClick = { menuOpen = false; deleting = p }
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (creating) {
        NameDialog("New playlist", "", "CREATE", { creating = false }) { name ->
            creating = false
            libVm.createPlaylist(name)
        }
    }
    renaming?.let { p ->
        NameDialog("Rename playlist", p.name, "SAVE", { renaming = null }) { name ->
            renaming = null
            libVm.renamePlaylist(p.id, name)
        }
    }
    deleting?.let { p ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            containerColor = Graphite,
            title = { Text("Delete “${p.name}”?", color = OffWhite) },
            text = { Text("The playlist is removed. Your MP3 files are not touched.", color = Steel) },
            confirmButton = {
                TextButton(onClick = { deleting = null; libVm.deletePlaylist(p.id) }) { Text("DELETE", color = Tungsten) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("CANCEL", color = Steel) } }
        )
    }
}

// Small helper: a fixed-height empty slot inside a LazyColumn.
private fun Modifier.fillParentMaxHeightCompat(): Modifier = this.fillMaxWidth().height(260.dp)

// ---- Settings -------------------------------------------------------------------------------

@Composable
private fun SettingsDialog(
    filterShort: Boolean,
    hidden: List<String>,
    onFilterShort: (Boolean) -> Unit,
    onUnhide: (String) -> Unit,
    onRescan: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Graphite,
        titleContentColor = OffWhite,
        title = { Text("SETTINGS", style = MaterialTheme.typography.labelLarge, color = Amber) },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Ignore short audio", color = OffWhite, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Hides MP3s under 15 s plus call-recording & WhatsApp voice-note folders.",
                            color = Steel, style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(
                        checked = filterShort,
                        onCheckedChange = onFilterShort,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black, checkedTrackColor = Amber,
                            uncheckedThumbColor = Steel, uncheckedTrackColor = Color(0xFF0B0B0D),
                            uncheckedBorderColor = GraphiteBorder
                        )
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text("HIDDEN FOLDERS", style = MaterialTheme.typography.labelSmall, color = Steel)
                Spacer(Modifier.height(6.dp))
                if (hidden.isEmpty()) {
                    Text("None", color = Steel, style = MaterialTheme.typography.bodySmall)
                } else {
                    hidden.forEach { path ->
                        Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.VisibilityOff, null, tint = Steel, modifier = Modifier.size(18.dp))
                            Text(
                                path, Modifier.weight(1f).padding(horizontal = 8.dp),
                                color = OffWhite, style = MaterialTheme.typography.labelMedium,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            TextButton(onClick = { onUnhide(path) }) { Text("SHOW", color = Amber) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("DONE", color = Amber) } },
        dismissButton = { TextButton(onClick = onRescan) { Text("RESCAN", color = Steel) } }
    )
}
