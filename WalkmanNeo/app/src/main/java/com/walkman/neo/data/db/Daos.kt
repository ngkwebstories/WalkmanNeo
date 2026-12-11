package com.walkman.neo.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class FavoriteDao {
    @Query("SELECT trackId FROM favorites")
    abstract fun observeIds(): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insert(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE trackId = :trackId")
    abstract suspend fun delete(trackId: Long)

    @Query("SELECT COUNT(*) FROM favorites WHERE trackId = :trackId")
    abstract suspend fun count(trackId: Long): Int

    /** Returns the new favorite state. */
    @Transaction
    open suspend fun toggle(trackId: Long, now: Long): Boolean {
        return if (count(trackId) > 0) {
            delete(trackId)
            false
        } else {
            insert(FavoriteEntity(trackId, now))
            true
        }
    }

    @Transaction
    open suspend fun setAll(trackIds: List<Long>, now: Long) {
        trackIds.forEach { insert(FavoriteEntity(it, now)) }
    }
}

@Dao
abstract class PlaylistDao {
    @Query(
        "SELECT p.id AS id, p.name AS name, COUNT(pt.id) AS trackCount " +
            "FROM playlists p LEFT JOIN playlist_tracks pt ON pt.playlistId = p.id " +
            "GROUP BY p.id ORDER BY p.createdAt DESC"
    )
    abstract fun observeSummaries(): Flow<List<PlaylistSummary>>

    @Query("SELECT trackId FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC, id ASC")
    abstract fun observeTrackIds(playlistId: Long): Flow<List<Long>>

    @Insert
    abstract suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :id")
    abstract suspend fun rename(id: Long, name: String)

    @Query("DELETE FROM playlists WHERE id = :id")
    abstract suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    abstract suspend fun countTrack(playlistId: Long, trackId: Long): Int

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_tracks WHERE playlistId = :playlistId")
    abstract suspend fun maxPosition(playlistId: Long): Int

    @Insert
    abstract suspend fun insertTrack(entity: PlaylistTrackEntity): Long

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    abstract suspend fun removeTrack(playlistId: Long, trackId: Long)

    @Query("UPDATE playlist_tracks SET position = :position WHERE playlistId = :playlistId AND trackId = :trackId")
    abstract suspend fun setPosition(playlistId: Long, trackId: Long, position: Int)

    /** Returns (added, duplicates). Duplicate tracks are never inserted twice. */
    @Transaction
    open suspend fun addTracks(playlistId: Long, trackIds: List<Long>, now: Long): Pair<Int, Int> {
        var added = 0
        var duplicates = 0
        var position = maxPosition(playlistId) + 1
        for (id in trackIds.distinct()) {
            if (countTrack(playlistId, id) > 0) {
                duplicates++
            } else {
                insertTrack(PlaylistTrackEntity(playlistId = playlistId, trackId = id, position = position++, addedAt = now))
                added++
            }
        }
        return added to duplicates
    }

    @Transaction
    open suspend fun reorder(playlistId: Long, orderedTrackIds: List<Long>) {
        orderedTrackIds.forEachIndexed { index, id -> setPosition(playlistId, id, index) }
    }
}

@Dao
abstract class PlayCountDao {
    @Query("SELECT * FROM play_counts")
    abstract fun observeAll(): Flow<List<PlayCountEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertIgnore(entity: PlayCountEntity): Long

    @Query("UPDATE play_counts SET count = count + 1, lastPlayedAt = :now WHERE trackId = :trackId")
    abstract suspend fun bump(trackId: Long, now: Long)

    @Transaction
    open suspend fun increment(trackId: Long, now: Long) {
        insertIgnore(PlayCountEntity(trackId, 0, now))
        bump(trackId, now)
    }
}

@Dao
interface ExcludedFolderDao {
    @Query("SELECT path FROM excluded_folders")
    fun observePaths(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ExcludedFolderEntity)

    @Query("DELETE FROM excluded_folders WHERE path = :path")
    suspend fun delete(path: String)
}
