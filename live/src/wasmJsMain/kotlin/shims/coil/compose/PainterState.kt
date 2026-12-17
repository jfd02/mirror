package coil.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.DefaultAlpha
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import coil.request.coilPainterModel
import coil3.compose.AsyncImagePainter as CoilPainter
import coil3.compose.AsyncImagePainter.State as CoilState
import coil3.compose.rememberAsyncImagePainter as coilPainter

/** Coil 2 exposes snapshot state directly, while Coil 3 exposes a StateFlow. */
class AsyncImagePainter internal constructor(
    private val delegate: Painter,
    private val snapshot: androidx.compose.runtime.State<CoilState>?,
) : Painter() {
    val state get() = snapshot?.value?.toCoil2() ?: State.Empty
    override val intrinsicSize get() = delegate.intrinsicSize
    private var alpha = DefaultAlpha
    private var colorFilter: ColorFilter? = null

    override fun applyAlpha(alpha: Float): Boolean {
        this.alpha = alpha
        return true
    }

    override fun applyColorFilter(colorFilter: ColorFilter?): Boolean {
        this.colorFilter = colorFilter
        return true
    }

    override fun DrawScope.onDraw() {
        with(delegate) { draw(size, alpha, colorFilter) }
    }

    companion object {
        val DefaultTransform: (State) -> State = { it }
    }

    sealed interface State {
        val painter: Painter?
        data object Empty : State { override val painter: Painter? = null }
        data class Loading(override val painter: Painter?) : State
        data class Success(override val painter: Painter, val result: coil3.request.SuccessResult) : State
        data class Error(override val painter: Painter?, val result: coil3.request.ErrorResult) : State
    }
}

@Composable
internal fun Painter.asCoil2Painter(): AsyncImagePainter {
    val snapshot = (this as? CoilPainter)?.state?.collectAsState()
    return remember(this, snapshot) { AsyncImagePainter(this, snapshot) }
}

@Composable
fun rememberAsyncImagePainter(
    model: Any?,
    contentScale: ContentScale = ContentScale.Fit,
    transform: (AsyncImagePainter.State) -> AsyncImagePainter.State = AsyncImagePainter.DefaultTransform,
    imageLoader: coil3.ImageLoader = defaultLoader(),
    filterQuality: FilterQuality = DrawScope.DefaultFilterQuality,
    onState: (AsyncImagePainter.State) -> Unit,
): AsyncImagePainter = coilPainter(
    model = model.coilPainterModel(),
    imageLoader = imageLoader,
    transform = { transform(it.toCoil2()).toCoil3() },
    filterQuality = filterQuality,
    contentScale = contentScale,
    onState = { onState(it.toCoil2()) },
).asCoil2Painter()

internal fun CoilState.Loading.toCoil2() = AsyncImagePainter.State.Loading(painter)
internal fun CoilState.Success.toCoil2() = AsyncImagePainter.State.Success(painter, result)
internal fun CoilState.Error.toCoil2() = AsyncImagePainter.State.Error(painter, result)

internal fun CoilState.toCoil2(): AsyncImagePainter.State = when (this) {
    CoilState.Empty -> AsyncImagePainter.State.Empty
    is CoilState.Loading -> toCoil2()
    is CoilState.Success -> toCoil2()
    is CoilState.Error -> toCoil2()
}

internal fun AsyncImagePainter.State.toCoil3(): CoilState = when (this) {
    AsyncImagePainter.State.Empty -> CoilState.Empty
    is AsyncImagePainter.State.Loading -> CoilState.Loading(painter)
    is AsyncImagePainter.State.Success -> CoilState.Success(painter, result)
    is AsyncImagePainter.State.Error -> CoilState.Error(painter, result)
}
