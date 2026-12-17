package coil

import android.content.Context
import coil3.ComponentRegistry
import coil3.ImageLoader as PlatformImageLoader
import coil3.PlatformContext
import coil3.request.crossfade
import coil3.imageLoader as platformImageLoader
import mirror.live.addPreviewImageComponents

val Context.imageLoader: PlatformImageLoader get() = platformImageLoader

class ImageLoader private constructor(delegate: PlatformImageLoader) : PlatformImageLoader by delegate {
    @Suppress("UNUSED_PARAMETER")
    class Builder(context: Context) {
        private val delegate = PlatformImageLoader.Builder(PlatformContext.INSTANCE)
        private var components: ComponentRegistry? = null

        fun components(builder: ComponentRegistry.Builder.() -> Unit) = apply {
            components = previewComponents().apply(builder).build()
        }

        fun crossfade(enable: Boolean) = crossfade(if (enable) 100 else 0)
        fun crossfade(durationMillis: Int) = apply { delegate.crossfade(durationMillis.coerceAtLeast(0)) }

        fun build(): ImageLoader = ImageLoader(
            delegate.components(components ?: previewComponents().build()).build()
        )

        private fun previewComponents() = ComponentRegistry.Builder().apply {
            addPreviewImageComponents(suppressCrossfade = false)
        }
    }
}
