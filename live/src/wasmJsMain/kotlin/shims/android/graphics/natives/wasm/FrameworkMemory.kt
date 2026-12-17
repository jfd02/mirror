package android.graphics.natives.wasm

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import java.nio.ByteBuffer
import kotlin.math.ceil
import kotlin.math.floor

internal fun NativeMemory.buffer(buffer: ByteBuffer): Int {
    require(buffer.isDirect) { "Not a direct buffer" }
    val copy = buffer.duplicate().clear()
    return bytes(ByteArray(copy.remaining()).also { copy.get(it) })
}

internal fun NativeMemory.optionalFloats(count: Int, enabled: Boolean): Int = if (enabled) alloc(count * 4) else 0

internal fun copyNativeFloats(pointer: Int, output: FloatArray?, offset: Int, count: Int) {
    if (output == null) return
    require(offset >= 0 && count >= 0 && count <= output.size - offset)
    repeat(count) { output[offset + it] = skia_memGetFloat(pointer + it * 4) }
}

internal fun readNativeRect(pointer: Int, rect: Rect) = rect.set(
    skia_memGetInt(pointer), skia_memGetInt(pointer + 4), skia_memGetInt(pointer + 8), skia_memGetInt(pointer + 12),
)

internal fun readNativeRect(pointer: Int, rect: RectF) = rect.set(
    skia_memGetFloat(pointer), skia_memGetFloat(pointer + 4), skia_memGetFloat(pointer + 8), skia_memGetFloat(pointer + 12),
)

internal fun readNativeMetrics(pointer: Int, metrics: Paint.FontMetrics) {
    metrics.top = skia_memGetFloat(pointer)
    metrics.ascent = skia_memGetFloat(pointer + 4)
    metrics.descent = skia_memGetFloat(pointer + 8)
    metrics.bottom = skia_memGetFloat(pointer + 12)
    metrics.leading = skia_memGetFloat(pointer + 16)
}

internal fun readNativeMetricsInt(pointer: Int, metrics: Paint.FontMetricsInt?): Int {
    val top = floor(skia_memGetFloat(pointer)).toInt()
    val ascent = floor(skia_memGetFloat(pointer + 4) + 0.5f).toInt()
    val descent = floor(skia_memGetFloat(pointer + 8) + 0.5f).toInt()
    val bottom = ceil(skia_memGetFloat(pointer + 12)).toInt()
    val leading = floor(skia_memGetFloat(pointer + 16) + 0.5f).toInt()
    if (metrics != null) {
        metrics.top = top
        metrics.ascent = ascent
        metrics.descent = descent
        metrics.bottom = bottom
        metrics.leading = leading
    }
    return descent - ascent + leading
}

internal fun nativeAxisInfo(tag: Int, value: Float): Long =
    (tag.toLong() shl 32) or (value.toRawBits().toLong() and 0xffff_ffffL)
