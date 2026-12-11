package com.walkman.neo.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.walkman.neo.AppContainer
import com.walkman.neo.data.scanner.Mp3TechInfoReader
import com.walkman.neo.domain.model.Playlist
import com.walkman.neo.domain.model.SleepTimerState
import com.walkman.neo.domain.model.TechInfo
import com.walkman.neo.domain.model.Track
import com.walkman.neo.domain.usecase.AddTracksToPlaylistUseCase
import com.walkman.neo.domain.usecase.ToggleFavoriteUseCase
import com.walkman.neo.playback.PlayerState
import com.walkman.neo.util.audioUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PlayerViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.repository
    private val controller = container.playerController
    private val toggleFavoriteUseCase = ToggleFavoriteUseCase(repo)
    private val addToPlaylistUseCase = AddTracksToPlaylistUseCase(repo)

    val player: StateFlow<PlayerState> = controller.state
    val positionMs: StateFlow<Long> = controller.positionMs
    val sleepTimer: StateFlow<SleepTimerState> = container.sleepTimer.state

    val tracksById: StateFlow<Map<Long, Track>> = repo.tracks
        .map { list -> list.associateBy { it.id } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val favoriteIds: StateFlow<Set<Long>> = repo.favoriteIds
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val playlists: StateFlow<List<Playlist>> = repo.playlists
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val techInfo: StateFlow<TechInfo?> = controller.state
        .map { it.trackId }
        .distinctUntilChanged()
        .mapLatest { id ->
            if (id == null) null
            else withContext(Dispatchers.IO) { Mp3TechInfoReader.read(container.app, audioUri(id)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    // ---- Transport --------------------------------------------------------------------------
    fun playTracks(tracks: List<Track>, start: Int = 0) = controller.playTracks(tracks, start)
    fun shuffleTracks(tracks: List<Track>) = controller.playTracks(tracks, 0, forceShuffle = true)
    fun playNext(track: Track) {
        controller.playNext(track)
        _messages.tryEmit("Playing next: ${track.title}")
    }
    fun addToQueue(tracks: List<Track>) {
        controller.addToQueue(tracks)
        _messages.tryEmit(if (tracks.size == 1) "Added to queue" else "Added ${tracks.size} to queue")
    }
    fun togglePlayPause() = controller.togglePlayPause()
    fun next() = controller.next()
    fun previous() = controller.previous()
    fun stop() = controller.stop()
    fun seekTo(ms: Long) = controller.seekTo(ms)
    fun cycleRepeat() = controller.cycleRepeat()
    fun toggleShuffle() = controller.toggleShuffle()
    fun skipTo(index: Int) = controller.skipTo(index)
    fun removeFromQueue(index: Int) = controller.removeFromQueue(index)

    // ---- Favorites / playlists --------------------------------------------------------------
    fun toggleFavorite(id: Long) {
        viewModelScope.launch { toggleFavoriteUseCase(id) }
    }

    fun addToPlaylist(playlist: Playlist, ids: List<Long>) {
        viewModelScope.launch {
            val r = addToPlaylistUseCase(playlist.id, ids)
            _messages.tryEmit(
                when {
                    r.added == 0 && r.duplicates > 0 -> "⚠ Already in “${playlist.name}” — duplicate skipped"
                    r.duplicates > 0 -> "Added ${r.added} to “${playlist.name}” • ${r.duplicates} duplicate(s) skipped"
                    else -> "Added ${r.added} to “${playlist.name}”"
                }
            )
        }
    }

    fun createPlaylistAndAdd(name: String, ids: List<Long>) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repo.createPlaylist(name)
            val r = addToPlaylistUseCase(id, ids)
            _messages.tryEmit("Added ${r.added} to “${name.trim()}”")
        }
    }

    // ---- Sleep timer ------------------------------------------------------------------------
    fun startSleepCountdown(minutes: Int) = container.sleepTimer.startCountdown(minutes)
    fun startSleepEndOfTrack() = container.sleepTimer.startEndOfTrack()
    fun startSleepEndOfPlaylist() = container.sleepTimer.startEndOfPlaylist()
    fun cancelSleepTimer() = container.sleepTimer.cancel()
}
