package android.graphics

import android.content.res.Resources
import java.io.InputStream
import mirror.live.AppResources
import mirror.live.drawableFile
import kotlin.math.roundToInt
import org.jetbrains.skia.Bitmap as SkiaBitmap
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Canvas as SkiaCanvas
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.impl.use

object BitmapFactory {
    class Options {
        var inSampleSize = 0
        var inJustDecodeBounds = false
        var inPreferredConfig: BitmapConfig? = BitmapConfig.ARGB_8888
        var inMutable = false
        var inPremultiplied = true
        var inScaled = true
        var inDensity = 0
        var inTargetDensity = 0
        var inScreenDensity = 0
        var outWidth = 0
        var outHeight = 0
        var outMimeType: String? = null
        var outConfig: BitmapConfig? = null

        internal fun clearOutput() {
            outWidth = -1
            outHeight = -1
            outMimeType = null
            outConfig = null
        }
    }

    fun decodeResource(res: Resources, id: Int, options: Options? = null): Bitmap? {
        val opts = options ?: Options()
        val resolved = res.finalResourceId(id)
        val drawable = drawableFile(resolved, res.configuration.isNightModeActive, res.displayMetrics.densityDpi)
        val path = drawable?.path ?: AppResources.rawPath(resolved)?.removePrefix("res/")
        val bytes = path?.let(AppResources::styledDrawableData)
        if (bytes == null) {
            opts.clearOutput()
            return null
        }
        if (opts.inDensity == 0 && drawable != null && drawable.dpi != 0) opts.inDensity = drawable.dpi
        if (opts.inTargetDensity == 0) opts.inTargetDensity = res.displayMetrics.densityDpi
        return decode(bytes, opts)
    }

    fun decodeByteArray(data: ByteArray, offset: Int, length: Int, options: Options? = null): Bitmap? {
        if (offset < 0 || length < 0 || offset > data.size - length) throw IndexOutOfBoundsException()
        return decode(if (offset == 0 && length == data.size) data else data.copyOfRange(offset, offset + length), options)
    }

    fun decodeStream(stream: InputStream?, outPadding: Rect? = null, options: Options? = null): Bitmap? {
        if (stream == null) return null
        outPadding?.apply {
            left = -1
            top = -1
            right = -1
            bottom = -1
        }
        return decode(stream.readAllBytes(), options)
    }

    private fun decode(bytes: ByteArray, options: Options?): Bitmap? {
        options?.clearOutput()
        if (bytes.isEmpty()) return null
        val image = runCatching { Image.makeFromEncoded(bytes) }.getOrNull() ?: return null
        return image.use {
            val sample = (options?.inSampleSize ?: 1).coerceAtLeast(1)
            val width = (image.width / sample).coerceAtLeast(1)
            val height = (image.height / sample).coerceAtLeast(1)
            val config = options?.inPreferredConfig?.takeUnless { it == BitmapConfig.ARGB_4444 } ?: BitmapConfig.ARGB_8888
            options?.apply {
                outWidth = width
                outHeight = height
                outMimeType = mimeType(bytes)
                outConfig = config
            }
            if (options?.inJustDecodeBounds == true) return@use null

            val scale = options?.densityScale() ?: 1f
            val targetWidth = (width * scale).roundToInt().coerceAtLeast(1)
            val targetHeight = (height * scale).roundToInt().coerceAtLeast(1)
            val bitmap = if (targetWidth == image.width && targetHeight == image.height &&
                options?.inPremultiplied != false && image.imageInfo.colorType == config.colorType
            ) {
                SkiaBitmap.makeFromImage(image)
            } else {
                val alphaType = when {
                    config == BitmapConfig.RGB_565 -> ColorAlphaType.OPAQUE
                    options?.inPremultiplied == false -> ColorAlphaType.UNPREMUL
                    else -> ColorAlphaType.PREMUL
                }
                SkiaBitmap().apply {
                    check(allocPixels(ImageInfo(targetWidth, targetHeight, config.colorType, alphaType)))
                    SkiaCanvas(this).use { canvas ->
                        SkiaPaint().use { paint ->
                            paint.blendMode = BlendMode.SRC
                            canvas.drawImageRect(image, SkiaRect.makeWH(image.width.toFloat(), image.height.toFloat()),
                                SkiaRect.makeWH(targetWidth.toFloat(), targetHeight.toFloat()),
                                if (scale == 1f) SamplingMode.DEFAULT else SamplingMode.LINEAR, paint, strict = false)
                        }
                    }
                }
            }
            if (options?.inMutable != true) bitmap.setImmutable()
            Bitmap.wrap(bitmap)
        }
    }

    private fun Options.densityScale(): Float =
        if (inScaled && inDensity > 0 && inTargetDensity > 0 && inDensity != inScreenDensity) {
            inTargetDensity.toFloat() / inDensity
        } else 1f

    private fun mimeType(bytes: ByteArray): String? {
        fun signature(offset: Int, value: String) = value.indices.all {
            bytes.getOrNull(offset + it)?.toInt()?.and(255) == value[it].code
        }
        return when {
            signature(0, "\u0089PNG\r\n\u001a\n") -> "image/png"
            signature(0, "\u00ff\u00d8\u00ff") -> "image/jpeg"
            signature(0, "GIF87a") || signature(0, "GIF89a") -> "image/gif"
            signature(0, "RIFF") && signature(8, "WEBP") -> "image/webp"
            signature(0, "BM") -> "image/bmp"
            signature(0, "\u0000\u0000\u0001\u0000") -> "image/x-icon"
            signature(4, "ftypavif") -> "image/avif"
            signature(4, "ftypheic") -> "image/heif"
            else -> null
        }
    }
}
