package com.walkman.neo.playback

import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.walkman.neo.domain.model.SleepTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Dual-mode sleep timer. Lives in the app process, attached to the service's ExoPlayer, so it
 * keeps running when the UI is closed. All calls must happen on the main thread.
 */
class SleepTimer(private val scope: CoroutineScope) {

    private val _state = MutableStateFlow<SleepTimerState>(SleepTimerState.Off)
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    private var player: ExoPlayer? = null
    private var job: Job? = null
    private var listener: Player.Listener? = null

    fun attach(player: ExoPlayer) {
        this.player = player
    }

    fun detach() {
        cancel()
        player = null
    }

    fun startCountdown(minutes: Int) {
        clearInternal()
        val total = minutes.coerceIn(1, 600) * 60_000L
        val endAt = SystemClock.elapsedRealtime() + total
        _state.value = SleepTimerState.Countdown(total, total)
        job = scope.launch {
            while (true) {
                val remaining = endAt - SystemClock.elapsedRealtime()
                if (remaining <= 0) break
                _state.value = SleepTimerState.Countdown(((remaining + 999) / 1000) * 1000, total)
                delay(200)
            }
            fadeOutAndPause()
            _state.value = SleepTimerState.Off
        }
    }

    fun startEndOfTrack() = armBoundaryMode(playlist = false)

    fun startEndOfPlaylist() = armBoundaryMode(playlist = true)

    fun cancel() {
        clearInternal()
        _state.value = SleepTimerState.Off
    }

    private suspend fun fadeOutAndPause() {
        val p = player ?: return
        val startVolume = p.volume
        try {
            if (p.isPlaying) {
                val steps = 50 // 50 × 100 ms = 5 s smooth fade
                for (i in 1..steps) {
                    p.volume = startVolume * (1f - i / steps.toFloat())
                    delay(100)
                }
            }
            p.pause()
        } finally {
            p.volume = startVolume
        }
    }

    private fun armBoundaryMode(playlist: Boolean) {
        clearInternal()
        val p = player ?: return
        _state.value = if (playlist) SleepTimerState.EndOfPlaylist else SleepTimerState.EndOfTrack

        fun updatePauseFlag() {
            p.pauseAtEndOfMediaItems = if (playlist) {
                val last = p.currentTimeline.getLastWindowIndex(p.shuffleModeEnabled)
                last != androidx.media3.common.C.INDEX_UNSET && p.currentMediaItemIndex == last
            } else true
        }

        val l = object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = updatePauseFlag()
            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) = updatePauseFlag()
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
                    clearInternal()
                    _state.value = SleepTimerState.Off
                }
            }
        }
        listener = l
        p.addListener(l)
        updatePauseFlag()
    }

    private fun clearInternal() {
        job?.cancel()
        job = null
        listener?.let { l -> player?.removeListener(l) }
        listener = null
        player?.pauseAtEndOfMediaItems = false
    }
}
