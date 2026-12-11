package com.walkman.neo.domain.model

data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val dateAddedSec: Long,
    /** Human readable folder, e.g. "/Music/Malayalam". */
    val folderPath: String,
    val displayName: String,
    val sizeBytes: Long
) {
    val mediaId: String get() = id.toString()
}

data class FolderItem(
    val path: String,
    val name: String,
    val tracks: List<Track>
) {
    val trackCount: Int get() = tracks.size
    val totalDurationMs: Long get() = tracks.sumOf { it.durationMs }
}

data class Playlist(val id: Long, val name: String, val trackCount: Int)

data class AddResult(val added: Int, val duplicates: Int)

data class LibrarySnapshot(
    val tracks: List<Track>,
    val favoriteIds: Set<Long>,
    val playCounts: Map<Long, Int>,
    val hiddenFolders: Set<String>,
    val playlists: List<Playlist>
)

enum class SortOption(val label: String) {
    TITLE_ASC("Title (A–Z)"),
    TITLE_DESC("Title (Z–A)"),
    DATE_NEWEST("Date added (newest)"),
    DATE_OLDEST("Date added (oldest)"),
    DURATION_LONGEST("Duration (longest)"),
    DURATION_SHORTEST("Duration (shortest)"),
    ARTIST("Artist"),
    MOST_PLAYED("Most played")
}

enum class RepeatSetting {
    OFF, ALL, ONE;

    fun next(): RepeatSetting = entries[(ordinal + 1) % entries.size]
}

enum class LibraryTab(val label: String) {
    TRACKS("TRACKS"),
    FOLDERS("FOLDERS"),
    PLAYLISTS("PLAYLISTS"),
    FAVORITES("FAVORITES")
}

sealed interface SleepTimerState {
    data object Off : SleepTimerState
    data class Countdown(val remainingMs: Long, val totalMs: Long) : SleepTimerState
    data object EndOfTrack : SleepTimerState
    data object EndOfPlaylist : SleepTimerState
}

data class TechInfo(val bitrateKbps: Int?, val sampleRateHz: Int?)
