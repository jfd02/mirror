package coil.compose

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.DefaultAlpha
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImagePainter.State
import coil.request.coilModel
import coil3.ImageLoader
import coil3.compose.SubcomposeAsyncImageContent as coilContent

class SubcomposeAsyncImageScope internal constructor(
    internal val delegate: coil3.compose.SubcomposeAsyncImageScope,
    val painter: AsyncImagePainter,
) : BoxScope by delegate {
    val contentDescription get() = delegate.contentDescription
    val alignment get() = delegate.alignment
    val contentScale get() = delegate.contentScale
    val alpha get() = delegate.alpha
    val colorFilter get() = delegate.colorFilter
    val clipToBounds get() = delegate.clipToBounds
}

@Composable
private fun coil3.compose.SubcomposeAsyncImageScope.asCoil2Scope() =
    SubcomposeAsyncImageScope(this, painter.asCoil2Painter())

@Composable
fun SubcomposeAsyncImageScope.SubcomposeAsyncImageContent(
    modifier: Modifier = Modifier,
    painter: Painter = this.painter,
    contentDescription: String? = this.contentDescription,
    alignment: Alignment = this.alignment,
    contentScale: ContentScale = this.contentScale,
    alpha: Float = this.alpha,
    colorFilter: ColorFilter? = this.colorFilter,
    clipToBounds: Boolean = this.clipToBounds,
) = delegate.coilContent(modifier, painter, contentDescription, alignment, contentScale, alpha, colorFilter, clipToBounds)

@Composable
fun SubcomposeAsyncImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    transform: (State) -> State = AsyncImagePainter.DefaultTransform,
    loading: @Composable (SubcomposeAsyncImageScope.(State.Loading) -> Unit)? = null,
    success: @Composable (SubcomposeAsyncImageScope.(State.Success) -> Unit)? = null,
    error: @Composable (SubcomposeAsyncImageScope.(State.Error) -> Unit)? = null,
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
) = coil3.compose.SubcomposeAsyncImage(
    model.coilModel(), contentDescription, imageLoader, modifier,
    transform = { transform(it.toCoil2()).toCoil3() },
    loading = loading?.let { slot -> { slot(asCoil2Scope(), it.toCoil2()) } },
    success = success?.let { slot -> { slot(asCoil2Scope(), it.toCoil2()) } },
    error = error?.let { slot -> { slot(asCoil2Scope(), it.toCoil2()) } },
    onLoading = onLoading?.let { notify -> { notify(it.toCoil2()) } },
    onSuccess = onSuccess?.let { notify -> { notify(it.toCoil2()) } },
    onError = onError?.let { notify -> { notify(it.toCoil2()) } },
    alignment = alignment,
    contentScale = contentScale,
    alpha = alpha,
    colorFilter = colorFilter,
    filterQuality = filterQuality,
    clipToBounds = clipToBounds,
)

@Composable
fun SubcomposeAsyncImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    transform: (State) -> State = AsyncImagePainter.DefaultTransform,
    onState: ((State) -> Unit)? = null,
    alignment: Alignment = Alignment.Center,
    contentScale: ContentScale = ContentScale.Fit,
    alpha: Float = DefaultAlpha,
    colorFilter: ColorFilter? = null,
    filterQuality: FilterQuality = DrawScope.DefaultFilterQuality,
    clipToBounds: Boolean = true,
    imageLoader: ImageLoader = defaultLoader(),
    content: @Composable SubcomposeAsyncImageScope.() -> Unit,
) = coil3.compose.SubcomposeAsyncImage(
    model.coilModel(), contentDescription, imageLoader, modifier,
    transform = { transform(it.toCoil2()).toCoil3() },
    onState = onState?.let { notify -> { notify(it.toCoil2()) } },
    alignment = alignment,
    contentScale = contentScale,
    alpha = alpha,
    colorFilter = colorFilter,
    filterQuality = filterQuality,
    clipToBounds = clipToBounds,
) { content(asCoil2Scope()) }
