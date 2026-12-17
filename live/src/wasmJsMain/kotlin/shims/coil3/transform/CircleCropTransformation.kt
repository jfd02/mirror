package coil3.transform

import coil3.size.Size
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.impl.use

/** Coil's Android circle crop uses a centred, anti-aliased SRC_IN mask. */
class CircleCropTransformation : Transformation() {
    override val cacheKey = "coil3.transform.CircleCropTransformation"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val edge = minOf(input.width, input.height)
        val radius = edge / 2f
        val output = Bitmap()
        check(output.allocPixels(ImageInfo.makeN32Premul(edge, edge)))
        Canvas(output).use { canvas ->
            canvas.clear(0)
            Paint().use { paint ->
                paint.isAntiAlias = true
                canvas.drawCircle(radius, radius, radius, paint)
                paint.blendMode = BlendMode.SRC_IN
                Image.makeFromBitmap(input).use { image ->
                    val src = Rect.makeWH(input.width.toFloat(), input.height.toFloat())
                    val dst = src.offset(radius - input.width / 2f, radius - input.height / 2f)
                    canvas.drawImageRect(image, src, dst, SamplingMode.LINEAR, paint, strict = false)
                }
            }
        }
        output.setImmutable()
        return output
    }
}
