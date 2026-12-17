// Adapted from Coil 2.7.0's coil-video request extensions.
package coil.request

private const val VIDEO_FRAME_MICROS_KEY = "coil#video_frame_micros"

fun ImageRequest.Builder.videoFrameMillis(frameMillis: Long): ImageRequest.Builder =
    videoFrameMicros(1000 * frameMillis)

fun ImageRequest.Builder.videoFrameMicros(frameMicros: Long): ImageRequest.Builder {
    require(frameMicros >= 0) { "frameMicros must be >= 0." }
    return setParameter(VIDEO_FRAME_MICROS_KEY, frameMicros)
}

fun Parameters.videoFrameMicros(): Long? = value(VIDEO_FRAME_MICROS_KEY)
