package mirror.live

import androidx.compose.runtime.staticCompositionLocalOf
import coil3.ComponentRegistry
import coil3.Extras
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.intercept.Interceptor
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Size
import kotlin.js.Promise
import kotlinx.coroutines.await
import okio.Buffer
import org.khronos.webgl.ArrayBuffer
import org.khronos.webgl.Int8Array
import org.khronos.webgl.get

// Each renderer has its own browsing context. Verification never installs the network fetcher.
internal var packagedModels = false
internal var imagesEnabled = false
    private set

// Coil 2 inspection branches can substitute a placeholder before a request is created.
internal val realImages: Boolean
    @androidx.compose.runtime.Composable get() {
        LocalImageLoads.current?.dependsOnMode = true
        return imagesEnabled || markingImages
    }

internal class ImageLoads(val drawsWhileLoading: Boolean = true) {
    var remote = false
    var localModel = false
    val drawables = linkedSetOf<String>()
    var dependsOnMode = false
    private val started = kotlinx.browser.window.performance.now()
    val timedOut get() = kotlinx.browser.window.performance.now() - started > 15000
    // Local vector painters need composition frames to publish their state. Only park network loads.
    var pendingDrawables = 0
    var pending = 0
    var successes = 0
    var failures = 0
    var packaged = 0
}

internal val LocalImageLoads = staticCompositionLocalOf<ImageLoads?> { null }

private var proxy = false

internal fun enableImages(useProxy: Boolean) {
    imagesEnabled = true
    proxy = useProxy
    // App mode bypasses Compose's preview handler.
    SingletonImageLoader.setSafe { context ->
        ImageLoader.Builder(context).components { addPreviewImageComponents() }.build()
    }
}

internal val explicitCoil2CacheKey = Extras.Key(false)

internal fun ComponentRegistry.Builder.addPreviewImageComponents(suppressCrossfade: Boolean = true) {
    if (!imagesEnabled) return
    add(webImages)
    add(drawableImages)
    add(Interceptor { chain ->
        val request = chain.request
        val builder = request.newBuilder()
        if (suppressCrossfade) builder.crossfade(false)
        val data = request.data
        if (request.extras[explicitCoil2CacheKey] != true && (data is DrawableFile || data.imageUrl() != null)) {
            builder.cacheAtSize(request, data as? DrawableFile, chain.size)
        }
        chain.withRequest(builder.build()).proceed()
    })
}

// Coil maps strings to coil3.Uri. Android Uri, java.net.URL and OkHttp HttpUrl also
// expose their encoded URL via toString. Leave non-HTTP models to the other fetchers.
internal fun Any.imageUrl(): String? = toString().takeIf {
    it.startsWith("https://", true) || it.startsWith("http://", true)
}

// Compose Res.getUri returns an absolute URL even for files inside this live bundle.
internal fun packagedImage(url: String): Boolean = js("""{
    try {
        const target = new URL(url).href;
        return ['composeResources/', 'res/'].some(path => target.startsWith(new URL(path, location.href).href));
    } catch (_) { return false; }
}""")

internal val webImages = Fetcher.Factory<Any> { data, options, _ ->
    val url = data.imageUrl() ?: return@Factory null
    Fetcher {
        val local = packagedImage(url)
        val bytes = Int8Array(download(url, proxy && !local).await<ArrayBuffer>())
        SourceFetchResult(
            source = ImageSource(Buffer().write(ByteArray(bytes.length) { bytes[it] }), options.fileSystem),
            mimeType = null,
            dataSource = if (local) DataSource.DISK else DataSource.NETWORK,
        )
    }
}

// Bound the body while streaming even when the host omits Content-Length. Never
// retry a refused proxy request directly from the viewer's network.
private fun download(url: String, proxy: Boolean): Promise<ArrayBuffer> = js("""(async () => {
    const target = new URL(url);
    if (target.username || target.password) throw Error('URL credentials');
    const limit = 10 * 1024 * 1024;
    const response = await fetch(proxy ? '/img?u=' + encodeURIComponent(url) : target, {
        credentials: 'omit', referrerPolicy: 'no-referrer', signal: AbortSignal.timeout(12000)
    });
    if (!response.ok || !/^image\//i.test(response.headers.get('content-type') || '') ||
        Number(response.headers.get('content-length')) > limit) {
        await response.body?.cancel();
        throw Error('Invalid image response');
    }
    const reader = response.body.getReader();
    let size = 0;
    const chunks = [];
    for (;;) {
        const {done, value} = await reader.read();
        if (done) break;
        size += value.length;
        if (size > limit) {
            await reader.cancel();
            throw Error('Image too large');
        }
        chunks.push(value);
    }
    const type = response.headers.get('content-type').split(';')[0].trim().toLowerCase();
    const blob = new Blob(chunks, {type});
    if (type !== 'image/svg+xml') return blob.arrayBuffer();

    // SVG is not supported by Coil's Wasm bitmap decoder. Rasterize in the browser's
    // isolated image context (no scripts or external resources), then let Coil size it.
    const image = new Image();
    image.src = URL.createObjectURL(blob);
    try {
        await image.decode();
        const ratio = image.naturalWidth / image.naturalHeight;
        const width = Math.max(1, Math.round(1024 * Math.min(1, ratio)));
        const height = Math.max(1, Math.round(1024 * Math.min(1, 1 / ratio)));
        const canvas = new OffscreenCanvas(width, height);
        canvas.getContext('2d').drawImage(image, 0, 0, width, height);
        return (await canvas.convertToBlob()).arrayBuffer();
    } finally {
        URL.revokeObjectURL(image.src);
    }
})()""")

internal val DrawableFile.isBitmapFile: Boolean
    get() = !path.endsWith(".xml") && !path.endsWith(".svg")

// Coil measures Compose constraints in physical pixels. Keep thumbnails and
// detail pictures separate even with INEXACT precision (which otherwise
// allows reusing a much larger cached bitmap for a thumbnail).
internal fun ImageRequest.Builder.cacheAtSize(request: ImageRequest, file: DrawableFile?, size: Size) {
    if (file != null && request.memoryCacheKey == null) memoryCacheKey("res/${file.path}")
    memoryCacheKeyExtra("canvas.size", "$size/${request.scale}")
}

// Give the stock Wasm decoder the encoded bytes, just like a proxy
// response. Its worker decodes directly to the resolved target dimensions
// and installs that buffer, avoiding a full Skia Image -> Bitmap readback.
internal val drawableImages = Fetcher.Factory<DrawableFile> { file, options, _ ->
    Fetcher {
        val bytes = checkNotNull(fetchBytes("res/${file.path}"))
        SourceFetchResult(ImageSource(Buffer().write(bytes), options.fileSystem), null, DataSource.DISK)
    }
}
