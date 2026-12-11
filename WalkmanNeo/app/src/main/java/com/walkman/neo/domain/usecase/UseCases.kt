package com.walkman.neo.domain.usecase

import com.walkman.neo.data.repository.LibraryRepository
import com.walkman.neo.domain.model.AddResult
import com.walkman.neo.domain.model.FolderItem
import com.walkman.neo.domain.model.LibrarySnapshot
import com.walkman.neo.domain.model.SortOption
import com.walkman.neo.domain.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Combines every persisted + scanned source into one snapshot (hidden folders already removed). */
class ObserveLibraryUseCase(private val repo: LibraryRepository) {
    operator fun invoke(): Flow<LibrarySnapshot> = combine(
        repo.tracks, repo.favoriteIds, repo.playCounts, repo.hiddenFolders, repo.playlists
    ) { tracks, favs, counts, hidden, playlists ->
        LibrarySnapshot(
            tracks = tracks.filter { it.folderPath !in hidden },
            favoriteIds = favs,
            playCounts = counts,
            hiddenFolders = hidden,
            playlists = playlists
        )
    }
}

class ToggleFavoriteUseCase(private val repo: LibraryRepository) {
    suspend operator fun invoke(trackId: Long): Boolean = repo.toggleFavorite(trackId)
}

class AddTracksToPlaylistUseCase(private val repo: LibraryRepository) {
    suspend operator fun invoke(playlistId: Long, trackIds: List<Long>): AddResult =
        repo.addToPlaylist(playlistId, trackIds)
}

class ReorderPlaylistUseCase(private val repo: LibraryRepository) {
    suspend operator fun invoke(playlistId: Long, orderedIds: List<Long>) =
        repo.reorderPlaylist(playlistId, orderedIds)
}

/** Real-time search (title, artist, album, folder, file name) + multi-criteria sorting. */
object FilterSortTracks {
    operator fun invoke(
        tracks: List<Track>,
        query: String,
        sort: SortOption,
        playCounts: Map<Long, Int>
    ): List<Track> {
        val q = query.trim().lowercase()
        val filtered = if (q.isEmpty()) tracks else tracks.filter { t ->
            t.title.lowercase().contains(q) ||
                t.artist.lowercase().contains(q) ||
                t.album.lowercase().contains(q) ||
                t.folderPath.lowercase().contains(q) ||
                t.displayName.lowercase().contains(q)
        }
        return when (sort) {
            SortOption.TITLE_ASC -> filtered.sortedBy { it.title.lowercase() }
            SortOption.TITLE_DESC -> filtered.sortedByDescending { it.title.lowercase() }
            SortOption.DATE_NEWEST -> filtered.sortedByDescending { it.dateAddedSec }
            SortOption.DATE_OLDEST -> filtered.sortedBy { it.dateAddedSec }
            SortOption.DURATION_LONGEST -> filtered.sortedByDescending { it.durationMs }
            SortOption.DURATION_SHORTEST -> filtered.sortedBy { it.durationMs }
            SortOption.ARTIST -> filtered.sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
            SortOption.MOST_PLAYED -> filtered.sortedWith(
                compareByDescending<Track> { playCounts[it.id] ?: 0 }.thenBy { it.title.lowercase() }
            )
        }
    }
}

object BuildFolders {
    /** [sortedTracks] must already be filtered + sorted; folder order follows folder name. */
    operator fun invoke(sortedTracks: List<Track>): List<FolderItem> {
        return sortedTracks.groupBy { it.folderPath }
            .map { (path, list) ->
                val name = if (path == "/") "/ (root)" else path.substringAfterLast('/')
                FolderItem(path, name, list)
            }
            .sortedBy { it.path.lowercase() }
    }
}
