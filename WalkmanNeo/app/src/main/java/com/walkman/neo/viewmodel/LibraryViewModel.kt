package com.walkman.neo.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.walkman.neo.AppContainer
import com.walkman.neo.domain.model.FolderItem
import com.walkman.neo.domain.model.LibraryTab
import com.walkman.neo.domain.model.Playlist
import com.walkman.neo.domain.model.SortOption
import com.walkman.neo.domain.model.Track
import com.walkman.neo.domain.usecase.AddTracksToPlaylistUseCase
import com.walkman.neo.domain.usecase.BuildFolders
import com.walkman.neo.domain.usecase.FilterSortTracks
import com.walkman.neo.domain.usecase.ObserveLibraryUseCase
import com.walkman.neo.domain.usecase.ReorderPlaylistUseCase
import com.walkman.neo.domain.usecase.ToggleFavoriteUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryUiState(
    val tab: LibraryTab = LibraryTab.TRACKS,
    val query: String = "",
    val sort: SortOption = SortOption.TITLE_ASC,
    val selection: Set<Long> = emptySet(),
    val tracks: List<Track> = emptyList(),
    val favorites: List<Track> = emptyList(),
    val favoriteIds: Set<Long> = emptySet(),
    val folders: List<FolderItem> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val allPlaylists: List<Playlist> = emptyList(),
    val hiddenFolders: List<String> = emptyList(),
    val totalTracks: Int = 0,
    val isScanning: Boolean = false,
    val filterShortAudio: Boolean = true
)

private data class UiInputs(
    val tab: LibraryTab,
    val query: String,
    val sort: SortOption,
    val selection: Set<Long>
)

class LibraryViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.repository
    private val settings = container.settings

    private val toggleFavoriteUseCase = ToggleFavoriteUseCase(repo)
    private val addToPlaylistUseCase = AddTracksToPlaylistUseCase(repo)
    private val reorderUseCase = ReorderPlaylistUseCase(repo)

    private val tab = MutableStateFlow(LibraryTab.TRACKS)
    private val query = MutableStateFlow("")
    private val selection = MutableStateFlow<Set<Long>>(emptySet())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val snapshot = ObserveLibraryUseCase(repo)()

    private val inputs = combine(tab, query, settings.sort, selection) { t, q, s, sel ->
        UiInputs(t, q, s, sel)
    }

    val ui: StateFlow<LibraryUiState> = combine(
        snapshot, inputs, repo.isScanning, settings.filterShortAudio
    ) { snap, input, scanning, filterShort ->
        val sorted = FilterSortTracks(snap.tracks, input.query, input.sort, snap.playCounts)
        LibraryUiState(
            tab = input.tab,
            query = input.query,
            sort = input.sort,
            selection = input.selection,
            tracks = sorted,
            favorites = sorted.filter { it.id in snap.favoriteIds },
            favoriteIds = snap.favoriteIds,
            folders = BuildFolders(sorted),
            playlists = if (input.query.isBlank()) snap.playlists
            else snap.playlists.filter { it.name.contains(input.query.trim(), ignoreCase = true) },
            allPlaylists = snap.playlists,
            hiddenFolders = snap.hiddenFolders.sorted(),
            totalTracks = snap.tracks.size,
            isScanning = scanning,
            filterShortAudio = filterShort
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    // ---- UI input ---------------------------------------------------------------------------
    fun setTab(value: LibraryTab) { tab.value = value; selection.value = emptySet() }
    fun setQuery(value: String) { query.value = value }
    fun setSort(value: SortOption) = settings.setSort(value)

    fun toggleSelect(id: Long) = selection.update { if (id in it) it - id else it + id }
    fun clearSelection() { selection.value = emptySet() }

    // ---- Favorites --------------------------------------------------------------------------
    fun toggleFavorite(id: Long) {
        viewModelScope.launch { toggleFavoriteUseCase(id) }
    }

    fun favoriteSelection() {
        val ids = selection.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repo.addFavorites(ids)
            _messages.tryEmit("Added ${ids.size} to favorites")
        }
        clearSelection()
    }

    // ---- Playlists --------------------------------------------------------------------------
    fun playlistTracks(id: Long): Flow<List<Track>> = repo.observePlaylistTracks(id)

    fun createPlaylist(name: String, thenAdd: List<Long> = emptyList()) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repo.createPlaylist(name)
            if (thenAdd.isNotEmpty()) reportAdd(name.trim(), addToPlaylistUseCase(id, thenAdd))
        }
    }

    fun renamePlaylist(id: Long, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repo.renamePlaylist(id, name) }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch { repo.deletePlaylist(id) }
    }

    fun addToPlaylist(playlist: Playlist, trackIds: List<Long>) {
        viewModelScope.launch { reportAdd(playlist.name, addToPlaylistUseCase(playlist.id, trackIds)) }
        clearSelection()
    }

    private fun reportAdd(name: String, r: com.walkman.neo.domain.model.AddResult) {
        val msg = when {
            r.added == 0 && r.duplicates > 0 ->
                if (r.duplicates == 1) "⚠ Already in “$name” — duplicate skipped"
                else "⚠ All ${r.duplicates} tracks already in “$name”"
            r.duplicates > 0 -> "Added ${r.added} to “$name” • ${r.duplicates} duplicate(s) skipped"
            else -> "Added ${r.added} to “$name”"
        }
        _messages.tryEmit(msg)
    }

    fun removeFromPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch { repo.removeFromPlaylist(playlistId, trackId) }
    }

    fun reorderPlaylist(playlistId: Long, orderedIds: List<Long>) {
        viewModelScope.launch { reorderUseCase(playlistId, orderedIds) }
    }

    // ---- Folders / settings -----------------------------------------------------------------
    fun hideFolder(path: String) {
        viewModelScope.launch {
            repo.hideFolder(path)
            _messages.tryEmit("Folder hidden: $path")
        }
    }

    fun unhideFolder(path: String) {
        viewModelScope.launch { repo.unhideFolder(path) }
    }

    fun setFilterShortAudio(value: Boolean) {
        settings.setFilterShortAudio(value)
        repo.refresh()
    }

    fun rescan() = repo.refresh()
}
