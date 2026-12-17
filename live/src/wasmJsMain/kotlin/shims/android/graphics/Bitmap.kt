package android.graphics

import java.io.IOException
import java.io.OutputStream
import java.lang.ref.WeakReference
import org.jetbrains.skia.Bitmap as SkiaBitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.IRect
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.impl.use

/** Android API backed by the same software bitmap used by Compose and the translated Canvas. */
class Bitmap private constructor(internal val skiaBitmap: SkiaBitmap) {
    enum class Config(internal val colorType: ColorType) {
        ALPHA_8(ColorType.ALPHA_8),
        RGB_565(ColorType.RGB_565),
        ARGB_4444(ColorType.ARGB_4444),
        ARGB_8888(ColorType.RGBA_8888),
        RGBA_F16(ColorType.RGBA_F16),
        RGBA_1010102(ColorType.RGBA_1010102),
    }

    enum class CompressFormat { JPEG, PNG, WEBP, WEBP_LOSSY, WEBP_LOSSLESS }

    val width: Int = skiaBitmap.width
    val height: Int = skiaBitmap.height
    val isMutable: Boolean get() = !isRecycled && !skiaBitmap.isImmutable
    var isRecycled: Boolean = false
        private set

    fun getPixel(x: Int, y: Int): Int {
        check(!isRecycled)
        require(x in 0 until width && y in 0 until height)
        return skiaBitmap.getColor(x, y)
    }

    fun setPixel(x: Int, y: Int, color: Int) {
        check(isMutable)
        require(x in 0 until width && y in 0 until height)
        skiaBitmap.erase(color, IRect.makeXYWH(x, y, 1, 1))
    }

    fun eraseColor(color: Int) {
        check(isMutable)
        skiaBitmap.erase(color)
    }

    fun recycle() {
        if (isRecycled) return
        isRecycled = true
        skiaBitmap.close()
    }

    fun compress(format: CompressFormat, quality: Int, stream: OutputStream): Boolean {
        check(!isRecycled) { "Can't compress a recycled bitmap" }
        require(quality in 0..100) { "quality must be 0..100" }
        val encoded = when {
            format == CompressFormat.WEBP_LOSSLESS || format == CompressFormat.WEBP && quality == 100 ->
                LosslessWebp.encode(skiaBitmap, quality)
            else -> {
                val encoder = when (format) {
                    CompressFormat.JPEG -> EncodedImageFormat.JPEG
                    CompressFormat.PNG -> EncodedImageFormat.PNG
                    else -> EncodedImageFormat.WEBP
                }
                Image.makeFromBitmap(skiaBitmap).use { image -> image.encodeToData(encoder, quality)?.use { it.bytes } }
            }
        } ?: return false
        return try {
            stream.write(encoded)
            true
        } catch (_: IOException) {
            false
        }
    }

    companion object {
        // ImageBitmap can expose the same backing Skia object more than once.
        // Keep one live Android handle per object without retaining discarded bitmaps.
        private val wrappers = mutableListOf<WeakReference<Bitmap>>()

        internal fun wrap(bitmap: SkiaBitmap): Bitmap {
            val entries = wrappers.iterator()
            while (entries.hasNext()) {
                val wrapper = entries.next().get()
                if (wrapper == null) entries.remove()
                else if (wrapper.skiaBitmap === bitmap) return wrapper
            }
            return Bitmap(bitmap).also { wrappers.add(WeakReference(it)) }
        }

        fun createBitmap(width: Int, height: Int, config: Config): Bitmap {
            require(width > 0 && height > 0) { "width and height must be > 0" }
            val colorType = if (config == Config.ARGB_4444) ColorType.RGBA_8888 else config.colorType
            val alpha = if (config == Config.RGB_565) ColorAlphaType.OPAQUE else ColorAlphaType.PREMUL
            val pixels = SkiaBitmap()
            check(pixels.allocPixels(ImageInfo(width, height, colorType, alpha)))
            pixels.erase(0)
            return wrap(pixels)
        }
    }
}

typealias BitmapConfig = Bitmap.Config

internal fun createFrameworkBitmap(width: Int, height: Int, config: BitmapConfig): Bitmap =
    Bitmap.createBitmap(width, height, config)
