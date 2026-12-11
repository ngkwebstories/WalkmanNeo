package com.walkman.neo.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.walkman.neo.domain.model.RepeatSetting
import com.walkman.neo.domain.model.SleepTimerState
import com.walkman.neo.ui.components.HardwareButton
import com.walkman.neo.ui.components.LcdText
import com.walkman.neo.ui.components.LedMeter
import com.walkman.neo.ui.components.ReelDeck
import com.walkman.neo.ui.components.TapeSeekBar
import com.walkman.neo.ui.theme.Amber
import com.walkman.neo.ui.theme.GraphiteBorder
import com.walkman.neo.ui.theme.OffWhite
import com.walkman.neo.ui.theme.PitchBlack
import com.walkman.neo.ui.theme.Steel
import com.walkman.neo.ui.theme.Tungsten
import com.walkman.neo.util.formatTime
import com.walkman.neo.viewmodel.PlayerViewModel
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NowPlayingScreen(
    playerVm: PlayerViewModel,
    onClose: () -> Unit,
    onAddToPlaylist: (List<Long>) -> Unit
) {
    val player by playerVm.player.collectAsState()
    val favorites by playerVm.favoriteIds.collectAsState()
    val tracksById by playerVm.tracksById.collectAsState()
    val tech by playerVm.techInfo.collectAsState()
    val positionState = playerVm.positionMs.collectAsState()

    var showQueue by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    var scrub by remember { mutableStateOf<Float?>(null) }

    val trackId = player.trackId
    val duration = if (player.durationMs > 0) player.durationMs
    else trackId?.let { tracksById[it]?.durationMs } ?: 0L
    val isFavorite = trackId != null && trackId in favorites

    Column(
        Modifier
            .fillMaxSize()
            .background(PitchBlack)
            .windowInsetsPadding(WindowInsets.systemBars)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        // ---- Top bar ----
        Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, "Close", tint = OffWhite, modifier = Modifier.size(30.dp)) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("NOW PLAYING", style = MaterialTheme.typography.labelMedium, color = Steel)
                if (player.queue.isNotEmpty()) {
                    LcdText("${player.currentIndex + 1} / ${player.queue.size}", size = 11.sp, glow = false)
                }
            }
            SleepTimerButton(playerVm) { showSleep = true }
            Spacer(Modifier.width(6.dp))
            HardwareButton(onClick = { showQueue = true }, modifier = Modifier.size(width = 44.dp, height = 40.dp)) { tint ->
                Icon(Icons.AutoMirrored.Rounded.QueueMusic, "Up next", tint = tint, modifier = Modifier.size(22.dp))
            }
        }

        Spacer(Modifier.height(12.dp))

        // ---- Cassette / reel deck ----
        ReelDeck(
            isPlaying = player.isPlaying,
            trackId = trackId,
            progressProvider = {
                val d = duration
                if (d > 0) (positionState.value.toFloat() / d).coerceIn(0f, 1f) else 0f
            },
            onScrubPreview = { scrub = it },
            onScrubCommit = { f -> playerVm.seekTo((f * duration).toLong()) }
        )

        Spacer(Modifier.height(18.dp))

        // ---- Title block ----
        Text(
            player.title.ifEmpty { "Nothing playing" },
            modifier = Modifier.fillMaxWidth().basicMarquee(),
            style = MaterialTheme.typography.headlineSmall,
            color = OffWhite, maxLines = 1, textAlign = TextAlign.Center
        )
        Text(
            listOf(player.artist, player.album).filter { it.isNotBlank() }.joinToString("  •  "),
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = Steel, maxLines = 1, textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(10.dp))

        // ---- Tech badges ----
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text(
                "MP3", style = MaterialTheme.typography.labelSmall, color = Color.Black,
                modifier = Modifier.background(Amber, RoundedCornerShape(3.dp)).padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Spacer(Modifier.width(10.dp))
            val kbps = tech?.bitrateKbps?.toString() ?: "--"
            val khz = tech?.sampleRateHz?.let { String.format(Locale.US, "%.1f", it / 1000f) } ?: "--"
            Text("$kbps KBPS • $khz KHZ", style = MaterialTheme.typography.labelMedium, color = Steel)
        }

        Spacer(Modifier.height(14.dp))

        // ---- LED meter + timecode ----
        Row(
            Modifier.fillMaxWidth()
                .background(Color(0xFF060606), RoundedCornerShape(8.dp))
                .border(1.dp, GraphiteBorder, RoundedCornerShape(8.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LedMeter(player.isPlaying, Modifier.weight(1f).height(26.dp))
            Spacer(Modifier.width(14.dp))
            Timecode(playerVm.positionMs, duration, scrub)
        }

        Spacer(Modifier.height(6.dp))
        TapeSeekBar(playerVm.positionMs, duration, onSeek = playerVm::seekTo)
        Spacer(Modifier.height(6.dp))

        // ---- Transport deck ----
        Row(Modifier.fillMaxWidth().height(72.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TransportKey("PREV", Icons.Rounded.SkipPrevious, Modifier.weight(1f)) { playerVm.previous() }
            TransportKey(
                if (player.isPlaying) "PAUSE" else "PLAY",
                if (player.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                Modifier.weight(1.5f), active = player.isPlaying, haptic = HapticFeedbackType.LongPress
            ) { playerVm.togglePlayPause() }
            TransportKey("NEXT", Icons.Rounded.SkipNext, Modifier.weight(1f)) { playerVm.next() }
            TransportKey("STOP", Icons.Rounded.Stop, Modifier.weight(1f)) { playerVm.stop() }
        }

        Spacer(Modifier.height(10.dp))

        // ---- Mode keys ----
        Row(Modifier.fillMaxWidth().height(56.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HardwareButton(onClick = playerVm::toggleShuffle, modifier = Modifier.weight(1f), active = player.shuffle) { tint ->
                Icon(Icons.Rounded.Shuffle, "Shuffle", tint = tint)
            }
            HardwareButton(onClick = playerVm::cycleRepeat, modifier = Modifier.weight(1f), active = player.repeat != RepeatSetting.OFF) { tint ->
                Box(contentAlignment = Alignment.Center) {
                    Icon(if (player.repeat == RepeatSetting.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Repeat", tint = tint)
                    val badge = when (player.repeat) { RepeatSetting.OFF -> "OFF"; RepeatSetting.ALL -> "ALL"; RepeatSetting.ONE -> "ONE" }
                    Text(
                        badge, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                        color = if (player.repeat == RepeatSetting.OFF) Steel else Color.Black,
                        modifier = Modifier.align(Alignment.BottomEnd)
                            .background(if (player.repeat == RepeatSetting.OFF) Color.Transparent else Amber, RoundedCornerShape(2.dp))
                            .padding(horizontal = 2.dp)
                    )
                }
            }
            HardwareButton(
                onClick = { trackId?.let { playerVm.toggleFavorite(it) } },
                modifier = Modifier.weight(1f), active = isFavorite, accent = Tungsten
            ) { tint ->
                Icon(if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favorite", tint = tint)
            }
            HardwareButton(
                onClick = { trackId?.let { onAddToPlaylist(listOf(it)) } },
                modifier = Modifier.weight(1f)
            ) { tint -> Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist", tint = tint) }
        }
        Spacer(Modifier.height(16.dp))
    }

    if (showQueue) {
        QueueSheet(
            queue = player.queue,
            currentIndex = player.currentIndex,
            onJump = { playerVm.skipTo(it) },
            onRemove = { playerVm.removeFromQueue(it) },
            onDismiss = { showQueue = false }
        )
    }
    if (showSleep) {
        val sleepState by playerVm.sleepTimer.collectAsState()
        SleepTimerSheet(
            state = sleepState,
            onCountdown = playerVm::startSleepCountdown,
            onEndOfTrack = playerVm::startSleepEndOfTrack,
            onEndOfPlaylist = playerVm::startSleepEndOfPlaylist,
            onCancel = playerVm::cancelSleepTimer,
            onDismiss = { showSleep = false }
        )
    }
}

@Composable
private fun Timecode(positionFlow: StateFlow<Long>, durationMs: Long, scrub: Float?) {
    val pos by positionFlow.collectAsState()
    val shown = scrub?.let { (it * durationMs).toLong() } ?: pos
    LcdText("${formatTime(shown)} / ${formatTime(durationMs)}", size = 18.sp)
}

@Composable
private fun SleepTimerButton(playerVm: PlayerViewModel, onClick: () -> Unit) {
    val s by playerVm.sleepTimer.collectAsState()
    HardwareButton(
        onClick = onClick,
        modifier = Modifier.height(40.dp).widthIn(min = 44.dp),
        active = s != SleepTimerState.Off
    ) { tint ->
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 10.dp)) {
            Icon(Icons.Rounded.Timer, "Sleep timer", tint = tint, modifier = Modifier.size(20.dp))
            when (val st = s) {
                is SleepTimerState.Countdown -> { Spacer(Modifier.width(6.dp)); LcdText(formatTime(st.remainingMs), size = 12.sp) }
                SleepTimerState.EndOfTrack -> { Spacer(Modifier.width(6.dp)); LcdText("EOT", size = 12.sp) }
                SleepTimerState.EndOfPlaylist -> { Spacer(Modifier.width(6.dp)); LcdText("EOP", size = 12.sp) }
                SleepTimerState.Off -> Unit
            }
        }
    }
}

@Composable
private fun TransportKey(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier,
    active: Boolean = false,
    haptic: HapticFeedbackType = HapticFeedbackType.TextHandleMove,
    onClick: () -> Unit
) {
    HardwareButton(onClick = onClick, modifier = modifier.fillMaxSize(), active = active, haptic = haptic) { tint ->
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, label, tint = tint, modifier = Modifier.size(30.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = tint)
        }
    }
}
