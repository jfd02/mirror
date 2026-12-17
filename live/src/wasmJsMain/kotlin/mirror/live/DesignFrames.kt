@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package mirror.live

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import mirror.live.generated.Registry
import kotlinx.browser.document
import kotlinx.browser.window
import org.jetbrains.skia.Canvas
import org.w3c.dom.HTMLElement
import kotlin.math.roundToInt

// The board owns the LRU and the positions. Each retained composition has its
// own frame clock, crop, focus and small drawing surface in the same Wasm heap.
internal fun installDesignFrames(inputRoot: HTMLElement) {
    val frames = mutableMapOf<String, DesignFrame>()
    fun drop(id: String) { frames.remove(id)?.close() }
    connectInspection { id, paused -> frames[id]?.inspect(paused) }
    connectDesignFrames({ id, night, w, h, scale, font, locale ->
        try {
            val frame = frames.getOrPut(id) { DesignFrame(id, night, inputRoot) }
            frame.configure(w, h, scale, font, locale)
        } catch (error: Throwable) {
            drop(id)
            frameError(id, error.message.orEmpty())
        }
    }, ::drop, { id, kind, x, y ->
        frames[id]?.pointer(kind, x, y)
    }, { id, event -> frames[id]?.key(event) ?: false })
}

private class DesignFrame(val id: String, val dark: Boolean, inputRoot: HTMLElement) {
    private val root = document.createElement("div") as HTMLElement
    private val entry = Registry.entries.getValue(id)
    private val device = Screen(entry.spec.screenWidthDp, entry.spec.screenHeightDp)
    private val density = entry.spec.captureDensity
    private var screen = device
    private var scale = 1.0
    private var closed = false
    private var ticks = 0
    private var presented: PreviewCrop? = null
    private var keyboardVisible = false
    private var interacted = false
    private val display = if (hasDesignGpu()) document.createElement("canvas") as HTMLElement else null
    private var raster: BoardSurface? = null
    init {
        display?.let { root.appendChild(it) }
    }
    private val input = BoardTextInput(id, inputRoot, ::inputBounds, ::invalidate, ::sendKey)
    private fun reportUnported(message: String) = frameUnported(id, message)

    private fun sendKey(event: androidx.compose.ui.input.key.KeyEvent): Boolean {
        interacted = true
        return handleUnported(::reportUnported, true) { session.key(event) }
    }
    private val session: PreviewSession = PreviewSession(id, entry, device, dark, density,
        frozen = false, invalidate = ::invalidate, platform = input,
        onUnported = ::reportUnported,
        onHapticFeedback = { constant ->
            if (interacted && !closed && !paused) hapticFeedbackName(constant)?.let { frameHaptic(id, it) }
        })

    private var overridden = false
    private var fontScale = 1f
    private var language = "declared"

    fun configure(width: Int, height: Int, zoom: Double, font: Float, locale: String) {
        scale = zoom
        val next = if (width > 0 && height > 0) Screen(width, height) else device
        if (overridden != (width > 0) || screen != next || fontScale != font || language != locale) {
            // Dev pauses the clock for inspection. Publish one new crop even
            // when the content changed without changing its dimensions.
            paused = false
            presented = null
            overridden = width > 0
            fontScale = font
            language = locale
            session.configure(font,locale)
        }
        if (screen != next) {
            screen = next
            session.resize(next)
        }
        invalidate()
    }

    private fun inputBounds(rect: Rect): Rect {
        val bounds = root.getBoundingClientRect()
        val origin = session.crop().origin
        val z = scale.toFloat() / density
        val x = bounds.left.toFloat() - origin.x * z
        val y = bounds.top.toFloat() - origin.y * z
        return Rect(x + rect.left*z, y + rect.top*z, x + rect.right*z, y + rect.bottom*z)
    }

    private var paused = false
    private var paintInspection = false
    fun inspect(active: Boolean): String? {
        paused = false
        paintInspection = active && session.dismissKeyboardForInspection()
        if (!active) {
            invalidate()
            return null
        }
        if (paintInspection) {
            session.scene.advance(window.performance.now())
            invalidate()
        }
        val tree = session.scene.inspect(session.crop())
        paused = true
        return tree
    }

    private var awaitingInput = false
    private var queued = false
    private var requestedTime = 0.0
    private fun invalidate() {
        if (closed || (paused && !paintInspection) || queued) return
        queued = true
        window.requestAnimationFrame { time ->
            queued = false
            requestedTime = time
            if (closed || (paused && !paintInspection)) return@requestAnimationFrame
            if (display != null && gpuPending()) {
                invalidate()
                return@requestAnimationFrame
            }
            try {
                // A delayed frame advances by the actual elapsed interval.
                if (!paused) session.scene.advance(time)
                if (awaitingInput) {
                    awaitingInput = false
                    inputSettled(id)
                }
                paintInspection = false
                val size = session.crop().bounds.size
                val s = scale * window.devicePixelRatio / density
                if (size.width <= 0 || size.height <= 0) {
                    if (++ticks < 120) invalidate() else frameError(id, "No content bounds")
                    return@requestAnimationFrame
                }
                val w = (size.width*s).roundToInt().coerceIn(1,4096)
                val h = (size.height*s).roundToInt().coerceIn(1,4096)
                if (display != null && hasDesignGpu()) {
                    // Shader linking can span multiple animation frames. Leave the last
                    // complete image up if a newer draw is already due.
                    drawGpu(id, display, w, h, { queued && requestedTime - time > 32 }) { ptr ->
                        draw(Canvas(ptr, false, this), time)
                    }
                } else {
                    val surface = raster ?: BoardSurface(root, ::draw).also {
                        display?.remove()
                        raster = it
                    }
                    surface.resize(w, h, software = true)
                    surface.invalidate()
                }
                if (++ticks < 3 || session.images.pendingDrawables > 0) invalidate()
            } catch (error: UnportedCall) {
                if (presented != null) reportUnported(error.message.orEmpty()) else frameError(id, error.message.orEmpty())
            } catch (error: Throwable) {
                frameError(id, error.message.orEmpty())
            }
        }
    }

    private fun draw(canvas: Canvas, time: Double) {
        if (closed) return
        try {
            val crop = session.crop()
            val size = crop.bounds.size
            if (size.width == 0 || size.height == 0) return
            canvas.clear(if (dark) 0xff18181b.toInt() else 0xffededf0.toInt())
            val save = canvas.save()
            val scale = (scale * window.devicePixelRatio / density).toFloat()
            canvas.scale(scale.coerceAtMost(4096f/size.width), scale.coerceAtMost(4096f/size.height))
            session.scene.draw(canvas, crop)
            canvas.restoreToCount(save)
            val previous = presented
            if (ticks >= 2 && session.images.pendingDrawables == 0 &&
                (previous?.bounds?.size != size || previous.offset != crop.offset || previous.overlay != crop.overlay ||
                    keyboardVisible != session.keyboardVisible)) {
                presented = crop
                keyboardVisible = session.keyboardVisible
                framePainted(id, root, size.width / density, size.height / density,
                    crop.offset.x / density, crop.offset.y / density, crop.overlay, keyboardVisible)
            }
        } catch (error: Throwable) {
            frameError(id, error.message.orEmpty())
        }
    }

    fun pointer(kind: String, x: Double, y: Double) {
        val scene = session.scene
        if (kind == "pointercancel") {
            scene.scene.cancelPointerInput()
            return
        }
        val origin = session.crop().origin
        val point = Offset((x * density + origin.x).toFloat(), (y * density + origin.y).toFloat())
        val type = when (kind) {
            "pointerdown" -> PointerEventType.Press
            "pointerup" -> PointerEventType.Release
            else -> PointerEventType.Move
        }
        if (type == PointerEventType.Press) interacted = true
        session.pointerInteraction(point, PointerType.Touch, ::reportUnported) {
            scene.inModule {
                if (type == PointerEventType.Release) awaitingInput = true
                if (type == PointerEventType.Press) session.press(point)
                scene.scene.sendPointerEvent(type, point, type = PointerType.Touch,
                    button = if (type == PointerEventType.Move) null else PointerButton.Primary)
            }
        }
        if (type == PointerEventType.Release) input.afterRelease()
        invalidate()
    }

    fun key(event: JsAny): Boolean = sendKey(boardKeyEvent(event)).also { invalidate() }

    fun close() {
        closed = true
        raster?.close()
        session.close()
    }
}

private fun inputSettled(id: String): Unit =
    js("queueMicrotask(() => window.parent.frameInputSettled?.(window, id))")

private fun connectInspection(inspect: (String, Boolean) -> String?): Unit =
    js("window.inspectDesignFrame = inspect")

private fun connectDesignFrames(
    prepare: (String, Boolean, Int, Int, Double, Float, String) -> Unit, drop: (String) -> Unit,
    pointer: (String, String, Double, Double) -> Unit, key: (String, JsAny) -> Boolean,
): Unit = js("""{
    window.boardFrames = {drop, pointer, key, settings:true,
        prepare:(id, dark, w, h, zoom, font=1, locale="declared") => prepare(id, dark, w, h, zoom, font, locale)};
    window.parent.framesAvailable?.(window);
}""")

private fun framePainted(id: String, root: HTMLElement, width: Float, height: Float,
                         left: Float, top: Float, overlay: Boolean, keyboardVisible: Boolean): Unit =
    js("queueMicrotask(() => window.parent.framePainted?.(window, id, root, width, height, left, top, overlay, keyboardVisible))")

private fun frameError(id: String, message: String): Unit =
    js("queueMicrotask(() => window.parent.frameError?.(window, id, message))")

private fun frameUnported(id: String, message: String): Unit =
    js("queueMicrotask(() => window.parent.frameUnported?.(window, id, message))")

private fun frameHaptic(id: String, name: String): Unit =
    js("queueMicrotask(() => window.parent.frameHaptic?.(window, id, name))")

private fun hasDesignGpu(): Boolean = js("!!window.designGpu")
private fun gpuPending(): Boolean = js("!!window.designGpu?.pending")

private fun drawGpu(id: String, display: HTMLElement, width: Int, height: Int, stale: () -> Boolean, draw: (Int) -> Unit): Unit =
    js("window.designGpu.draw(id, display, width, height, draw, stale)")
