package androidx.media3.common

import android.net.Uri

class MediaItem private constructor(
    val mediaId: String,
    val localConfiguration: LocalConfiguration?,
    val mediaMetadata: MediaMetadata,
) {
    // Kept for existing preview callers of the stand-in.
    val uri: Uri get() = localConfiguration?.uri ?: Uri.EMPTY

    class LocalConfiguration internal constructor(
        val uri: Uri,
        val mimeType: String?,
        val customCacheKey: String?,
        val tag: Any?,
    )

    class Builder {
        private var mediaId = DEFAULT_MEDIA_ID
        private var uri: Uri? = null
        private var mimeType: String? = null
        private var customCacheKey: String? = null
        private var tag: Any? = null
        private var mediaMetadata = MediaMetadata.EMPTY

        fun setMediaId(mediaId: String) = apply { this.mediaId = mediaId }
        fun setUri(uri: Uri?) = apply { this.uri = uri }
        fun setUri(uri: String?) = setUri(uri?.let(Uri::parse))
        fun setMimeType(mimeType: String?) = apply { this.mimeType = mimeType }
        fun setCustomCacheKey(customCacheKey: String?) = apply { this.customCacheKey = customCacheKey }
        fun setTag(tag: Any?) = apply { this.tag = tag }
        fun setMediaMetadata(mediaMetadata: MediaMetadata) = apply { this.mediaMetadata = mediaMetadata }
        fun build() = MediaItem(mediaId, uri?.let { LocalConfiguration(it, mimeType, customCacheKey, tag) }, mediaMetadata)
    }

    fun buildUpon(): Builder = Builder().setMediaId(mediaId).setMediaMetadata(mediaMetadata).also { builder ->
        localConfiguration?.let { builder.setUri(it.uri).setMimeType(it.mimeType).setCustomCacheKey(it.customCacheKey).setTag(it.tag) }
    }

    companion object {
        const val DEFAULT_MEDIA_ID = ""
        val EMPTY: MediaItem = Builder().build()

        fun fromUri(uri: Uri) = Builder().setUri(uri).build()
        fun fromUri(uri: String) = Builder().setUri(uri).build()
    }
}

class MediaMetadata private constructor(
    val title: CharSequence?,
    val artist: CharSequence?,
    val albumTitle: CharSequence?,
    val artworkUri: Uri?,
) {
    class Builder {
        private var title: CharSequence? = null
        private var artist: CharSequence? = null
        private var albumTitle: CharSequence? = null
        private var artworkUri: Uri? = null
        fun setTitle(title: CharSequence?) = apply { this.title = title }
        fun setArtist(artist: CharSequence?) = apply { this.artist = artist }
        fun setAlbumTitle(albumTitle: CharSequence?) = apply { this.albumTitle = albumTitle }
        fun setArtworkUri(artworkUri: Uri?) = apply { this.artworkUri = artworkUri }
        fun build() = MediaMetadata(title, artist, albumTitle, artworkUri)
    }

    companion object { val EMPTY: MediaMetadata = Builder().build() }
}

data class VideoSize(val width: Int, val height: Int, val pixelWidthHeightRatio: Float = 1f) {
    companion object { val UNKNOWN = VideoSize(0, 0) }
}

open class PlaybackException(message: String?, cause: Throwable?, val errorCode: Int) : Exception(message, cause)

interface Player {
    var playWhenReady: Boolean
    var repeatMode: Int
    var shuffleModeEnabled: Boolean
    var volume: Float
    var playbackParameters: PlaybackParameters
    val playbackState: Int
    val currentMediaItem: MediaItem?
    val mediaItemCount: Int
    val currentPosition: Long
    val duration: Long
    val playerError: PlaybackException? get() = null
    val videoSize: VideoSize get() = VideoSize.UNKNOWN
    val mediaMetadata: MediaMetadata get() = currentMediaItem?.mediaMetadata ?: MediaMetadata.EMPTY
    val playbackSuppressionReason: Int get() = PLAYBACK_SUPPRESSION_REASON_NONE
    val isPlaying: Boolean get() = playWhenReady && playbackState == STATE_READY &&
        playbackSuppressionReason == PLAYBACK_SUPPRESSION_REASON_NONE

    fun play() { playWhenReady = true }
    fun pause() { playWhenReady = false }
    fun setPlaybackSpeed(speed: Float) { playbackParameters = playbackParameters.withSpeed(speed) }
    fun prepare()
    fun stop()
    fun release()
    fun setMediaItem(mediaItem: MediaItem)
    fun clearMediaItems()
    fun seekTo(positionMs: Long)
    fun addListener(listener: Listener)
    fun removeListener(listener: Listener)

    class Events internal constructor(private val flags: Set<Int>) {
        fun contains(event: Int): Boolean = event in flags
        fun containsAny(vararg events: Int): Boolean = events.any(::contains)
        fun size(): Int = flags.size
        operator fun get(index: Int): Int = flags.sorted()[index]
    }

    interface Listener {
        fun onEvents(player: Player, events: Events) {}
        fun onPlaybackStateChanged(playbackState: Int) {}
        fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {}
        fun onIsPlayingChanged(isPlaying: Boolean) {}
        fun onIsLoadingChanged(isLoading: Boolean) {}
        fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {}
        fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {}
        fun onRepeatModeChanged(repeatMode: Int) {}
        fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {}
        fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {}
        fun onPlayerError(error: PlaybackException) {}
        fun onPlayerErrorChanged(error: PlaybackException?) {}
        fun onVideoSizeChanged(videoSize: VideoSize) {}
        fun onVolumeChanged(volume: Float) {}
        fun onRenderedFirstFrame() {}
    }

    annotation class State
    annotation class RepeatMode
    annotation class MediaItemTransitionReason
    annotation class PlayWhenReadyChangeReason

    companion object {
        const val STATE_IDLE = 1
        const val STATE_BUFFERING = 2
        const val STATE_READY = 3
        const val STATE_ENDED = 4
        const val REPEAT_MODE_OFF = 0
        const val REPEAT_MODE_ONE = 1
        const val REPEAT_MODE_ALL = 2
        const val PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST = 1
        const val PLAYBACK_SUPPRESSION_REASON_NONE = 0
        const val MEDIA_ITEM_TRANSITION_REASON_REPEAT = 0
        const val MEDIA_ITEM_TRANSITION_REASON_AUTO = 1
        const val MEDIA_ITEM_TRANSITION_REASON_SEEK = 2
        const val MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED = 3
        const val EVENT_MEDIA_ITEM_TRANSITION = 1
        const val EVENT_IS_LOADING_CHANGED = 3
        const val EVENT_PLAYBACK_STATE_CHANGED = 4
        const val EVENT_PLAY_WHEN_READY_CHANGED = 5
        const val EVENT_REPEAT_MODE_CHANGED = 8
        const val EVENT_SHUFFLE_MODE_ENABLED_CHANGED = 9
        const val EVENT_PLAYBACK_PARAMETERS_CHANGED = 12
        const val EVENT_VOLUME_CHANGED = 22
    }
}
