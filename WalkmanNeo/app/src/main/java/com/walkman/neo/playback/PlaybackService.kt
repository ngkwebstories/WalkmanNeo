package com.walkman.neo.playback

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.walkman.neo.MainActivity
import com.walkman.neo.R
import com.walkman.neo.WalkmanApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Background playback host. ExoPlayer is configured for local, gapless MP3 playback,
 * auto-pauses on headphone unplug (ACTION_AUDIO_BECOMING_NOISY) and exposes a MediaSession with
 * Previous / Play-Pause / Next plus a custom Favorite toggle on the lock screen & notification.
 */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val container get() = (application as WalkmanApp).container

    private val currentMediaId = MutableStateFlow<String?>(null)
    private var countedFor: String? = null

    private val favoriteCommand = SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY)

    override fun onCreate() {
        super.onCreate()

        val extractors = DefaultExtractorsFactory().setConstantBitrateSeekingEnabled(true)
        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this, extractors))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(true) // pause on BT / USB-C headphone disconnect
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setLoadControl(DefaultLoadControl())
            .build()

        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                currentMediaId.value = mediaItem?.mediaId
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) countedFor = null
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!isPlaying) return
                val id = player.currentMediaItem?.mediaId ?: return
                if (id == countedFor) return
                countedFor = id
                id.toLongOrNull()?.let { trackId ->
                    scope.launch(Dispatchers.IO) { container.repository.incrementPlayCount(trackId) }
                }
            }
        })

        container.sleepTimer.attach(player)

        val activityIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val session = MediaSession.Builder(this, player)
            .setSessionActivity(activityIntent)
            .setBitmapLoader(WalkmanBitmapLoader(this))
            .setCallback(SessionCallback())
            .setCustomLayout(ImmutableList.of(favoriteButton(false)))
            .build()
        mediaSession = session

        // Keep the notification heart in sync with the Room favorites table.
        scope.launch {
            combine(container.repository.favoriteIds, currentMediaId) { favs, id ->
                id?.toLongOrNull()?.let { it in favs } ?: false
            }.collect { isFav ->
                session.setCustomLayout(ImmutableList.of(favoriteButton(isFav)))
            }
        }
    }

    private fun favoriteButton(isFavorite: Boolean): CommandButton =
        CommandButton.Builder()
            .setDisplayName(if (isFavorite) "Remove favorite" else "Add favorite")
            .setIconResId(if (isFavorite) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline)
            .setSessionCommand(favoriteCommand)
            .build()

    private inner class SessionCallback : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(favoriteCommand)
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands)
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            if (customCommand.customAction == ACTION_TOGGLE_FAVORITE) {
                player.currentMediaItem?.mediaId?.toLongOrNull()?.let { id ->
                    scope.launch(Dispatchers.IO) { container.repository.toggleFavorite(id) }
                }
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            return super.onCustomCommand(session, controller, customCommand, args)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = mediaSession?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        container.sleepTimer.detach()
        scope.cancel()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_TOGGLE_FAVORITE = "com.walkman.neo.TOGGLE_FAVORITE"
    }
}
