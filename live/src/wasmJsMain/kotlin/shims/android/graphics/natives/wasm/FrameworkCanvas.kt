@file:Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")

package android.graphics.natives.wasm

import org.jetbrains.skia.Canvas
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.Paint
import org.jetbrains.skia.impl.getPtr
import org.jetbrains.skia.impl.reachabilityBarrier
import org.jetbrains.skiko.InternalSkikoApi

/** Borrows the host canvas for the duration of the Android draw operation. */
@OptIn(InternalSkikoApi::class)
internal fun nativeCanvasHandle(canvas: Canvas): Long = getPtr(canvas).toUInt().toLong()

@OptIn(InternalSkikoApi::class)
internal inline fun <T> withAndroidCanvas(canvas: Canvas, draw: (android.graphics.Canvas) -> T): T =
    try {
        draw(android.graphics.Canvas(nativeCanvasHandle(canvas)))
    } finally {
        at_canvas_clear_state(getPtr(canvas))
        reachabilityBarrier(canvas)
    }

internal object FrameworkCanvas {
    // Negative handles identify owned raster canvases. Positive handles borrow the host SkCanvas.
    private val rasterCanvases = mutableMapOf<Long, Int>()
    private var nextRaster = -1L

    var compatibilityVersion = 37

    fun create(bitmap: Long): Long = nextRaster--.also { rasterCanvases[it] = at_canvas_new(bitmap.toInt()) }

    fun pointer(handle: Long): Int = if (handle < 0L) rasterCanvases.getValue(handle) else handle.toInt()

    fun setBitmap(handle: Long, bitmap: Long) {
        val oldCanvas = rasterCanvases.getValue(handle)
        rasterCanvases[handle] = at_canvas_new(bitmap.toInt())
        at_canvas_free(oldCanvas)
    }

    fun release(handle: Long) {
        rasterCanvases.remove(handle)?.let(::at_canvas_free)
    }

    fun skiaCanvas(handle: Long): Canvas = Canvas(pointer(handle), false, this)

    fun bitmapImage(handle: Long): Image = Image(at_bitmap_image(handle.toInt()))

    fun draw(
        canvas: Long,
        paint: Long,
        useLooper: Boolean = true,
        forceLinear: Boolean = false,
        block: Canvas.(Paint, FilterMode) -> Unit,
    ) = NativeMemory().use { memory ->
        val pointer = pointer(canvas)
        val count = memory.alloc(4)
        val passes = at_canvas_draw_passes(pointer, paint.toInt(), useLooper.native(), forceLinear.native(), count)
        val target = skiaCanvas(canvas)
        try {
            repeat(skia_memGetInt(count)) { pass ->
                val translated = at_canvas_pass_translate(pointer, passes, pass) != 0
                val paint = Paint(at_canvas_pass_paint(passes, pass), false)
                val filter = if (at_canvas_pass_linear(passes, pass) != 0) FilterMode.LINEAR else FilterMode.NEAREST
                try {
                    target.block(paint, filter)
                } finally {
                    if (translated) target.restore()
                }
            }
        } finally {
            at_canvas_draw_passes_free(passes)
        }
    }

    private inline fun withCompatibleTextPaint(canvas: Long, paint: Long, block: (Int) -> Unit) {
        val ptr = paint.toInt()
        if (canvas < 0L || compatibilityVersion >= 28 || at_paint_style(ptr) != 1 || at_paint_stroke(ptr) > 0f) {
            block(ptr)
            return
        }
        // Android draws hairline text as fill on a host canvas for targets through Android O.
        val copy = at_paint_new(ptr)
        try {
            at_paint_set_style(copy, 0)
            block(copy)
        } finally {
            at_paint_free(copy)
        }
    }

    fun text(canvas: Long, paint: Long, text: String, start: Int, end: Int, contextStart: Int,
        contextEnd: Int, bidi: Int, x: Float, y: Float, path: Long, measured: Long,
        wholeLine: Boolean = false) = NativeMemory().use { memory ->
        val textPtr = memory.utf16(text)
        val pathPtr = FrameworkPaths.pointer(path)
        val draw = { paintPtr: Int ->
            at_draw_text(pointer(canvas), paintPtr, textPtr, text.length, start, end,
                contextStart, contextEnd, bidi, x, y, pathPtr, measured.toInt(), wholeLine.native())
        }
        if (path == 0L) withCompatibleTextPaint(canvas, paint, draw) else draw(paint.toInt())
    }

    fun glyphs(canvas: Long, paint: Long, font: Long, glyphs: IntArray, positions: FloatArray,
        glyphStart: Int, positionStart: Int, count: Int) = NativeMemory().use { memory ->
        val ids = memory.ints(glyphs.copyOfRange(glyphStart, glyphStart + count))
        val coords = memory.floats(positions.copyOfRange(positionStart, positionStart + count * 2))
        withCompatibleTextPaint(canvas, paint) { at_draw_glyphs(pointer(canvas), it, font.toInt(), ids, coords, count) }
    }
}
