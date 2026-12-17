package mirror.live

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ImageInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.decode.DataSource
import coil3.compose.AsyncImagePainter.State
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import coil3.compose.asPainter
import coil3.request.ErrorResult
import coil3.request.NullRequestData
import coil3.request.NullRequestDataException
import coil3.request.SuccessResult
import coil3.request.crossfade
import coil3.request.resolvePlaceholder
import kotlin.math.roundToInt

// Only the offline display-layout probe installs this hook. Mark the
// actual clipped image pixels without requesting a URL at build time.
internal val markingImages: Boolean get() = hasImageMarker()
private fun hasImageMarker(): Boolean = js("typeof globalThis.__canvasBoardPhoto === 'function'")
private fun imageMarker(url: String): Int = js("globalThis.__canvasBoardPhoto(url)")
private val markerImage by lazy {
    Bitmap().apply { check(allocPixels(ImageInfo.makeN32Premul(1, 1))) }.asImage()
}

@OptIn(ExperimentalCoilApi::class)
@Composable
internal fun WithAndroidImagePreview(night: Boolean, content: @Composable () -> Unit) {
    val loads = LocalImageLoads.current
    val dpi = (LocalDensity.current.density * 160).roundToInt()
    val handler = remember(night, dpi, loads) { androidImagePreviewHandler(night, dpi, loads) }
    CompositionLocalProvider(LocalAsyncImagePreviewHandler provides handler, content = content)
}

@OptIn(ExperimentalCoilApi::class)
private fun androidImagePreviewHandler(night: Boolean, dpi: Int, loads: ImageLoads?) = AsyncImagePreviewHandler { loader, original ->
    val request = original.resolvePlaceholder(night)
    val data = request.data
    val url = data.imageUrl()
    loads?.dependsOnMode = true
    if (loads != null && url != null) loads.remote = true
    if (loads != null && (data is Int || data is DrawableFile)) loads.localModel = true
    if (markingImages && url != null) {
        val painter = ColorPainter(Color(imageMarker(url)))
        return@AsyncImagePreviewHandler State.Success(painter, SuccessResult(markerImage, request, DataSource.MEMORY))
    }
    if (imagesEnabled || (packagedModels && url == null)) {
        val file = when (data) {
            is DrawableFile -> data
            is Int -> drawableFile(data, night, dpi)?.takeIf { it.isBitmapFile }
            else -> null
        }
        // Keep Coil's size resolver, targets, painter state, listeners, caches and transformation chain.
        if (loads != null) {
            if (packagedModels && file != null && loads.drawables.size < 12) loads.drawables.add(file.path)
            loads.pending++
            if (file != null) loads.pendingDrawables++
        }
        try {
            val builder = request.newBuilder().crossfade(false)
            if (file != null || url != null) {
                val size = request.sizeResolver.size()
                builder.size(size).cacheAtSize(request, file, size)
                if (file != null) builder.data(file).fetcherFactory(drawableImages)
                else builder.fetcherFactory(webImages)
            }
            val state = AsyncImagePreviewHandler.Default.handle(loader, builder.build())
            if (url != null && loads != null) {
                when {
                    state !is State.Success -> loads.failures++
                    packagedImage(url) -> loads.packaged++
                    else -> loads.successes++
                }
            }
            state
        } finally {
            if (loads != null) {
                loads.pending--
                if (file != null) loads.pendingDrawables--
            }
        }
    } else when (data) {
        NullRequestData -> {
            val updated = request.newBuilder().defaults(loader.defaults).build()
            val image = updated.fallback()
            State.Error(image?.asPainter(updated.context), ErrorResult(image, updated, NullRequestDataException()))
        }
        is Int -> {
            val image = drawableBitmap(data, night)?.asImage()
            if (image != null) State.Success(image.asPainter(request.context), SuccessResult(image, request))
            else AsyncImagePreviewHandler.Default.handle(loader, request)
        }
        else -> AsyncImagePreviewHandler.Default.handle(loader, request)
    }
}
