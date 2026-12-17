// Adapted from Coil 2.7.0's GIF and video decoder factories.
package coil.decode

import android.os.Build
import coil3.ImageLoader
import coil3.decode.Decoder
import coil3.decode.SkiaImageDecoder
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import okio.BufferedSource
import okio.ByteString.Companion.encodeUtf8

private val gif87a = "GIF87a".encodeUtf8()
private val gif89a = "GIF89a".encodeUtf8()
private val riff = "RIFF".encodeUtf8()
private val webp = "WEBP".encodeUtf8()
private val webpExtended = "VP8X".encodeUtf8()
private val fileType = "ftyp".encodeUtf8()
private val heifSequenceBrands = listOf("msf1", "hevc", "hevx").map { it.encodeUtf8() }
private val stillImage = SkiaImageDecoder.Factory()

private fun BufferedSource.isGif(): Boolean = rangeEquals(0, gif87a) || rangeEquals(0, gif89a)

private fun BufferedSource.isAnimatedWebP(): Boolean =
    rangeEquals(0, riff) && rangeEquals(8, webp) && rangeEquals(12, webpExtended) &&
        request(17) && (buffer[16].toInt() and 2) != 0

private fun BufferedSource.isAnimatedHeif(): Boolean =
    rangeEquals(4, fileType) && heifSequenceBrands.any { rangeEquals(8, it) }

class GifDecoder private constructor() {
    class Factory(enforceMinimumFrameDelay: Boolean = true) : Decoder.Factory {
        override fun create(result: SourceFetchResult, options: Options, imageLoader: ImageLoader): Decoder? =
            if (result.source.source().isGif()) stillImage.create(result, options, imageLoader) else null

        override fun equals(other: Any?): Boolean = other is Factory
        override fun hashCode(): Int = Factory::class.hashCode()
    }
}

class ImageDecoderDecoder private constructor() {
    class Factory(enforceMinimumFrameDelay: Boolean = true) : Decoder.Factory {
        override fun create(result: SourceFetchResult, options: Options, imageLoader: ImageLoader): Decoder? {
            val source = result.source.source()
            val animated = source.isGif() || source.isAnimatedWebP() ||
                (Build.VERSION.SDK_INT >= 30 && source.isAnimatedHeif())
            return if (animated) stillImage.create(result, options, imageLoader) else null
        }

        override fun equals(other: Any?): Boolean = other is Factory
        override fun hashCode(): Int = Factory::class.hashCode()
    }
}

class VideoFrameDecoder private constructor() {
    class Factory : Decoder.Factory {
        // A proxy can provide a poster image. The browser loader handles those bytes
        // through its image decoder. Android's MediaMetadataRetriever is platform-only.
        override fun create(result: SourceFetchResult, options: Options, imageLoader: ImageLoader): Decoder? =
            if (result.mimeType?.startsWith("image/") == true) stillImage.create(result, options, imageLoader) else null

        override fun equals(other: Any?): Boolean = other is Factory
        override fun hashCode(): Int = Factory::class.hashCode()
    }
}
