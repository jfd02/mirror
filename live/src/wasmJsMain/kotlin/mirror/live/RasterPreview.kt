@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package mirror.live

import android.os.LocaleList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.composeStackTraceMode
import androidx.compose.runtime.currentComposer
import androidx.compose.runtime.tooling.ComposeStackTraceMode
import androidx.compose.runtime.tooling.CompositionData
import androidx.compose.runtime.tooling.LocalInspectionTables
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.handleCoroutineException
import androidx.compose.ui.graphics.SkiaCanvasHolder
import androidx.compose.ui.platform.FrameRecomposer
import androidx.compose.ui.platform.PlatformContext
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.platform.isDebugInspectorInfoEnabled
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import androidx.compose.ui.scene.CanvasLayersComposeScene
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.toSize
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.IRect
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Picture
import org.jetbrains.skia.PictureRecorder
import org.jetbrains.skia.RTreeFactory
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import org.jetbrains.skia.impl.use
import org.jetbrains.skiko.SkiaLayer
import org.jetbrains.skiko.SkikoRenderDelegate
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLCanvasElement
import org.w3c.dom.HTMLImageElement
import java.util.Locale
import kotlin.io.encoding.Base64
import kotlin.math.roundToInt

internal val interactivePreview get() = drawingPreview?.interactive == true
private var drawingPreview: PreviewScene? = null
private var sceneImplementationRegistered = false

internal fun registerPreviewSceneImplementation() {
    if (!sceneImplementationRegistered) {
        registerSkikoComposeImplementation()
        sceneImplementationRegistered = true
    }
}

/** Runtime-shader blur uses a graphics layer and is too expensive on the Wasm raster surface. */
internal fun requestGpuPreview() {
    drawingPreview?.requiresGpu = true
}

/** Capture the same settled preview window and crop used by the WASM board. */
internal fun rasterizePreview(
    root: HTMLElement,
    scope: CoroutineScope,
    entry: PreviewEntry,
    screen: Screen,
    dark: Boolean,
    inspection: Boolean,
    clockMs: Int,
    markersOnly: Boolean = false,
    onReady: () -> Unit,
) {
    val density = window.devicePixelRatio.toFloat()
    fun failed(error: Throwable) {
        val message = error.message ?: error.toString()
        document.getElementById("status")?.textContent = "Live preview failed: $message"
    }
    val preview = try {
        // Verification has its own readiness timeout. Publishing a placeholder here
        // would freeze the wrong layout and cancel the resource job on scene close.
        PreviewSession("", entry, screen, dark, density, inspection, clockMs, resourceTimeoutMillis = null)
    } catch (error: Throwable) {
        failed(error)
        return
    }
    fun publish(png: String, size: IntSize, placeholders: String? = null) {
        preview.close()
        if (markersOnly) {
            document.body?.setAttribute("data-bounds", "0,0,${size.width / density},${size.height / density}")
            document.body?.setAttribute("data-placeholders", checkNotNull(placeholders))
            onReady()
            return
        }
        val image = document.createElement("img") as HTMLImageElement
        image.style.display = "block"
        image.style.width = (size.width / density).toString() + "px"
        image.style.height = (size.height / density).toString() + "px"
        image.addEventListener("load", {
            root.textContent = ""
            root.appendChild(image)
            document.body?.setAttribute("data-bounds", listOf(0, 0, size.width / density, size.height / density).joinToString(","))
            onReady()
        })
        image.src = "data:image/png;base64," + png
    }

    fun render() {
        try {
            if (!preview.settle(scope, steps = 12, budgetMillis = 8.0)) {
                window.requestAnimationFrame { render() }
                return
            }
            val crop = preview.crop()
            val size = crop.bounds.size
            check(size.width > 0 && size.height > 0) { "no content bounds" }
            val placeholders = if (markersOnly) preview.scene.placeholders(crop) else null
            if (placeholders?.isEmpty() == true) {
                publish("", size, "[]")
                return
            }
            if (preview.scene.requiresGpu) {
                captureOnGpu(size, { canvas ->
                    canvas.clear(Color.TRANSPARENT)
                    preview.atTime { preview.scene.draw(canvas, crop) }
                }) { publish(it, size, placeholders?.toString()) }
            } else {
                publish(preview.atTime { preview.scene.raster(crop) }, size, placeholders?.toString())
            }
        } catch (error: Throwable) {
            preview.close()
            failed(error)
        }
    }
    window.requestAnimationFrame { render() }
}

internal class PreviewCrop(
    val bounds: IntRect,
    val origin: IntOffset,
    val overlay: Boolean,
    val standaloneDialog: SemanticsNode? = null,
    val offset: IntOffset = IntOffset.Zero,
)

/** One Android-style window, including its Compose popup and dialog layers. */
@OptIn(InternalCoroutinesApi::class)
internal class PreviewScene(
    private var size: IntSize,
    scale: Float,
    private val module: String,
    locale: Locale = Locale.getDefault(),
    invalidate: () -> Unit = {},
    platform: PlatformContext = PlatformContext.Empty(),
    frozen: Boolean = true,
    onUnported: ((String) -> Unit)? = null,
    content: @Composable PreviewScene.() -> Unit,
) : AutoCloseable {
    val interactive = !frozen
    var requiresGpu = false
        internal set

    private val density = Density(scale)
    private var locales = LocaleList.Companion.Defaults(locale)
    private val random = PreviewRandom.stream(frozen)
    private val windows = PreviewWindows()
    private val placeholderPlacements = linkedSetOf<PlacedPlaceholder>()
    private val inspectionTables = linkedSetOf<CompositionData>()
    private val windowSize = androidx.compose.runtime.mutableStateOf(size)
    val hasAttachedWindow get() = windows.hasAttachedWindow
    private val previewWindow = object : WindowInfo {
        override val isWindowFocused: Boolean get() = !frozen || windows.hasAttachedWindow
        override val containerSize get() = windowSize.value
        override val containerDpSize get() = with(density) { containerSize.toSize().toDpSize() }
    }
    private val platformContext = object : PlatformContext by platform {
        override val windowInfo = previewWindow
        override val semanticsOwnerListener = windows
        override fun requestFocus(): Boolean = if (frozen) windows.hasAttachedWindow else platform.requestFocus()
    }
    init { registerPreviewSceneImplementation() }

    private val dispatcher = if (frozen) PreviewDispatcher() else null
    private val coroutineContext = if (onUnported == null) dispatcher ?: Dispatchers.Unconfined
        else PreviewInteractionDispatcher(onUnported) + CoroutineExceptionHandler { context, error ->
            if (error is UnportedCall) onUnported(error.message.orEmpty())
            else handleCoroutineException(context.minusKey(CoroutineExceptionHandler), error)
        }
    private val recomposer = FrameRecomposer(coroutineContext, invalidate)
    val scene = CanvasLayersComposeScene(
        frameRecomposer = recomposer, density = density, size = size, platformContext = platformContext,
        invalidateLayout = invalidate, invalidateDraw = invalidate,
    )

    init {
        try {
            inModule {
                scene.setContent {
                    CompositionLocalProvider(LocalPreviewPlaceholders provides placeholderPlacements) {
                        if (interactive) {
                            inspectionTables.add(currentComposer.compositionData)
                            CompositionLocalProvider(LocalInspectionTables provides inspectionTables) { content() }
                        } else content()
                    }
                }
            }
        } catch (error: Throwable) {
            close()
            throw error
        }
    }

    fun language(locale: Locale) {
        locales = LocaleList.Companion.Defaults(locale)
    }

    fun resize(next: IntSize) {
        windowSize.value = next
        size = next
        scene.size = next
    }

    fun initialLayout() = inModule { scene.measureAndLayout() }

    fun advance(timestamp: Double, elapsedMillis: Long = 0L) = inModule {
        dispatcher?.advanceTo(elapsedMillis)
        recomposer.performFrame((timestamp * 1_000_000).toLong())
        scene.measureAndLayout()
    }

    fun placeholders(crop: PreviewCrop) = placeholderBounds(placeholderPlacements, crop, density.density)

    fun inspect(crop: PreviewCrop) = inModule {
        devTree(windows.roots(), crop, density.density, placeholders(crop), inspectionTables)
    }

    fun crop(frame: IntRect?, keyboardVisible: Boolean): PreviewCrop {
        val overlays = windows.overlays()
        if (interactive && overlays.isNotEmpty()) {
            return windowCrop(size, frame, overlays, keyboardVisible)
        }
        val standaloneDialog = overlays.singleOrNull()?.takeIf {
            frame == null && it.config.contains(SemanticsProperties.IsDialog)
        }
        val directBounds = standaloneDialog?.contentBounds()
        if (directBounds != null) {
            val origin = standaloneDialog.layoutNode.outerCoordinator.position + directBounds.topLeft
            return PreviewCrop(IntRect(IntOffset.Zero, directBounds.size), origin, true, standaloneDialog)
        }
        if (overlays.isNotEmpty()) {
            val bounds = (listOfNotNull(frame) + overlays.mapNotNull { it.overlayBounds() }).reduceOrNull { a, b ->
                IntRect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom))
            }
            if (bounds != null) return PreviewCrop(IntRect(IntOffset.Zero, bounds.size), bounds.topLeft, true)
        }
        val bounds = frame ?: IntRect(IntOffset.Zero, IntSize.Zero)
        return PreviewCrop(bounds, bounds.topLeft, false)
    }

    fun draw(canvas: Canvas, crop: PreviewCrop, offset: IntOffset = crop.origin) = inModule {
        val save = canvas.save()
        try {
            SkiaCanvasHolder(canvas).drawInto(canvas) {
                translate(-offset.x.toFloat(), -offset.y.toFloat())
                val node = crop.standaloneDialog?.layoutNode
                // Interactive dialog layers depend on the scene's draw pass
                // to observe state changes and invalidate cached graphics.
                if (node == null || interactive) scene.draw(this) else node.draw(this, graphicsLayer = null)
            }
        } finally {
            canvas.restoreToCount(save)
        }
    }

    fun raster(crop: PreviewCrop, background: Int = Color.TRANSPARENT): String {
        val captureSize = if (crop.overlay) crop.bounds.size else size
        val offset = if (crop.overlay) crop.origin else IntOffset.Zero
        val subset = crop.bounds.takeUnless { crop.overlay }
        return rasterPreview(captureSize, subset, background) { canvas -> draw(canvas, crop, offset) }
    }

    fun record(crop: PreviewCrop): Picture = PictureRecorder().use { recorder ->
        val bounds = if (crop.overlay) Rect.makeWH(crop.bounds.width.toFloat(), crop.bounds.height.toFloat())
        else Rect.makeXYWH(-crop.origin.x.toFloat(), -crop.origin.y.toFloat(), size.width.toFloat(), size.height.toFloat())
        RTreeFactory().use { spatialIndex ->
            val canvas = recorder.beginRecording(bounds, spatialIndex)
            draw(canvas, crop)
            recorder.finishRecordingAsPicture()
        }
    }

    fun <T> inModule(block: () -> T): T {
        val previous = previewModule
        val previousPreview = drawingPreview
        val previousInspector = isDebugInspectorInfoEnabled
        val previousTrace = composeStackTraceMode
        previewModule = module
        drawingPreview = this
        if (interactive) {
            isDebugInspectorInfoEnabled = true
            composeStackTraceMode = ComposeStackTraceMode.SourceInformation
        }
        try {
            return PreviewRandom.withStream(random) { locales.use(block) }
        } finally {
            previewModule = previous
            drawingPreview = previousPreview
            isDebugInspectorInfoEnabled = previousInspector
            composeStackTraceMode = previousTrace
        }
    }

    override fun close() = inModule {
        try { scene.close() } finally { recomposer.close() }
    }
}

internal fun rasterPreview(size: IntSize, crop: IntRect? = null, background: Int = Color.TRANSPARENT,
                           draw: (Canvas) -> Unit): String =
    Surface.makeRasterN32Premul(size.width, size.height).use { surface ->
        val canvas = surface.canvas
        canvas.clear(background)
        draw(canvas)
        val image = if (crop == null) surface.makeImageSnapshot() else checkNotNull(
            surface.makeImageSnapshot(IRect.makeLTRB(crop.left, crop.top, crop.right, crop.bottom)),
        )
        image.use(Image::encodePreview)
    }

internal fun SemanticsNode.overlayBounds(): IntRect? {
    val content = contentBounds() ?: return null
    val position = positionInWindow
    val x = position.x.roundToInt()
    val y = position.y.roundToInt()
    return IntRect(content.left + x, content.top + y, content.right + x, content.bottom + y)
}

private fun SemanticsNode.contentBounds(): IntRect? {
    // Skiko gives both dialog and popup layouts the scene size, then places their content within it.
    val children = layoutNode.children.filter { it.isPlaced }.map { it.outerCoordinator }
    if (children.isEmpty()) return null
    val bounds = IntRect(
        left = children.minOf { it.position.x },
        top = children.minOf { it.position.y },
        right = children.maxOf { it.position.x + it.width },
        bottom = children.maxOf { it.position.y + it.height },
    )
    return bounds.takeIf { it.width > 0 && it.height > 0 }
}

private fun captureOnGpu(size: IntSize, draw: (Canvas) -> Unit, onCapture: (String) -> Unit) {
    val element = (document.createElement("canvas") as HTMLCanvasElement).apply {
        width = size.width
        height = size.height
    }
    val layer = SkiaLayer()
    layer.renderDelegate = SkikoRenderDelegate { canvas, _, _, _ ->
        val png = Bitmap().use { bitmap ->
            check(bitmap.allocPixels(ImageInfo.makeN32Premul(size.width, size.height)))
            draw(canvas)
            check(canvas.readPixels(bitmap, 0, 0))
            Image.makeFromBitmap(bitmap).use(Image::encodePreview)
        }
        // Skiko flushes the frame after the delegate returns.
        window.requestAnimationFrame {
            layer.detach()
            onCapture(png)
        }
    }
    layer.attachTo(element)
    layer.needRender()
}

internal fun Image.encodePreview(): String =
    checkNotNull(encodeToData(EncodedImageFormat.PNG)).use { Base64.encode(it.bytes) }

private class PreviewWindows : PlatformContext.SemanticsOwnerListener {
    private val owners = mutableListOf<SemanticsOwner>()
    private val layered = androidx.compose.runtime.mutableStateOf(false)
    val hasAttachedWindow get() = layered.value

    override fun onSemanticsOwnerAppended(semanticsOwner: SemanticsOwner) {
        owners += semanticsOwner
        layered.value = owners.size > 1
    }

    override fun onSemanticsOwnerRemoved(semanticsOwner: SemanticsOwner) {
        owners -= semanticsOwner
        layered.value = owners.size > 1
    }

    override fun onSemanticsChange(semanticsOwner: SemanticsOwner) = Unit
    override fun onLayoutChange(semanticsOwner: SemanticsOwner, semanticsNodeId: Int) = Unit

    fun roots() = owners.map { it.unmergedRootSemanticsNode }

    fun overlays(): List<SemanticsNode> =
        owners.drop(1).mapNotNull { it.unmergedRootSemanticsNode.findOverlay() }

    private fun SemanticsNode.findOverlay(): SemanticsNode? {
        if (config.contains(SemanticsProperties.IsDialog) || config.contains(SemanticsProperties.IsPopup)) return this
        return children.firstNotNullOfOrNull { it.findOverlay() }
    }
}
