// Translated from frameworks/base/graphics/java/android/graphics/BaseCanvas.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2016 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.natives

import android.graphics.Color
import android.graphics.natives.wasm.*
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color4f
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.VertexMode
import org.jetbrains.skia.impl.getPtr
import org.jetbrains.skia.impl.use
import org.jetbrains.skiko.InternalSkikoApi

@OptIn(InternalSkikoApi::class)
object BaseCanvasNatives {
    private fun FilterMode.sampling(): SamplingMode =
        if (this == FilterMode.LINEAR) SamplingMode.LINEAR else SamplingMode.DEFAULT

    private fun Canvas.drawBitmapImage(image: Image, x: Float, y: Float, paint: Paint, filter: FilterMode) {
        val src = Rect.makeWH(image.width.toFloat(), image.height.toFloat())
        val dst = src.offset(x, y)
        drawImageRect(image, src, dst, filter.sampling(), paint, strict = false)
    }

    private fun densityScale(dst: Int, src: Int): Float = if (dst == 0 || src == 0) 1f else dst.toFloat() / src

    private inline fun Canvas.withTransform(block: Canvas.() -> Unit) {
        val saved = save()
        try {
            block()
        } finally {
            restoreToCount(saved)
        }
    }

    fun nDrawBitmap(
        nativeCanvas: Long,
        bitmapHandle: Long,
        left: Float,
        top: Float,
        nativePaintOrZero: Long,
        canvasDensity: Int,
        screenDensity: Int,
        bitmapDensity: Int,
    ): Unit = FrameworkCanvas.bitmapImage(bitmapHandle).use { image ->
        val scale = densityScale(canvasDensity, bitmapDensity)
        val forceLinear = scale != 1f || screenDensity != 0 && screenDensity != bitmapDensity
        val canvas = FrameworkCanvas.skiaCanvas(nativeCanvas)
        canvas.withTransform {
            translate(left, top)
            scale(scale, scale)
            FrameworkCanvas.draw(nativeCanvas, nativePaintOrZero, forceLinear = forceLinear) { paint, filter ->
                drawBitmapImage(image, 0f, 0f, paint, filter)
            }
        }
    }

    fun nDrawBitmap(
        nativeCanvas: Long,
        bitmapHandle: Long,
        srcLeft: Float,
        srcTop: Float,
        srcRight: Float,
        srcBottom: Float,
        dstLeft: Float,
        dstTop: Float,
        dstRight: Float,
        dstBottom: Float,
        nativePaintOrZero: Long,
        screenDensity: Int,
        bitmapDensity: Int,
    ): Unit = FrameworkCanvas.bitmapImage(bitmapHandle).use { image ->
        val forceLinear = screenDensity != 0 && screenDensity != bitmapDensity
        FrameworkCanvas.draw(nativeCanvas, nativePaintOrZero, forceLinear = forceLinear) { paint, filter ->
            drawImageRect(image, srcLeft, srcTop, srcRight, srcBottom, dstLeft, dstTop, dstRight, dstBottom,
                filter.sampling(), paint, strict = false)
        }
    }

    fun nDrawBitmap(
        nativeCanvas: Long,
        colors: IntArray,
        offset: Int,
        stride: Int,
        x: Float,
        y: Float,
        width: Int,
        height: Int,
        hasAlpha: Boolean,
        nativePaintOrZero: Long,
    ): Unit = run {
        val pixelSize = if (hasAlpha) 4 else 2
        val colorType = if (hasAlpha) ColorType.RGBA_8888 else ColorType.RGB_565
        val alphaType = if (hasAlpha) ColorAlphaType.UNPREMUL else ColorAlphaType.OPAQUE
        val pixels = ByteArray(width * height * pixelSize)
        for (row in 0 until height) {
            for (column in 0 until width) {
                val color = colors[offset + row * stride + column]
                val p = (row * width + column) * pixelSize
                if (hasAlpha) {
                    pixels[p] = Color.red(color).toByte()
                    pixels[p + 1] = Color.green(color).toByte()
                    pixels[p + 2] = Color.blue(color).toByte()
                    pixels[p + 3] = Color.alpha(color).toByte()
                } else {
                    val rgb565 = ((Color.red(color) shr 3) shl 11) or
                        ((Color.green(color) shr 2) shl 5) or (Color.blue(color) shr 3)
                    pixels[p] = rgb565.toByte()
                    pixels[p + 1] = (rgb565 shr 8).toByte()
                }
            }
        }
        val info = ImageInfo(width, height, colorType, alphaType)
        Image.makeRaster(info, pixels, width * pixelSize).use { image ->
            FrameworkCanvas.draw(nativeCanvas, nativePaintOrZero) { paint, filter ->
                drawBitmapImage(image, x, y, paint, filter)
            }
        }
    }

    fun nDrawColor(nativeCanvas: Long, color: Int, mode: Int): Unit = Paint().use { paint ->
        paint.color = color
        paint.blendMode = BlendMode.entries[mode]
        FrameworkCanvas.skiaCanvas(nativeCanvas).drawPaint(paint)
    }

    fun nDrawColor(nativeCanvas: Long, nativeColorSpace: Long, color: Long, mode: Int): Unit =
        FrameworkCanvas.draw(nativeCanvas, 0L, useLooper = false) { paint, _ ->
            paint.blendMode = BlendMode.entries[mode]
            ColorSpaceRgbNativeNatives.withSkiaColorSpace(nativeColorSpace) { space ->
                paint.setColor4f(Color4f(Color.red(color), Color.green(color), Color.blue(color), Color.alpha(color)), space)
            }
            drawPaint(paint)
        }

    fun nDrawPaint(nativeCanvas: Long, nativePaint: Long): Unit = FrameworkCanvas.draw(nativeCanvas, nativePaint, useLooper = false) { paint, _ -> drawPaint(paint) }

    fun nDrawPoint(canvasHandle: Long, x: Float, y: Float, paintHandle: Long): Unit = FrameworkCanvas.draw(canvasHandle, paintHandle) { paint, _ -> drawPoint(x, y, paint) }

    fun nDrawPoints(
        canvasHandle: Long,
        pts: FloatArray,
        offset: Int,
        count: Int,
        paintHandle: Long,
    ): Unit = FrameworkCanvas.draw(canvasHandle, paintHandle) { paint, _ ->
        drawPoints(pts.copyOfRange(offset, offset + (count and -2)), paint)
    }

    fun nDrawLine(
        nativeCanvas: Long,
        startX: Float,
        startY: Float,
        stopX: Float,
        stopY: Float,
        nativePaint: Long,
    ): Unit = FrameworkCanvas.draw(nativeCanvas, nativePaint) { paint, _ ->
        drawLine(startX, startY, stopX, stopY, paint)
    }

    fun nDrawLines(
        canvasHandle: Long,
        pts: FloatArray,
        offset: Int,
        count: Int,
        paintHandle: Long,
    ): Unit = FrameworkCanvas.draw(canvasHandle, paintHandle) { paint, _ ->
        drawLines(pts.copyOfRange(offset, offset + (count and -2)), paint)
    }

    fun nDrawRect(
        nativeCanvas: Long,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        nativePaint: Long,
    ): Unit = FrameworkCanvas.draw(nativeCanvas, nativePaint) { paint, _ ->
        drawRect(left, top, right, bottom, paint)
    }

    fun nDrawOval(
        nativeCanvas: Long,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        nativePaint: Long,
    ): Unit = FrameworkCanvas.draw(nativeCanvas, nativePaint) { paint, _ ->
        drawOval(left, top, right, bottom, paint)
    }

    fun nDrawCircle(
        nativeCanvas: Long,
        cx: Float,
        cy: Float,
        radius: Float,
        nativePaint: Long,
    ): Unit = FrameworkCanvas.draw(nativeCanvas, nativePaint) { paint, _ ->
        if (radius > 0f) drawCircle(cx, cy, radius, paint)
    }

    fun nDrawArc(
        nativeCanvas: Long,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        startAngle: Float,
        sweep: Float,
        useCenter: Boolean,
        nativePaint: Long,
    ): Unit = FrameworkCanvas.draw(nativeCanvas, nativePaint) { paint, _ ->
        if (kotlin.math.abs(sweep) >= 360f) drawOval(left, top, right, bottom, paint)
        else drawArc(left, top, right, bottom, startAngle, sweep, useCenter, paint)
    }

    fun nDrawRoundRect(
        nativeCanvas: Long,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        rx: Float,
        ry: Float,
        nativePaint: Long,
    ): Unit = FrameworkCanvas.draw(nativeCanvas, nativePaint) { paint, _ ->
        drawRRect(RRect.makeLTRB(left, top, right, bottom, rx, ry), paint)
    }

    fun nDrawDoubleRoundRect(
        nativeCanvas: Long,
        outerLeft: Float,
        outerTop: Float,
        outerRight: Float,
        outerBottom: Float,
        outerRx: Float,
        outerRy: Float,
        innerLeft: Float,
        innerTop: Float,
        innerRight: Float,
        innerBottom: Float,
        innerRx: Float,
        innerRy: Float,
        nativePaint: Long,
    ): Unit = FrameworkCanvas.draw(nativeCanvas, nativePaint) { paint, _ ->
        drawDRRect(RRect.makeLTRB(outerLeft, outerTop, outerRight, outerBottom, outerRx, outerRy),
            RRect.makeLTRB(innerLeft, innerTop, innerRight, innerBottom, innerRx, innerRy), paint)
    }

    fun nDrawDoubleRoundRect(
        nativeCanvas: Long,
        outerLeft: Float,
        outerTop: Float,
        outerRight: Float,
        outerBottom: Float,
        outerRadii: FloatArray,
        innerLeft: Float,
        innerTop: Float,
        innerRight: Float,
        innerBottom: Float,
        innerRadii: FloatArray,
        nativePaint: Long,
    ): Unit = FrameworkCanvas.draw(nativeCanvas, nativePaint) { paint, _ ->
        drawDRRect(RRect.makeComplexLTRB(outerLeft, outerTop, outerRight, outerBottom, outerRadii.copyOfRange(0, 8)),
            RRect.makeComplexLTRB(innerLeft, innerTop, innerRight, innerBottom, innerRadii.copyOfRange(0, 8)), paint)
    }

    fun nDrawPath(nativeCanvas: Long, nativePath: Long, nativePaint: Long): Unit =
        FrameworkCanvas.draw(nativeCanvas, nativePaint) { paint, _ -> drawPath(FrameworkPaths.path(nativePath), paint) }

    fun nDrawRegion(nativeCanvas: Long, nativeRegion: Long, nativePaint: Long): Unit =
        FrameworkCanvas.draw(nativeCanvas, nativePaint) { paint, _ -> drawRegion(RegionNatives.skiaRegion(nativeRegion), paint) }

    fun nDrawNinePatch(
        nativeCanvas: Long,
        nativeBitmap: Long,
        ninePatch: Long,
        dstLeft: Float,
        dstTop: Float,
        dstRight: Float,
        dstBottom: Float,
        nativePaintOrZero: Long,
        screenDensity: Int,
        bitmapDensity: Int,
    ): Unit = FrameworkCanvas.bitmapImage(nativeBitmap).use { image ->
        val scale = densityScale(screenDensity, bitmapDensity)
        FrameworkCanvas.skiaCanvas(nativeCanvas).withTransform {
            translate(dstLeft, dstTop)
            scale(scale, scale)
            FrameworkCanvas.draw(nativeCanvas, nativePaintOrZero, forceLinear = scale != 1f) { paint, filter ->
                at_canvas_draw_nine_patch(getPtr(this), getPtr(image), ninePatch.toInt(), 0f, 0f,
                    (dstRight - dstLeft) / scale, (dstBottom - dstTop) / scale, getPtr(paint),
                    (filter == FilterMode.LINEAR).native())
            }
        }
    }

    fun nDrawBitmapMatrix(
        nativeCanvas: Long,
        bitmapHandle: Long,
        nativeMatrix: Long,
        nativePaint: Long,
    ): Unit = FrameworkCanvas.bitmapImage(bitmapHandle).use { image ->
        FrameworkCanvas.skiaCanvas(nativeCanvas).withTransform {
            concat(MatrixNatives.skiaMatrix(nativeMatrix))
            FrameworkCanvas.draw(nativeCanvas, nativePaint) { paint, filter ->
                drawBitmapImage(image, 0f, 0f, paint, filter)
            }
        }
    }

    fun nDrawBitmapMesh(
        nativeCanvas: Long,
        bitmapHandle: Long,
        meshWidth: Int,
        meshHeight: Int,
        verts: FloatArray,
        vertOffset: Int,
        colors: IntArray?,
        colorOffset: Int,
        nativePaint: Long,
    ): Unit = FrameworkCanvas.bitmapImage(bitmapHandle).use { image ->
        val columns = meshWidth + 1
        val count = columns * (meshHeight + 1)
        val positions = verts.copyOfRange(vertOffset, vertOffset + count * 2)
        val vertexColors = colors?.copyOfRange(colorOffset, colorOffset + count)
        val texture = FloatArray(count * 2)
        val indices = ShortArray(meshWidth * meshHeight * 6)
        val dx = image.width.toFloat() / meshWidth
        val dy = image.height.toFloat() / meshHeight
        var y = 0f
        var index = 0
        for (row in 0..meshHeight) {
            if (row == meshHeight) y = image.height.toFloat()
            var x = 0f
            for (column in 0..meshWidth) {
                if (column == meshWidth) x = image.width.toFloat()
                val p = row * columns + column
                texture[p * 2] = x
                texture[p * 2 + 1] = y
                if (row < meshHeight && column < meshWidth) {
                    indices[index++] = p.toShort()
                    indices[index++] = (p + columns).toShort()
                    indices[index++] = (p + columns + 1).toShort()
                    indices[index++] = p.toShort()
                    indices[index++] = (p + columns + 1).toShort()
                    indices[index++] = (p + 1).toShort()
                }
                x += dx
            }
            y += dy
        }
        FrameworkCanvas.draw(nativeCanvas, nativePaint) { paint, filter ->
            image.makeShader(org.jetbrains.skia.FilterTileMode.CLAMP, org.jetbrains.skia.FilterTileMode.CLAMP, filter.sampling(), null)
                .use { shader ->
                    paint.shader = shader
                    drawVertices(VertexMode.TRIANGLES, positions, vertexColors, texture, indices, BlendMode.MODULATE, paint)
                }
        }
    }

    fun nDrawVertices(
        nativeCanvas: Long,
        mode: Int,
        n: Int,
        verts: FloatArray,
        vertOffset: Int,
        texs: FloatArray?,
        texOffset: Int,
        colors: IntArray?,
        colorOffset: Int,
        indices: ShortArray?,
        indexOffset: Int,
        indexCount: Int,
        nativePaint: Long,
    ): Unit = FrameworkCanvas.draw(nativeCanvas, nativePaint) { paint, _ ->
        val size = n and -2
        val positions = verts.copyOfRange(vertOffset, vertOffset + size)
        val texture = texs?.copyOfRange(texOffset, texOffset + size)
        val vertexColors = colors?.copyOfRange(colorOffset, colorOffset + size / 2)
        val vertexIndices = indices?.copyOfRange(indexOffset, indexOffset + indexCount)
        if (texture == null) paint.shader = null
        val blend = if (texture != null && paint.shader?.let { it.close(); true } == true) BlendMode.MODULATE else BlendMode.DST
        drawVertices(VertexMode.entries[mode], positions, vertexColors, texture, vertexIndices, blend, paint)
    }

    fun nDrawMesh(nativeCanvas: Long, nativeMesh: Long, mode: Int, nativePaint: Long): Unit =
        at_canvas_draw_mesh(FrameworkCanvas.pointer(nativeCanvas), nativeMesh.toInt(), mode, nativePaint.toInt())

    fun nDrawGlyphs(
        nativeCanvas: Long,
        glyphIds: IntArray,
        positions: FloatArray,
        glyphIdStart: Int,
        positionStart: Int,
        glyphCount: Int,
        nativeFont: Long,
        nativePaint: Long,
    ): Unit =
        FrameworkCanvas.glyphs(nativeCanvas, nativePaint, nativeFont, glyphIds, positions, glyphIdStart, positionStart, glyphCount)

    fun nDrawText(
        nativeCanvas: Long,
        text: CharArray,
        index: Int,
        count: Int,
        x: Float,
        y: Float,
        flags: Int,
        nativePaint: Long,
    ): Unit = FrameworkCanvas.text(nativeCanvas, nativePaint, text.concatToString(), index, index + count,
        index, index + count, flags, x, y, 0L, 0L, wholeLine = true)

    fun nDrawText(
        nativeCanvas: Long,
        text: String,
        start: Int,
        end: Int,
        x: Float,
        y: Float,
        flags: Int,
        nativePaint: Long,
    ): Unit = FrameworkCanvas.text(nativeCanvas, nativePaint, text, start, end,
        start, end, flags, x, y, 0L, 0L, wholeLine = true)

    fun nDrawTextRun(
        nativeCanvas: Long,
        text: String,
        start: Int,
        end: Int,
        contextStart: Int,
        contextEnd: Int,
        x: Float,
        y: Float,
        isRtl: Boolean,
        nativePaint: Long,
    ): Unit =
        FrameworkCanvas.text(nativeCanvas, nativePaint, text, start, end, contextStart, contextEnd, if (isRtl) 5 else 4, x, y, 0L, 0L)

    fun nDrawTextRun(
        nativeCanvas: Long,
        text: CharArray,
        start: Int,
        count: Int,
        contextStart: Int,
        contextCount: Int,
        x: Float,
        y: Float,
        isRtl: Boolean,
        nativePaint: Long,
        nativePrecomputedText: Long,
    ): Unit =
        FrameworkCanvas.text(nativeCanvas, nativePaint, text.concatToString(), start, start + count, contextStart, contextStart + contextCount, if (isRtl) 5 else 4, x, y, 0L, nativePrecomputedText)

    fun nDrawTextOnPath(
        nativeCanvas: Long,
        text: CharArray,
        index: Int,
        count: Int,
        nativePath: Long,
        hOffset: Float,
        vOffset: Float,
        bidiFlags: Int,
        nativePaint: Long,
    ): Unit = FrameworkCanvas.text(nativeCanvas, nativePaint, text.concatToString(), index, index + count,
        index, index + count, bidiFlags, hOffset, vOffset, nativePath, 0L, wholeLine = true)

    fun nDrawTextOnPath(
        nativeCanvas: Long,
        text: String,
        nativePath: Long,
        hOffset: Float,
        vOffset: Float,
        flags: Int,
        nativePaint: Long,
    ): Unit = FrameworkCanvas.text(nativeCanvas, nativePaint, text, 0, text.length,
        0, text.length, flags, hOffset, vOffset, nativePath, 0L, wholeLine = true)

    fun nPunchHole(
        renderer: Long,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        rx: Float,
        ry: Float,
        alpha: Float,
    ): Unit = Paint().use { paint ->
        paint.color = Color.BLACK
        paint.setAlphaf(alpha.coerceIn(0f, 1f))
        paint.blendMode = BlendMode.DST_OUT
        FrameworkCanvas.skiaCanvas(renderer).drawRRect(RRect.makeLTRB(left, top, right, bottom, rx, ry), paint)
    }
}
