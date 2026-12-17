package androidx.media3.exoplayer

import android.content.Context
import android.view.SurfaceView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player

/** The state of a preview player before decoding and surface output. */
class ExoPlayer private constructor(var videoScalingMode: Int) : Player {
    @Suppress("UNUSED_PARAMETER")
    class Builder(context: Context) {
        private var built = false
        private var videoScalingMode = C.VIDEO_SCALING_MODE_DEFAULT

        fun setVideoScalingMode(videoScalingMode: Int) = apply {
            check(!built)
            this.videoScalingMode = videoScalingMode
        }

        fun build(): ExoPlayer {
            check(!built)
            built = true
            return ExoPlayer(videoScalingMode)
        }
    }

    private val listeners = linkedSetOf<Player.Listener>()
    override var playbackState = Player.STATE_IDLE
        private set
    override var currentMediaItem: MediaItem? = null
        private set
    override var currentPosition = 0L
        private set
    override val mediaItemCount get() = if (currentMediaItem == null) 0 else 1
    override val duration get() = C.TIME_UNSET

    override var playbackParameters = PlaybackParameters.DEFAULT
        set(value) {
            if (field == value) return
            field = value
            notify(Player.EVENT_PLAYBACK_PARAMETERS_CHANGED) { it.onPlaybackParametersChanged(value) }
        }

    override var playWhenReady = false
        set(value) {
            if (field == value) return
            field = value
            notify(Player.EVENT_PLAY_WHEN_READY_CHANGED) {
                it.onPlayWhenReadyChanged(value, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            }
        }
    override var repeatMode = Player.REPEAT_MODE_OFF
        set(value) {
            if (field == value) return
            field = value
            notify(Player.EVENT_REPEAT_MODE_CHANGED) { it.onRepeatModeChanged(value) }
        }
    override var shuffleModeEnabled = false
        set(value) {
            if (field == value) return
            field = value
            notify(Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED) { it.onShuffleModeEnabledChanged(value) }
        }
    override var volume = 1f
        set(value) {
            val next = value.coerceIn(0f, 1f)
            if (field == next) return
            field = next
            notify(Player.EVENT_VOLUME_CHANGED) { it.onVolumeChanged(next) }
        }

    override fun addListener(listener: Player.Listener) { listeners.add(listener) }
    override fun removeListener(listener: Player.Listener) { listeners.remove(listener) }
    override fun setMediaItem(mediaItem: MediaItem) = replaceItem(mediaItem)
    override fun clearMediaItems() {
        if (currentMediaItem != null) replaceItem(null)
    }

    private fun replaceItem(item: MediaItem?) {
        currentMediaItem = item
        currentPosition = 0
        notify(Player.EVENT_MEDIA_ITEM_TRANSITION) {
            it.onMediaItemTransition(item, Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED)
        }
    }

    override fun prepare() {
        if (playbackState == Player.STATE_IDLE) changeState(
            if (currentMediaItem == null) Player.STATE_ENDED else Player.STATE_BUFFERING
        )
    }

    override fun stop() = changeState(Player.STATE_IDLE)
    override fun seekTo(positionMs: Long) { currentPosition = if (positionMs == C.TIME_UNSET) 0 else positionMs }
    override fun release() {
        listeners.clear()
        playbackState = Player.STATE_IDLE
        playWhenReady = false
    }

    private fun changeState(state: Int) {
        if (state == playbackState) return
        playbackState = state
        notify(Player.EVENT_PLAYBACK_STATE_CHANGED) { it.onPlaybackStateChanged(state) }
    }

    private fun notify(event: Int, dispatch: (Player.Listener) -> Unit) {
        val snapshot = listeners.toList()
        snapshot.forEach(dispatch)
        val events = Player.Events(setOf(event))
        snapshot.filter { it in listeners }.forEach { it.onEvents(this, events) }
    }

    // Existing Compose callers can bind a placeholder surface. Decoder output is platform-specific.
    @Suppress("UNUSED_PARAMETER")
    fun setVideoSurfaceView(view: SurfaceView?) { }
    @Suppress("UNUSED_PARAMETER")
    fun clearVideoSurfaceView(view: SurfaceView?) { }
    fun clearVideoSurface() { }
}
