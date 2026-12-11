package com.walkman.neo.data.repository

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.walkman.neo.data.db.AppDatabase
import com.walkman.neo.data.db.ExcludedFolderEntity
import com.walkman.neo.data.db.PlaylistEntity
import com.walkman.neo.data.prefs.AppSettings
import com.walkman.neo.data.scanner.Mp3Scanner
import com.walkman.neo.domain.model.AddResult
import com.walkman.neo.domain.model.Playlist
import com.walkman.neo.domain.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class LibraryRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val scanner: Mp3Scanner,
    private val settings: AppSettings
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val scanMutex = Mutex()
    private var debounceJob: Job? = null
    private var started = false

    private val _tracks = MutableStateFlow<List<Track>>(emptyList())
    val tracks: StateFlow<List<Track>> = _tracks.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _scanning.asStateFlow()

    val favoriteIds: Flow<Set<Long>> = db.favoriteDao().observeIds().map { it.toSet() }
    val playCounts: Flow<Map<Long, Int>> = db.playCountDao().observeAll().map { list -> list.associate { it.trackId to it.count } }
    val hiddenFolders: Flow<Set<String>> = db.excludedFolderDao().observePaths().map { it.toSet() }
    val playlists: Flow<List<Playlist>> = db.playlistDao().observeSummaries()
        .map { list -> list.map { Playlist(it.id, it.name, it.trackCount) } }

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = scheduleRefresh()
    }

    /** Safe to call repeatedly; registers the MediaStore observer once and scans. */
    fun start() {
        if (!started) {
            started = true
            context.contentResolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, observer
            )
        }
        refresh()
    }

    fun refresh() {
        scope.launch { scanNow() }
    }

    private fun scheduleRefresh() {
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(800)
            scanNow()
        }
    }

    private suspend fun scanNow() = scanMutex.withLock {
        _scanning.value = true
        try {
            _tracks.value = scanner.scan(settings.filterShortAudio.value)
        } catch (_: SecurityException) {
            _tracks.value = emptyList()
        } catch (_: Exception) {
            // keep previous list on transient provider errors
        } finally {
            _scanning.value = false
        }
    }

    // ---- Favorites -------------------------------------------------------------------------
    suspend fun toggleFavorite(trackId: Long): Boolean =
        db.favoriteDao().toggle(trackId, System.currentTimeMillis())

    suspend fun addFavorites(trackIds: List<Long>) =
        db.favoriteDao().setAll(trackIds, System.currentTimeMillis())

    // ---- Playlists -------------------------------------------------------------------------
    suspend fun createPlaylist(name: String): Long =
        db.playlistDao().insertPlaylist(PlaylistEntity(name = name.trim(), createdAt = System.currentTimeMillis()))

    suspend fun renamePlaylist(id: Long, name: String) = db.playlistDao().rename(id, name.trim())

    suspend fun deletePlaylist(id: Long) = db.playlistDao().delete(id)

    suspend fun addToPlaylist(playlistId: Long, trackIds: List<Long>): AddResult {
        val (added, dup) = db.playlistDao().addTracks(playlistId, trackIds, System.currentTimeMillis())
        return AddResult(added, dup)
    }

    suspend fun removeFromPlaylist(playlistId: Long, trackId: Long) =
        db.playlistDao().removeTrack(playlistId, trackId)

    suspend fun reorderPlaylist(playlistId: Long, orderedIds: List<Long>) =
        db.playlistDao().reorder(playlistId, orderedIds)

    fun observePlaylistTracks(playlistId: Long): Flow<List<Track>> =
        combine(db.playlistDao().observeTrackIds(playlistId), tracks) { ids, all ->
            val byId = all.associateBy { it.id }
            ids.mapNotNull { byId[it] }
        }

    // ---- Folder rules ----------------------------------------------------------------------
    suspend fun hideFolder(path: String) = db.excludedFolderDao().insert(ExcludedFolderEntity(path))
    suspend fun unhideFolder(path: String) = db.excludedFolderDao().delete(path)

    // ---- Play counts -----------------------------------------------------------------------
    suspend fun incrementPlayCount(trackId: Long) =
        db.playCountDao().increment(trackId, System.currentTimeMillis())
}
