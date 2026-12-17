package mirror.compat

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import coil3.Image
import coil3.PlatformContext
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.request.ImageRequest
import mirror.live.LocalImageLoads
import mirror.live.imagesEnabled
import kotlin.math.roundToInt

fun coilImageRequestBuilder(context: Context): ImageRequest.Builder = ImageRequest.Builder(PlatformContext.INSTANCE)

fun coilImageRequestBuilder(context: PlatformContext): ImageRequest.Builder = ImageRequest.Builder(context)

fun coilImageRequestBuilder(request: ImageRequest): ImageRequest.Builder = request.newBuilder()

/** Resolves an Android drawable at the preview's resource density before building the Coil request. */
@Composable
fun rememberCoilDrawable(id: Int): Image? {
    val painter = painterResource(id)
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val size = painter.intrinsicSize
    if (!size.isSpecified || size.width < 1 || size.height < 1) return null
    return remember(painter, density, direction, size) {
        rasterizeCoilPainter(painter, density, direction, size)
    }
}

private fun rasterizeCoilPainter(painter: Painter, density: Density, direction: LayoutDirection, size: Size): Image {
    val bitmap = ImageBitmap(size.width.roundToInt(), size.height.roundToInt())
    CanvasDrawScope().draw(density, direction, Canvas(bitmap), Size(bitmap.width.toFloat(), bitmap.height.toFloat())) {
        with(painter) { draw(this@draw.size) }
    }
    return bitmap.asSkiaBitmap().apply { setImmutable() }.asImage()
}

// The supplied handler may suspend while loading local drawables. Keep the scene
// alive until it publishes its own result, including cancellation and failure.
@OptIn(ExperimentalCoilApi::class)
@Composable
infix fun ProvidableCompositionLocal<AsyncImagePreviewHandler>.providesImagePreview(
    preview: AsyncImagePreviewHandler,
): androidx.compose.runtime.ProvidedValue<AsyncImagePreviewHandler> {
    if (imagesEnabled) return this provides current
    val loads = LocalImageLoads.current ?: return this provides preview
    return this provides remember(preview, loads) {
        AsyncImagePreviewHandler { loader, request ->
            // Installing a theme handler alone does not make a picture image-dependent.
            loads.dependsOnMode = true
            loads.pendingDrawables++
            try {
                preview.handle(loader, request)
            } finally {
                loads.pendingDrawables--
            }
        }
    }
}
