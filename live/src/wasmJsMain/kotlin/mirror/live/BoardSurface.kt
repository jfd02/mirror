package mirror.live

import kotlinx.browser.document
import kotlinx.browser.window
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Pixmap
import org.jetbrains.skia.Surface
import org.jetbrains.skia.impl.use
import org.jetbrains.skiko.SkiaLayer
import org.jetbrains.skiko.SkikoRenderDelegate
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLCanvasElement

/**
 * The board's presentation target. At 1× the verifier's raster backend gives the same antialiasing
 * coverage as its direct draw. At other zoom levels Skia replays into the browser's GPU framebuffer.
 */
internal class BoardSurface(
    private val root: HTMLElement,
    private val draw: (Canvas, Double) -> Unit,
) {
    private val gpuCanvas = canvas()
    private val rasterCanvas = canvas()
    private val gpu = SkiaLayer().apply {
        renderDelegate = SkikoRenderDelegate { canvas, _, _, time ->
            if (current === gpuCanvas) draw(canvas, time / 1_000_000.0)
        }
    }
    private var gpuAttached = false
    private var raster: Surface? = null
    private var pixels = 0
    private var rasterScheduled = false
    private var current: HTMLCanvasElement? = null

    fun resize(width: Int, height: Int, software: Boolean) {
        val element = if (software) rasterCanvas else gpuCanvas
        if (current === element && element.width == width && element.height == height) return

        if (current !== element) {
            current?.remove()
            root.appendChild(element)
            current = element
        }
        element.width = width
        element.height = height
        if (software) {
            // Keep the GL context reusable across zoom changes, with a minimal inactive backbuffer.
            if (gpuAttached && (gpuCanvas.width != 1 || gpuCanvas.height != 1)) {
                gpuCanvas.width = 1
                gpuCanvas.height = 1
                gpu.resize(1, 1)
            }
            raster?.close()
            raster = Surface.makeRasterN32Premul(width, height).also { surface ->
                pixels = Pixmap().use { pixmap ->
                    check(surface.peekPixels(pixmap))
                    check(pixmap.rowBytes == width * 4)
                    pixmap.addr
                }
            }
        } else {
            raster?.close()
            raster = null
            rasterCanvas.width = 0
            rasterCanvas.height = 0
            if (gpuAttached) gpu.resize(width, height)
            else {
                gpu.attachTo(element)
                gpuAttached = true
            }
        }
    }

    fun invalidate() {
        if (current === gpuCanvas) {
            gpu.needRender()
        } else if (raster != null && !rasterScheduled) {
            rasterScheduled = true
            window.requestAnimationFrame { time ->
                rasterScheduled = false
                val surface = raster ?: return@requestAnimationFrame
                val canvas = surface.canvas
                canvas.resetMatrix()
                draw(canvas, time)
                presentRaster(rasterCanvas, pixels, rasterCanvas.width, rasterCanvas.height)
            }
        }
    }

    fun close() {
        current?.remove()
        current = null
        if (gpuAttached) gpu.detach()
        raster?.close()
        raster = null
    }

    private fun canvas() = (document.createElement("canvas") as HTMLCanvasElement).apply {
        id = "board-canvas"
        style.display = "block"
        style.width = "100vw"
        style.height = "100vh"
    }
}

/** Present the opaque viewport Skia just rendered into its raster backbuffer. */
private fun presentRaster(canvas: HTMLCanvasElement, pixels: Int, width: Int, height: Int): Unit =
    js("globalThis.__canvasPresentRaster(canvas, pixels, width, height)")
