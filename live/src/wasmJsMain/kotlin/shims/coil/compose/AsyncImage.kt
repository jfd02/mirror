package coil.compose

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.DefaultAlpha
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImagePainter.State
import coil.request.ImageRequest
import coil.request.coilModel
import coil.request.coilPainterModel
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil.request.useImageModel

internal fun defaultLoader() = SingletonImageLoader.get(PlatformContext.INSTANCE)

// Studio previews skip the request and draw its placeholder drawable, as Coil 2 does in inspection mode.
@Composable
private fun Any?.previewPlaceholder(): Painter? = (this as? ImageRequest)?.previewPlaceholder()

@Composable
fun AsyncImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    placeholder: Painter? = null,
    error: Painter? = null,
    fallback: Painter? = error,
    onLoading: ((State.Loading) -> Unit)? = null,
    onSuccess: ((State.Success) -> Unit)? = null,
    onError: ((State.Error) -> Unit)? = null,
    alignment: Alignment = Alignment.Center,
    contentScale: ContentScale = ContentScale.Fit,
    alpha: Float = DefaultAlpha,
    colorFilter: ColorFilter? = null,
    filterQuality: FilterQuality = DrawScope.DefaultFilterQuality,
    clipToBounds: Boolean = true,
    imageLoader: ImageLoader = defaultLoader(),
) {
    val data = model.coilModel()
    if (model.useImageModel()) {
        coil3.compose.AsyncImage(
            data, contentDescription, imageLoader, modifier, placeholder, error, fallback,
            onLoading?.let { { state -> it(state.toCoil2()) } },
            onSuccess?.let { { state -> it(state.toCoil2()) } },
            onError?.let { { state -> it(state.toCoil2()) } },
            alignment, contentScale, alpha, colorFilter, filterQuality, clipToBounds,
        )
        return
    }
    // Preserve Studio's layout, including the empty Box when there is no placeholder.
    val painter = if (!LocalInspectionMode.current && data is Int) painterResource(data)
    else placeholder ?: model.previewPlaceholder()
    if (painter != null) Image(painter, contentDescription, modifier, alignment, contentScale, alpha, colorFilter)
    else Box(modifier)
}

@Composable
fun AsyncImage(
    model: Any?,
    contentDescription: String?,
    imageLoader: ImageLoader = defaultLoader(),
    modifier: Modifier = Modifier,
    transform: (State) -> State = AsyncImagePainter.DefaultTransform,
    onState: ((State) -> Unit)? = null,
    alignment: Alignment = Alignment.Center,
    contentScale: ContentScale = ContentScale.Fit,
    alpha: Float = DefaultAlpha,
    colorFilter: ColorFilter? = null,
    filterQuality: FilterQuality = DrawScope.DefaultFilterQuality,
    clipToBounds: Boolean = true,
) {
    if (!model.useImageModel() && LocalInspectionMode.current) {
        val state = transform(model.previewPlaceholder()?.let { State.Loading(it) } ?: State.Empty)
        val painter = state.painter
        if (painter != null) Image(painter, contentDescription, modifier, alignment, contentScale, alpha, colorFilter)
        else Box(modifier)
        if (onState != null) LaunchedEffect(state) { onState(state) }
        return
    }
    coil3.compose.AsyncImage(
        model = model.coilModel(),
        contentDescription = contentDescription,
        imageLoader = imageLoader,
        modifier = modifier,
        transform = { transform(it.toCoil2()).toCoil3() },
        onState = onState?.let { notify -> { notify(it.toCoil2()) } },
        alignment = alignment,
        contentScale = contentScale,
        alpha = alpha,
        colorFilter = colorFilter,
        filterQuality = filterQuality,
        clipToBounds = clipToBounds,
    )
}

@Composable
fun rememberAsyncImagePainter(
    model: Any?,
    placeholder: Painter? = null,
    error: Painter? = null,
    fallback: Painter? = error,
    onLoading: ((State.Loading) -> Unit)? = null,
    onSuccess: ((State.Success) -> Unit)? = null,
    onError: ((State.Error) -> Unit)? = null,
    contentScale: ContentScale = ContentScale.Fit,
    filterQuality: FilterQuality = DrawScope.DefaultFilterQuality,
    imageLoader: ImageLoader = defaultLoader(),
): AsyncImagePainter {
    val data = model.coilPainterModel()
    if (model.useImageModel()) return coil3.compose.rememberAsyncImagePainter(
        data, imageLoader, placeholder, error, fallback,
        onLoading?.let { { state -> it(state.toCoil2()) } },
        onSuccess?.let { { state -> it(state.toCoil2()) } },
        onError?.let { { state -> it(state.toCoil2()) } },
        contentScale, filterQuality,
    ).asCoil2Painter()
    val painter = if (!LocalInspectionMode.current && data is Int) painterResource(data)
    else placeholder ?: model.previewPlaceholder() ?: ColorPainter(Color.Transparent)
    return painter.asCoil2Painter()
}
