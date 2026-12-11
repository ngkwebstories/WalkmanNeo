package com.walkman.neo.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.walkman.neo.data.prefs.AppSettings
import com.walkman.neo.domain.model.RepeatSetting
import com.walkman.neo.domain.model.Track
import com.walkman.neo.util.audioUri
import com.walkman.neo.util.fisherYates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class QueueItem(val mediaId: String, val title: String, val artist: String)

data class PlayerState(
    val connected: Boolean = false,
    val mediaId: String? = null,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val isPlaying: Boolean = false,
    val durationMs: Long = 0L,
    val currentIndex: Int = 0,
    val queue: List<QueueItem> = emptyList(),
    val repeat: RepeatSetting = RepeatSetting.OFF,
    val shuffle: Boolean = false
) {
    val trackId: Long? get() = mediaId?.toLongOrNull()
    val hasMedia: Boolean get() = mediaId != null
}

/**
 * App-side façade over a Media3 [MediaController] bound to [PlaybackService].
 * Shuffle is implemented with a true Fisher–Yates permutation of the queue (the player's own
 * shuffle mode is never used), so un-shuffling can restore the original order.
 */
class PlayerController(
    private val context: Context,
    private val settings: AppSettings
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controller: MediaController? = null
    private var future: ListenableFuture<MediaController>? = null
    private var tickerJob: Job? = null
    private var baseOrder: List<Long> = emptyList()

    private val _state = MutableStateFlow(PlayerState(repeat = settings.repeat.value, shuffle = settings.shuffle.value))
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val _position = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _position.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            publish(rebuildQueue = events.contains(Player.EVENT_TIMELINE_CHANGED) || _state.value.queue.isEmpty())
        }
    }

    fun connect() {
        if (future != null) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val f = MediaController.Builder(context, token).buildAsync()
        future = f
        f.addListener({
            try {
                val c = f.get()
                controller = c
                c.addListener(listener)
                c.shuffleModeEnabled = false
                c.repeatMode = settings.repeat.value.toPlayerMode()
                publish(rebuildQueue = true)
            } catch (_: Exception) {
                future = null
            }
        }, ContextCompat.getMainExecutor(context))
    }

    // ---- State publishing -----------------------------------------------------------------
    private fun publish(rebuildQueue: Boolean) {
        val c = controller ?: return
        val item = c.currentMediaItem
        val queue = if (rebuildQueue) {
            List(c.mediaItemCount) { i ->
                val m = c.getMediaItemAt(i)
                QueueItem(m.mediaId, m.mediaMetadata.title?.toString().orEmpty(), m.mediaMetadata.artist?.toString().orEmpty())
            }
        } else _state.value.queue
        _state.value = PlayerState(
            connected = true,
            mediaId = item?.mediaId,
            title = item?.mediaMetadata?.title?.toString().orEmpty(),
            artist = item?.mediaMetadata?.artist?.toString().orEmpty(),
            album = item?.mediaMetadata?.albumTitle?.toString().orEmpty(),
            isPlaying = c.isPlaying,
            durationMs = c.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L,
            currentIndex = c.currentMediaItemIndex,
            queue = queue,
            repeat = settings.repeat.value,
            shuffle = settings.shuffle.value
        )
        updateTicker(c.isPlaying)
    }

    private fun updateTicker(playing: Boolean) {
        if (playing) {
            if (tickerJob?.isActive != true) {
                tickerJob = scope.launch {
                    while (isActive) {
                        controller?.let { _position.value = it.currentPosition }
                        delay(100)
                    }
                }
            }
        } else {
            tickerJob?.cancel()
            tickerJob = null
            controller?.let { _position.value = it.currentPosition }
        }
    }

    // ---- Queue building -------------------------------------------------------------------
    private fun Track.toMediaItem(): MediaItem =
        MediaItem.Builder()
            .setMediaId(mediaId)
            .setUri(audioUri(id))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album)
                    .setArtworkUri(audioUri(id))
                    .setIsPlayable(true)
                    .setIsBrowsable(false)
                    .build()
            )
            .build()

    fun playTracks(tracks: List<Track>, startIndex: Int = 0, forceShuffle: Boolean = false) {
        val c = controller ?: return
        if (tracks.isEmpty()) return
        baseOrder = tracks.map { it.id }
        if (forceShuffle && !settings.shuffle.value) settings.setShuffle(true)

        val ordered: List<Track>
        val start: Int
        if (settings.shuffle.value) {
            val first = if (forceShuffle) tracks.random() else tracks[startIndex.coerceIn(tracks.indices)]
            ordered = listOf(first) + tracks.filter { it.id != first.id }.fisherYates()
            start = 0
        } else {
            ordered = tracks
            start = startIndex.coerceIn(tracks.indices)
        }
        c.setMediaItems(ordered.map { it.toMediaItem() }, start, 0L)
        c.prepare()
        c.play()
        publish(rebuildQueue = true)
    }

    fun playNext(track: Track) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) return playTracks(listOf(track))
        c.addMediaItem(c.currentMediaItemIndex + 1, track.toMediaItem())
        baseOrder = baseOrder + track.id
    }

    fun addToQueue(tracks: List<Track>) {
        val c = controller ?: return
        if (tracks.isEmpty()) return
        if (c.mediaItemCount == 0) return playTracks(tracks)
        c.addMediaItems(tracks.map { it.toMediaItem() })
        baseOrder = baseOrder + tracks.map { it.id }
    }

    fun skipTo(index: Int) {
        val c = controller ?: return
        if (index !in 0 until c.mediaItemCount) return
        c.seekToDefaultPosition(index)
        c.play()
    }

    fun removeFromQueue(index: Int) {
        val c = controller ?: return
        if (index in 0 until c.mediaItemCount && index != c.currentMediaItemIndex) c.removeMediaItem(index)
    }

    // ---- Transport ------------------------------------------------------------------------
    fun togglePlayPause() {
        val c = controller ?: return
        if (c.isPlaying) {
            c.pause()
        } else {
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            c.play()
        }
    }

    fun next() { controller?.seekToNext() }
    fun previous() { controller?.seekToPrevious() }

    fun stop() {
        val c = controller ?: return
        c.pause()
        c.seekTo(0L)
        _position.value = 0L
    }

    fun seekTo(ms: Long) {
        controller?.seekTo(ms.coerceAtLeast(0L))
        _position.value = ms
    }

    // ---- Modes ----------------------------------------------------------------------------
    fun cycleRepeat() {
        val next = settings.repeat.value.next()
        settings.setRepeat(next)
        controller?.repeatMode = next.toPlayerMode()
        publish(rebuildQueue = false)
    }

    fun toggleShuffle() {
        val c = controller
        val on = !settings.shuffle.value
        settings.setShuffle(on)
        if (c != null) rearrangeQueue(c, on)
        publish(rebuildQueue = true)
    }

    /** Keeps the current item playing untouched; only the items around it are re-ordered. */
    private fun rearrangeQueue(c: MediaController, shuffle: Boolean) {
        val count = c.mediaItemCount
        if (count < 2) return
        val cur = c.currentMediaItemIndex
        val items = List(count) { c.getMediaItemAt(it) }
        val current = items[cur]

        val full: List<MediaItem> = if (shuffle) {
            listOf(current) + items.filterIndexed { i, _ -> i != cur }.fisherYates()
        } else {
            val rank = HashMap<String, Int>(baseOrder.size).also { m ->
                baseOrder.forEachIndexed { i, id -> m.putIfAbsent(id.toString(), i) }
            }
            items.sortedBy { rank[it.mediaId] ?: Int.MAX_VALUE }
        }
        val newIndex = full.indexOfFirst { it.mediaId == current.mediaId }.coerceAtLeast(0)
        val before = full.subList(0, newIndex).toList()
        val after = full.subList(newIndex + 1, full.size).toList()

        if (cur + 1 < count) c.removeMediaItems(cur + 1, count)
        if (cur > 0) c.removeMediaItems(0, cur)
        if (before.isNotEmpty()) c.addMediaItems(0, before)
        if (after.isNotEmpty()) c.addMediaItems(after)
    }

    private fun RepeatSetting.toPlayerMode(): Int = when (this) {
        RepeatSetting.OFF -> Player.REPEAT_MODE_OFF
        RepeatSetting.ALL -> Player.REPEAT_MODE_ALL
        RepeatSetting.ONE -> Player.REPEAT_MODE_ONE
    }
}
