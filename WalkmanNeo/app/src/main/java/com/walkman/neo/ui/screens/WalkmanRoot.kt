package com.walkman.neo.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.walkman.neo.AppContainer
import com.walkman.neo.ui.theme.Amber
import com.walkman.neo.ui.theme.GraphiteHigh
import com.walkman.neo.ui.theme.OffWhite
import com.walkman.neo.ui.theme.PitchBlack
import com.walkman.neo.viewmodel.AppViewModelFactory
import com.walkman.neo.viewmodel.LibraryViewModel
import com.walkman.neo.viewmodel.PlayerViewModel
import kotlinx.coroutines.flow.merge

private sealed interface Detail {
    data class Folder(val path: String) : Detail
    data class PlaylistDetail(val id: Long) : Detail
}

@Composable
fun WalkmanRoot(container: AppContainer) {
    val factory = remember { AppViewModelFactory(container) }
    val libVm: LibraryViewModel = viewModel(factory = factory)
    val playerVm: PlayerViewModel = viewModel(factory = factory)

    val lib by libVm.ui.collectAsState()
    val player by playerVm.player.collectAsState()
    val favorites by playerVm.favoriteIds.collectAsState()

    var detail by remember { mutableStateOf<Detail?>(null) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var addTarget by remember { mutableStateOf<List<Long>?>(null) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        merge(libVm.messages, playerVm.messages).collect { snackbar.showSnackbar(it) }
    }

    BackHandler(enabled = detail != null) { detail = null }
    BackHandler(enabled = detail == null && lib.selection.isNotEmpty()) { libVm.clearSelection() }
    BackHandler(enabled = showNowPlaying) { showNowPlaying = false }

    Box(Modifier.fillMaxSize().background(PitchBlack)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            Box(Modifier.weight(1f)) {
                when (val d = detail) {
                    null -> LibraryScreen(
                        state = lib, player = player, libVm = libVm, playerVm = playerVm,
                        onOpenFolder = { detail = Detail.Folder(it) },
                        onOpenPlaylist = { detail = Detail.PlaylistDetail(it) },
                        onAddToPlaylist = { addTarget = it }
                    )
                    is Detail.Folder -> FolderDetailScreen(
                        folder = lib.folders.firstOrNull { it.path == d.path },
                        state = lib, player = player, libVm = libVm, playerVm = playerVm,
                        onBack = { detail = null },
                        onAddToPlaylist = { addTarget = it }
                    )
                    is Detail.PlaylistDetail -> PlaylistDetailScreen(
                        playlist = lib.allPlaylists.firstOrNull { it.id == d.id },
                        state = lib, player = player, libVm = libVm, playerVm = playerVm,
                        onBack = { detail = null }
                    )
                }
            }
            if (player.hasMedia) {
                MiniPlayer(
                    player = player,
                    isFavorite = player.trackId?.let { it in favorites } ?: false,
                    positionFlow = playerVm.positionMs,
                    onOpen = { showNowPlaying = true },
                    onToggleFavorite = { player.trackId?.let(playerVm::toggleFavorite) },
                    onPlayPause = playerVm::togglePlayPause,
                    onNext = playerVm::next
                )
            }
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars).background(if (player.hasMedia) com.walkman.neo.ui.theme.Graphite else PitchBlack))
        }

        AnimatedVisibility(
            visible = showNowPlaying,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            NowPlayingScreen(
                playerVm = playerVm,
                onClose = { showNowPlaying = false },
                onAddToPlaylist = { addTarget = it }
            )
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = if (player.hasMedia && !showNowPlaying) 80.dp else 16.dp)
        ) { data ->
            Snackbar(data, containerColor = GraphiteHigh, contentColor = OffWhite, actionColor = Amber)
        }
    }

    addTarget?.let { ids ->
        AddToPlaylistSheet(
            trackCount = ids.size,
            playlists = lib.allPlaylists,
            onPick = { p -> libVm.addToPlaylist(p, ids); addTarget = null },
            onCreate = { name -> libVm.createPlaylist(name, ids); addTarget = null },
            onDismiss = { addTarget = null }
        )
    }
}
