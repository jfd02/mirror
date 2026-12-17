@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package mirror.live

import android.graphics.drawable.Drawable
import android.graphics.natives.wasm.FrameworkCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.vector.GroupComponent
import androidx.compose.ui.graphics.vector.createGroupComponent
import androidx.compose.ui.graphics.vector.createVectorPainterFromImageVector
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.jetbrains.compose.resources.decodeToImageVector
import org.jetbrains.compose.resources.decodeToSvgPainter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.ResourceItem
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.impl.use
import kotlin.math.roundToInt

private val cache = HashMap<String, DrawableResource>()
private val bitmaps = HashMap<String, Bitmap>()

/**
 * Picks the file Android would: night variant when dark, then density-independent (vectors, nodpi),
 * then the smallest density at or above xhdpi, else the largest available.
 */
internal fun drawableFile(id: Int, night: Boolean, targetDpi: Int): DrawableFile? {
    val files = AppResources.drawables[id] ?: return null
    val themed = files.filter { it.night == night }.ifEmpty { files.filter { !it.night } }.ifEmpty { files }
    return themed.firstOrNull { it.dpi == 0 }
        ?: themed.filter { it.dpi >= targetDpi }.minByOrNull { it.dpi }
        ?: themed.maxByOrNull { it.dpi }
}

internal fun DrawableFile.resource(): DrawableResource =
    cache.getOrPut(path) {
        DrawableResource("drawable:$path", setOf(ResourceItem(emptySet(), "res/$path", -1, -1)))
    }

@Composable
internal fun drawableFile(id: Int, night: Boolean): DrawableFile? =
    drawableFile(id, night, (160 * LocalDensity.current.density).roundToInt())

// For a large photo in an interactive list, upsampling to Android's
// intrinsic size can allocate tens of MB on the UI thread. Keep that size
// for measurement and sample the original directly into the actual bounds.
internal class DensityPainter(bitmap: ImageBitmap, scale: Float) : Painter() {
    private val source = BitmapPainter(bitmap)
    override val intrinsicSize = Size((bitmap.width * scale).roundToInt().toFloat(),
        (bitmap.height * scale).roundToInt().toFloat())
    override fun DrawScope.onDraw() {
        with(source) { draw(size) }
    }
}

@Composable
internal fun DrawableFile.bitmapPainter(): Painter {
    val loads = LocalImageLoads.current
    if (loads?.drawsWhileLoading == false && path.endsWith(".webp", ignoreCase = true)) {
        return recordedWebpPainter(loads)
    }
    val bitmap = org.jetbrains.compose.resources.imageResource(resource())
    val scale = if (dpi == 0) 1f else (160 * LocalDensity.current.density).roundToInt().toFloat() / dpi
    if (interactivePreview && scale > 1f && bitmap.width * scale * bitmap.height * scale >= 1024 * 1024) {
        return remember(bitmap, scale) { DensityPainter(bitmap, scale) }
    }
    val image = imageAtDensity(bitmap)
    return remember(image) { BitmapPainter(image) }
}

@Composable
private fun DrawableFile.recordedWebpPainter(loads: ImageLoads): Painter {
    val dpi = (160 * LocalDensity.current.density).roundToInt()
    val direction = LocalLayoutDirection.current
    // The raster becomes part of the recording. Track the load on this scene
    // until the decoded, density-adjusted pixels have been published.
    val bitmap by produceState<Bitmap?>(null, this, dpi, direction) {
        loads.pendingDrawables++
        try {
            value = checkNotNull(loadBitmap(dpi, direction)) { "Missing drawable $path" }
        } finally {
            loads.pendingDrawables--
        }
    }
    val raster = bitmap
    return remember(raster) { raster?.let { BitmapPainter(it.asComposeImageBitmap()) } ?: ColorPainter(Color.Transparent) }
}

@Composable
internal fun DrawableFile.imageAtDensity(
    bitmap: ImageBitmap = org.jetbrains.compose.resources.imageResource(resource()),
): ImageBitmap {
    val targetDpi = (160 * LocalDensity.current.density).roundToInt()
    return remember(bitmap, dpi, targetDpi) {
        if (dpi == 0 || dpi == targetDpi) bitmap
        else resizeBitmap(bitmap, targetDpi.toFloat() / dpi)
    }
}

// BitmapFactory scales the decoded pixels before exposing the bitmap's intrinsic size.
private fun resizeBitmap(bitmap: ImageBitmap, scale: Float): ImageBitmap {
    val width = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
    val height = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
    return Image.makeFromBitmap(bitmap.asSkiaBitmap()).use { image ->
        val info = image.imageInfo
        val resized = Bitmap()
        check(resized.allocPixels(ImageInfo(width, height, info.colorType, info.colorAlphaType, info.colorSpace)))
        Canvas(resized).use { canvas ->
            Paint().use { paint ->
                paint.blendMode = BlendMode.SRC
                canvas.drawImageRect(image, Rect.makeWH(image.width.toFloat(), image.height.toFloat()),
                    Rect.makeWH(width.toFloat(), height.toFloat()), SamplingMode.LINEAR, paint, strict = false)
            }
        }
        resized.setImmutable()
        resized.asComposeImageBitmap()
    }
}

/** Resolve the same resource variant as painterResource, including vector XML. */
suspend fun drawableBitmap(
    id: Int,
    night: Boolean,
    targetDpi: Int = 320,
    direction: LayoutDirection = LayoutDirection.Ltr,
): Bitmap? {
    val file = drawableFile(id, night, targetDpi) ?: return null
    return file.loadBitmap(targetDpi, direction)
}

private suspend fun DrawableFile.loadBitmap(targetDpi: Int, direction: LayoutDirection): Bitmap? {
    val key = "$path:$targetDpi:$direction"
    bitmaps[key]?.let { return it }
    val bytes = AppResources.styledDrawableData(path) ?: fetchBytes("res/$path") ?: return null
    return drawableBitmap(this, bytes, targetDpi, direction)
}

private fun drawableBitmap(file: DrawableFile, bytes: ByteArray, targetDpi: Int, direction: LayoutDirection): Bitmap {
    val key = "${file.path}:$targetDpi:$direction"
    bitmaps[key]?.let { return it }
    val bitmap = when (file.path.substringAfterLast('.')) {
        "xml", "svg" -> {
            val density = Density(targetDpi / 160f)
            val painter = if (file.path.endsWith(".xml")) {
                // Same construction as rememberVectorPainter(ImageVector) in Compose UI 1.13.
                val vector = bytes.decodeToImageVector(density)
                val root = GroupComponent().apply { createGroupComponent(vector.root) }
                createVectorPainterFromImageVector(density, vector, root)
            } else bytes.decodeToSvgPainter(density)
            val size = painter.intrinsicSize
            val pixels = ImageBitmap(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1))
            val bounds = Size(pixels.width.toFloat(), pixels.height.toFloat())
            CanvasDrawScope().draw(density, direction, androidx.compose.ui.graphics.Canvas(pixels), bounds) {
                with(painter) { draw(bounds) }
            }
            pixels.asSkiaBitmap()
        }
        else -> {
            val decoded = Image.makeFromEncoded(bytes).use { Bitmap.makeFromImage(it) }
            if (file.dpi == 0 || file.dpi == targetDpi) decoded
            else resizeBitmap(decoded.asComposeImageBitmap(), targetDpi.toFloat() / file.dpi).asSkiaBitmap()
        }
    }
    bitmap.setImmutable()
    bitmaps[key] = bitmap
    return bitmap
}

internal fun styledDrawable(id: Int, night: Boolean, targetDpi: Int): Drawable? {
    val file = drawableFile(id, night, targetDpi) ?: return null
    val bytes = AppResources.styledDrawableData(file.path) ?: return null
    val bitmap = drawableBitmap(file, bytes, targetDpi, LayoutDirection.Ltr)
    return object : Drawable() {
        override val intrinsicWidth get() = bitmap.width
        override val intrinsicHeight get() = bitmap.height

        override fun draw(canvas: android.graphics.Canvas) {
            Image.makeFromBitmap(bitmap).use { image ->
                FrameworkCanvas.skiaCanvas(canvas.nativeCanvasWrapper).drawImageRect(image,
                    Rect.makeWH(image.width.toFloat(), image.height.toFloat()),
                    Rect.makeLTRB(bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat()),
                    SamplingMode.LINEAR, null, strict = false)
            }
        }
    }
}
