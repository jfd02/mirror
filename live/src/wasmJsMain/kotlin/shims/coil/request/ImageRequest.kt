package coil.request

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import coil.memory.MemoryCache
import coil3.BitmapImage
import coil3.PlatformContext
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.DrawScopeSizeResolver
import coil3.decode.Decoder
import coil3.request.ImageRequest as Request
import coil3.request.crossfade
import coil3.request.transformations
import coil3.size.Size
import coil3.transform.Transformation
import mirror.compat.rememberCoilDrawable
import mirror.live.drawableFile
import mirror.live.explicitCoil2CacheKey
import mirror.live.imageUrl
import mirror.live.isBitmapFile
import mirror.live.realImages
import kotlinx.coroutines.withTimeoutOrNull

class ImageRequest private constructor(
    val data: Any?,
    private val request: Request,
    private val placeholder: Int?,
    private val error: Int?,
    private val fallback: Int?,
    val memoryCacheKey: MemoryCache.Key?,
    val placeholderMemoryCacheKey: MemoryCache.Key?,
    val parameters: Parameters,
) {
    val diskCacheKey: String? get() = request.diskCacheKey
    val decoderFactory: Decoder.Factory? get() = request.decoderFactory

    // Coil 2 shows a request's placeholder drawable in a Studio preview when the call passes no placeholder painter.
    @Composable
    internal fun previewPlaceholder(): Painter? = placeholder?.let { painterResource(it) }

    @Composable
    internal fun asRequest(): Request {
        val loading = placeholder?.let { rememberCoilDrawable(it) }
        val failed = error?.let { rememberCoilDrawable(it) }
        val missing = fallback?.let { rememberCoilDrawable(it) }
        val model = if (data is Int) drawableModel(data) else data
        val builder = request.newBuilder().data(model).placeholder(loading).error(failed).fallback(missing)
        if (mirror.live.LocalImageLoads.current?.drawsWhileLoading == false) builder.crossfade(false)
        return builder.build()
    }

    @Suppress("UNUSED_PARAMETER")
    class Builder(context: Context) {
        private val builder = Request.Builder(PlatformContext.INSTANCE)
        private var data: Any? = null
        private var placeholder: Int? = null
        private var error: Int? = null
        private var fallback: Int? = null
        private var memoryCacheKey: MemoryCache.Key? = null
        private var placeholderMemoryCacheKey: MemoryCache.Key? = null
        private val parameters = Parameters.Builder()
        fun data(data: Any?) = apply { this.data = data }
        fun crossfade(enable: Boolean) = crossfade(if (enable) 100 else 0)
        fun crossfade(durationMillis: Int) = apply { builder.crossfade(durationMillis.coerceAtLeast(0)) }
        fun memoryCacheKey(key: String?) = memoryCacheKey(key?.let { MemoryCache.Key(it) })
        fun memoryCacheKey(key: MemoryCache.Key?) = apply { memoryCacheKey = key }
        fun diskCacheKey(key: String?) = apply { builder.diskCacheKey(key) }
        fun placeholderMemoryCacheKey(key: String?) = placeholderMemoryCacheKey(key?.let { MemoryCache.Key(it) })
        fun placeholderMemoryCacheKey(key: MemoryCache.Key?) = apply { placeholderMemoryCacheKey = key }
        fun decoderFactory(factory: Decoder.Factory) = apply { builder.decoderFactory(factory) }
        fun setParameter(key: String, value: Any?, memoryCacheKey: String? = value?.toString()) = apply {
            parameters.set(key, value, memoryCacheKey)
        }
        fun placeholder(drawableResId: Int) = apply { placeholder = drawableResId }
        fun error(drawableResId: Int) = apply { error = drawableResId }
        fun fallback(drawableResId: Int) = apply { fallback = drawableResId }
        fun size(width: Int, height: Int) = apply { builder.size(width, height) }
        fun size(size: Int) = size(size, size)
        fun transformations(vararg transformations: Transformation) = transformations(transformations.toList())
        fun transformations(transformations: List<Transformation>) = apply { builder.transformations(transformations) }
        fun allowHardware(enable: Boolean) = apply {}
        fun build(): ImageRequest {
            val params = parameters.build()
            val key = memoryCacheKey
            builder.data(data).memoryCacheKey(key?.asPlatformKey())
                .placeholderMemoryCacheKey(placeholderMemoryCacheKey?.asPlatformKey())
            builder.extras[explicitCoil2CacheKey] = key != null
            if (key == null) builder.memoryCacheKeyExtras(params.memoryCacheKeys())
            return ImageRequest(data, builder.build(), placeholder, error, fallback, key, placeholderMemoryCacheKey, params)
        }
    }
}

@Composable
private fun drawableModel(id: Int): Any {
    // Keep the encoded resource until Coil resolves layout constraints.
    val file = drawableFile(id, isSystemInDarkTheme())
    if (file != null && file.isBitmapFile) return file
    return (rememberCoilDrawable(id) as? BitmapImage)?.bitmap ?: id
}

@Composable
internal fun Any?.coilModel(): Any? = when {
    this is Int && useImageModel() -> drawableModel(this)
    this !is ImageRequest -> this
    useImageModel() -> asRequest()
    else -> data
}

// Coil 2 displays the supplied Studio placeholder before delegating to
// Coil 3. Track the original model here, including the placeholder path.
@Composable
internal fun Any?.useImageModel(): Boolean {
    val model = if (this is ImageRequest) data else this
    // The still capture enables image models to mark deferred photos. A null
    // model still follows Coil 2's inspection placeholder path in that pass.
    if (model == null && LocalInspectionMode.current) return false
    val loads = mirror.live.LocalImageLoads.current
    if (loads != null) {
        if (model is Int) loads.localModel = true
        if (model?.imageUrl() != null) loads.remote = true
    }
    return realImages || (mirror.live.packagedModels && model is Int)
}

// A standalone painter has no layout modifier to supply constraints. Coil
// connects this resolver to its first draw. A caller may instead await a
// success state before drawing, so fall back to Coil's intrinsic size then.
@OptIn(ExperimentalCoilApi::class)
private class PainterSize(
    private val drawSize: DrawScopeSizeResolver = DrawScopeSizeResolver(),
) : DrawScopeSizeResolver by drawSize {
    override suspend fun size(): Size = withTimeoutOrNull(250) { drawSize.size() } ?: Size.ORIGINAL
}

@Composable
internal fun Any?.coilPainterModel(): Any? {
    val model = coilModel()
    // Frozen recordings settle before drawing. Never wait for their first draw.
    if (model == null || !realImages || mirror.live.LocalImageLoads.current?.drawsWhileLoading == false) return model
    if (model is Request && model.defined.sizeResolver != null) return model
    return remember(model) {
        val builder = if (model is Request) model.newBuilder() else Request.Builder(PlatformContext.INSTANCE).data(model)
        builder.size(PainterSize()).build()
    }
}
