package androidx.media3.ui.compose.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.media3.common.Player

// Initial Media3 control states with no video track or available playback commands.
class PresentationState {
    val videoSizeDp: DpSize? = null
    val coverSurface = true
}
class PlayPauseButtonState {
    val showPlay = true
    val isEnabled = false
    fun onClick() {}
}
class MuteButtonState {
    val showMuted = false
    val isEnabled = false
    fun onClick() {}
}
class ProgressStateWithTickInterval {
    val currentPositionMs = 0L
    val durationMs = Long.MIN_VALUE + 1
}

@Composable fun rememberPresentationState(player: Player) = remember(player) { PresentationState() }
@Composable fun rememberPlayPauseButtonState(player: Player) = remember(player) { PlayPauseButtonState() }
@Composable fun rememberMuteButtonState(player: Player) = remember(player) { MuteButtonState() }
@Composable fun rememberProgressStateWithTickInterval(player: Player, tickIntervalMs: Long) =
    remember(player, tickIntervalMs) { ProgressStateWithTickInterval() }
