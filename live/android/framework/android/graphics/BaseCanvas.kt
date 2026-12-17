// Translated from frameworks/base/graphics/java/android/graphics/BaseCanvas.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2016 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

import android.graphics.fonts.Font
import android.graphics.natives.BaseCanvasNatives
import android.graphics.text.MeasuredText
import android.text.GraphicsOperations
import android.text.PrecomputedText
import android.text.SpannableString
import android.text.SpannedString
import android.text.TextUtils

abstract class BaseCanvas {
    // Not ported: hardware bitmap and runtime shader checks require Android graphics classes.

    protected var mNativeCanvasWrapper: Long = 0L

    protected var mScreenDensity: Int = 0

    protected var mDensity: Int = 0

    private var mAllowHwFeaturesInSwMode: Boolean = false

    open val isHardwareAccelerated: Boolean
        get() = false

    open fun drawArc(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        startAngle: Float,
        sweepAngle: Float,
        useCenter: Boolean,
        paint: Paint,
    ) {
        nDrawArc(
            mNativeCanvasWrapper,
            left,
            top,
            right,
            bottom,
            startAngle,
            sweepAngle,
            useCenter,
            paint.nativeInstance,
        )
    }

    open fun drawArc(
        oval: RectF,
        startAngle: Float,
        sweepAngle: Float,
        useCenter: Boolean,
        paint: Paint,
    ) {
        drawArc(
            oval.left,
            oval.top,
            oval.right,
            oval.bottom,
            startAngle,
            sweepAngle,
            useCenter,
            paint,
        )
    }

    open fun drawARGB(a: Int, r: Int, g: Int, b: Int) {
        drawColor(Color.argb(a, r, g, b))
    }

    open fun drawCircle(cx: Float, cy: Float, radius: Float, paint: Paint) {
        nDrawCircle(mNativeCanvasWrapper, cx, cy, radius, paint.nativeInstance)
    }

    open fun drawColor(color: Int) {
        nDrawColor(mNativeCanvasWrapper, color, BlendMode.SRC_OVER.xfermode.porterDuffMode)
    }

    open fun drawColor(color: Int, mode: PorterDuff.Mode) {
        nDrawColor(mNativeCanvasWrapper, color, mode.nativeInt)
    }

    open fun drawColor(color: Int, mode: BlendMode) {
        nDrawColor(mNativeCanvasWrapper, color, mode.xfermode.porterDuffMode)
    }

    open fun drawColor(color: Long, mode: BlendMode) {
        val cs = Color.colorSpace(color)
        nDrawColor(mNativeCanvasWrapper, cs.nativeInstance, color, mode.xfermode.porterDuffMode)
    }

    open fun drawLine(startX: Float, startY: Float, stopX: Float, stopY: Float, paint: Paint) {
        nDrawLine(mNativeCanvasWrapper, startX, startY, stopX, stopY, paint.nativeInstance)
    }

    open fun drawLines(pts: FloatArray, offset: Int, count: Int, paint: Paint) {
        nDrawLines(mNativeCanvasWrapper, pts, offset, count, paint.nativeInstance)
    }

    open fun drawLines(pts: FloatArray, paint: Paint) {
        drawLines(pts, 0, pts.size, paint)
    }

    open fun drawOval(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) {
        nDrawOval(mNativeCanvasWrapper, left, top, right, bottom, paint.nativeInstance)
    }

    open fun drawOval(oval: RectF, paint: Paint) {
        if (oval == null) {
            throw NullPointerException()
        }
        drawOval(oval.left, oval.top, oval.right, oval.bottom, paint)
    }

    open fun drawPaint(paint: Paint) {
        nDrawPaint(mNativeCanvasWrapper, paint.nativeInstance)
    }

    open fun drawPath(path: Path, paint: Paint) {
        nDrawPath(mNativeCanvasWrapper, path.readOnlyNI(), paint.nativeInstance)
    }

    open fun drawPoint(x: Float, y: Float, paint: Paint) {
        nDrawPoint(mNativeCanvasWrapper, x, y, paint.nativeInstance)
    }

    open fun drawPoints(pts: FloatArray, offset: Int, count: Int, paint: Paint) {
        nDrawPoints(mNativeCanvasWrapper, pts, offset, count, paint.nativeInstance)
    }

    open fun drawPoints(pts: FloatArray, paint: Paint) {
        drawPoints(pts, 0, pts.size, paint)
    }

    open fun drawRect(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) {
        nDrawRect(mNativeCanvasWrapper, left, top, right, bottom, paint.nativeInstance)
    }

    open fun drawRect(r: Rect, paint: Paint) {
        drawRect(r.left.toFloat(), r.top.toFloat(), r.right.toFloat(), r.bottom.toFloat(), paint)
    }

    open fun drawRect(rect: RectF, paint: Paint) {
        nDrawRect(
            mNativeCanvasWrapper,
            rect.left,
            rect.top,
            rect.right,
            rect.bottom,
            paint.nativeInstance,
        )
    }

    open fun drawRGB(r: Int, g: Int, b: Int) {
        drawColor(Color.rgb(r, g, b))
    }

    open fun drawRoundRect(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        rx: Float,
        ry: Float,
        paint: Paint,
    ) {
        nDrawRoundRect(mNativeCanvasWrapper, left, top, right, bottom, rx, ry, paint.nativeInstance)
    }

    open fun drawRoundRect(rect: RectF, rx: Float, ry: Float, paint: Paint) {
        drawRoundRect(rect.left, rect.top, rect.right, rect.bottom, rx, ry, paint)
    }

    open fun drawGlyphs(
        glyphIds: IntArray,
        glyphIdOffset: Int,
        positions: FloatArray,
        positionOffset: Int,
        glyphCount: Int,
        font: Font,
        paint: Paint,
    ) {
        requireNotNull(glyphIds) { "glyphIds must not be null." }
        requireNotNull(positions) { "positions must not be null." }
        requireNotNull(font) { "font must not be null." }
        requireNotNull(paint) { "paint must not be null." }
        require(glyphCount >= 0)

        if (glyphIdOffset < 0 || glyphIdOffset + glyphCount > glyphIds.size) {
            throw IndexOutOfBoundsException(
                "glyphIds must have at least " + (glyphIdOffset + glyphCount) + " of elements"
            )
        }
        if (positionOffset < 0 || positionOffset + glyphCount * 2 > positions.size) {
            throw IndexOutOfBoundsException(
                "positions must have at least " + (positionOffset + glyphCount * 2) + " of elements"
            )
        }
        nDrawGlyphs(
            mNativeCanvasWrapper,
            glyphIds,
            positions,
            glyphIdOffset,
            positionOffset,
            glyphCount,
            font.nativePtr,
            paint.nativeInstance,
        )
    }

    open fun drawText(text: CharArray, index: Int, count: Int, x: Float, y: Float, paint: Paint) {
        if ((index or count or (index + count) or (text.size - index - count)) < 0) {
            throw IndexOutOfBoundsException()
        }
        nDrawText(
            mNativeCanvasWrapper,
            text,
            index,
            count,
            x,
            y,
            paint.mBidiFlags,
            paint.nativeInstance,
        )
    }

    open fun drawText(text: CharSequence, start: Int, end: Int, x: Float, y: Float, paint: Paint) {
        if ((start or end or (end - start) or (text.length - end)) < 0) {
            throw IndexOutOfBoundsException()
        }
        if (text is String || text is SpannedString || text is SpannableString) {
            nDrawText(
                mNativeCanvasWrapper,
                text.toString(),
                start,
                end,
                x,
                y,
                paint.mBidiFlags,
                paint.nativeInstance,
            )
        } else if (text is GraphicsOperations) {
            ((text as GraphicsOperations)).drawText(this, start, end, x, y, paint)
        } else {
            val buf = TemporaryBuffer.obtain(end - start)
            TextUtils.getChars(text, start, end, buf, 0)
            nDrawText(
                mNativeCanvasWrapper,
                buf,
                0,
                end - start,
                x,
                y,
                paint.mBidiFlags,
                paint.nativeInstance,
            )
            TemporaryBuffer.recycle(buf)
        }
    }

    open fun drawText(text: String, x: Float, y: Float, paint: Paint) {
        nDrawText(
            mNativeCanvasWrapper,
            text,
            0,
            text.length,
            x,
            y,
            paint.mBidiFlags,
            paint.nativeInstance,
        )
    }

    open fun drawText(text: String, start: Int, end: Int, x: Float, y: Float, paint: Paint) {
        if ((start or end or (end - start) or (text.length - end)) < 0) {
            throw IndexOutOfBoundsException()
        }
        nDrawText(
            mNativeCanvasWrapper,
            text,
            start,
            end,
            x,
            y,
            paint.mBidiFlags,
            paint.nativeInstance,
        )
    }

    open fun drawTextOnPath(
        text: CharArray,
        index: Int,
        count: Int,
        path: Path,
        hOffset: Float,
        vOffset: Float,
        paint: Paint,
    ) {
        if (index < 0 || index + count > text.size) {
            throw IndexOutOfBoundsException()
        }
        nDrawTextOnPath(
            mNativeCanvasWrapper,
            text,
            index,
            count,
            path.readOnlyNI(),
            hOffset,
            vOffset,
            paint.mBidiFlags,
            paint.nativeInstance,
        )
    }

    open fun drawTextOnPath(
        text: String,
        path: Path,
        hOffset: Float,
        vOffset: Float,
        paint: Paint,
    ) {
        if (text.length > 0) {
            nDrawTextOnPath(
                mNativeCanvasWrapper,
                text,
                path.readOnlyNI(),
                hOffset,
                vOffset,
                paint.mBidiFlags,
                paint.nativeInstance,
            )
        }
    }

    open fun drawTextRun(
        text: CharArray,
        index: Int,
        count: Int,
        contextIndex: Int,
        contextCount: Int,
        x: Float,
        y: Float,
        isRtl: Boolean,
        paint: Paint,
    ) {

        if (text == null) {
            throw NullPointerException("text is null")
        }
        if (paint == null) {
            throw NullPointerException("paint is null")
        }
        if (
            (index or
                count or
                contextIndex or
                contextCount or
                index - contextIndex or
                (contextIndex + contextCount) - (index + count) or
                text.size - (contextIndex + contextCount)) < 0
        ) {
            throw IndexOutOfBoundsException()
        }

        nDrawTextRun(
            mNativeCanvasWrapper,
            text,
            index,
            count,
            contextIndex,
            contextCount,
            x,
            y,
            isRtl,
            paint.nativeInstance,
            0L, /* measured text */
        )
    }

    open fun drawTextRun(
        text: CharSequence,
        start: Int,
        end: Int,
        contextStart: Int,
        contextEnd: Int,
        x: Float,
        y: Float,
        isRtl: Boolean,
        paint: Paint,
    ) {

        if (text == null) {
            throw NullPointerException("text is null")
        }
        if (paint == null) {
            throw NullPointerException("paint is null")
        }
        if (
            (start or
                end or
                contextStart or
                contextEnd or
                start - contextStart or
                end - start or
                contextEnd - end or
                text.length - contextEnd) < 0
        ) {
            throw IndexOutOfBoundsException()
        }

        if (text is String || text is SpannedString || text is SpannableString) {
            nDrawTextRun(
                mNativeCanvasWrapper,
                text.toString(),
                start,
                end,
                contextStart,
                contextEnd,
                x,
                y,
                isRtl,
                paint.nativeInstance,
            )
        } else if (text is GraphicsOperations) {
            ((text as GraphicsOperations)).drawTextRun(
                this,
                start,
                end,
                contextStart,
                contextEnd,
                x,
                y,
                isRtl,
                paint,
            )
        } else {
            if (text is PrecomputedText) {
                val pt = (text as PrecomputedText)
                val paraIndex = pt.findParaIndex(start)
                if (end <= pt.getParagraphEnd(paraIndex)) {
                    val paraStart = pt.getParagraphStart(paraIndex)
                    val mp = pt.getMeasuredParagraph(paraIndex)
                    // Only support the text in the same paragraph.
                    drawTextRun(
                        mp.measuredText,
                        start - paraStart,
                        end - paraStart,
                        contextStart - paraStart,
                        contextEnd - paraStart,
                        x,
                        y,
                        isRtl,
                        paint,
                    )
                    return
                }
            }
            val contextLen = contextEnd - contextStart
            val len = end - start
            val buf = TemporaryBuffer.obtain(contextLen)
            TextUtils.getChars(text, contextStart, contextEnd, buf, 0)
            nDrawTextRun(
                mNativeCanvasWrapper,
                buf,
                start - contextStart,
                len,
                0,
                contextLen,
                x,
                y,
                isRtl,
                paint.nativeInstance,
                0L, /* measured paragraph pointer */
            )
            TemporaryBuffer.recycle(buf)
        }
    }

    open fun drawTextRun(
        measuredText: MeasuredText,
        start: Int,
        end: Int,
        contextStart: Int,
        contextEnd: Int,
        x: Float,
        y: Float,
        isRtl: Boolean,
        paint: Paint,
    ) {
        nDrawTextRun(
            mNativeCanvasWrapper,
            measuredText.chars,
            start,
            end - start,
            contextStart,
            contextEnd - contextStart,
            x,
            y,
            isRtl,
            paint.nativeInstance,
            measuredText.nativePtr,
        )
    }

    protected open fun onHwFeatureInSwMode(): Boolean = !mAllowHwFeaturesInSwMode

    companion object {
        private fun nDrawBitmap(
            nativeCanvas: Long,
            bitmapHandle: Long,
            left: Float,
            top: Float,
            nativePaintOrZero: Long,
            canvasDensity: Int,
            screenDensity: Int,
            bitmapDensity: Int,
        ) =
            BaseCanvasNatives.nDrawBitmap(
                nativeCanvas,
                bitmapHandle,
                left,
                top,
                nativePaintOrZero,
                canvasDensity,
                screenDensity,
                bitmapDensity,
            )

        private fun nDrawBitmap(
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
        ) =
            BaseCanvasNatives.nDrawBitmap(
                nativeCanvas,
                bitmapHandle,
                srcLeft,
                srcTop,
                srcRight,
                srcBottom,
                dstLeft,
                dstTop,
                dstRight,
                dstBottom,
                nativePaintOrZero,
                screenDensity,
                bitmapDensity,
            )

        private fun nDrawBitmap(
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
        ) =
            BaseCanvasNatives.nDrawBitmap(
                nativeCanvas,
                colors,
                offset,
                stride,
                x,
                y,
                width,
                height,
                hasAlpha,
                nativePaintOrZero,
            )

        private fun nDrawColor(nativeCanvas: Long, color: Int, mode: Int) =
            BaseCanvasNatives.nDrawColor(nativeCanvas, color, mode)

        private fun nDrawColor(nativeCanvas: Long, nativeColorSpace: Long, color: Long, mode: Int) =
            BaseCanvasNatives.nDrawColor(nativeCanvas, nativeColorSpace, color, mode)

        private fun nDrawPaint(nativeCanvas: Long, nativePaint: Long) =
            BaseCanvasNatives.nDrawPaint(nativeCanvas, nativePaint)

        private fun nDrawPoint(canvasHandle: Long, x: Float, y: Float, paintHandle: Long) =
            BaseCanvasNatives.nDrawPoint(canvasHandle, x, y, paintHandle)

        private fun nDrawPoints(
            canvasHandle: Long,
            pts: FloatArray,
            offset: Int,
            count: Int,
            paintHandle: Long,
        ) = BaseCanvasNatives.nDrawPoints(canvasHandle, pts, offset, count, paintHandle)

        private fun nDrawLine(
            nativeCanvas: Long,
            startX: Float,
            startY: Float,
            stopX: Float,
            stopY: Float,
            nativePaint: Long,
        ) = BaseCanvasNatives.nDrawLine(nativeCanvas, startX, startY, stopX, stopY, nativePaint)

        private fun nDrawLines(
            canvasHandle: Long,
            pts: FloatArray,
            offset: Int,
            count: Int,
            paintHandle: Long,
        ) = BaseCanvasNatives.nDrawLines(canvasHandle, pts, offset, count, paintHandle)

        private fun nDrawRect(
            nativeCanvas: Long,
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            nativePaint: Long,
        ) = BaseCanvasNatives.nDrawRect(nativeCanvas, left, top, right, bottom, nativePaint)

        private fun nDrawOval(
            nativeCanvas: Long,
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            nativePaint: Long,
        ) = BaseCanvasNatives.nDrawOval(nativeCanvas, left, top, right, bottom, nativePaint)

        private fun nDrawCircle(
            nativeCanvas: Long,
            cx: Float,
            cy: Float,
            radius: Float,
            nativePaint: Long,
        ) = BaseCanvasNatives.nDrawCircle(nativeCanvas, cx, cy, radius, nativePaint)

        private fun nDrawArc(
            nativeCanvas: Long,
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            startAngle: Float,
            sweep: Float,
            useCenter: Boolean,
            nativePaint: Long,
        ) =
            BaseCanvasNatives.nDrawArc(
                nativeCanvas,
                left,
                top,
                right,
                bottom,
                startAngle,
                sweep,
                useCenter,
                nativePaint,
            )

        private fun nDrawRoundRect(
            nativeCanvas: Long,
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            rx: Float,
            ry: Float,
            nativePaint: Long,
        ) =
            BaseCanvasNatives.nDrawRoundRect(
                nativeCanvas,
                left,
                top,
                right,
                bottom,
                rx,
                ry,
                nativePaint,
            )

        private fun nDrawDoubleRoundRect(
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
        ) =
            BaseCanvasNatives.nDrawDoubleRoundRect(
                nativeCanvas,
                outerLeft,
                outerTop,
                outerRight,
                outerBottom,
                outerRx,
                outerRy,
                innerLeft,
                innerTop,
                innerRight,
                innerBottom,
                innerRx,
                innerRy,
                nativePaint,
            )

        private fun nDrawDoubleRoundRect(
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
        ) =
            BaseCanvasNatives.nDrawDoubleRoundRect(
                nativeCanvas,
                outerLeft,
                outerTop,
                outerRight,
                outerBottom,
                outerRadii,
                innerLeft,
                innerTop,
                innerRight,
                innerBottom,
                innerRadii,
                nativePaint,
            )

        private fun nDrawPath(nativeCanvas: Long, nativePath: Long, nativePaint: Long) =
            BaseCanvasNatives.nDrawPath(nativeCanvas, nativePath, nativePaint)

        private fun nDrawRegion(nativeCanvas: Long, nativeRegion: Long, nativePaint: Long) =
            BaseCanvasNatives.nDrawRegion(nativeCanvas, nativeRegion, nativePaint)

        private fun nDrawNinePatch(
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
        ) =
            BaseCanvasNatives.nDrawNinePatch(
                nativeCanvas,
                nativeBitmap,
                ninePatch,
                dstLeft,
                dstTop,
                dstRight,
                dstBottom,
                nativePaintOrZero,
                screenDensity,
                bitmapDensity,
            )

        private fun nDrawBitmapMatrix(
            nativeCanvas: Long,
            bitmapHandle: Long,
            nativeMatrix: Long,
            nativePaint: Long,
        ) =
            BaseCanvasNatives.nDrawBitmapMatrix(
                nativeCanvas,
                bitmapHandle,
                nativeMatrix,
                nativePaint,
            )

        private fun nDrawBitmapMesh(
            nativeCanvas: Long,
            bitmapHandle: Long,
            meshWidth: Int,
            meshHeight: Int,
            verts: FloatArray,
            vertOffset: Int,
            colors: IntArray,
            colorOffset: Int,
            nativePaint: Long,
        ) =
            BaseCanvasNatives.nDrawBitmapMesh(
                nativeCanvas,
                bitmapHandle,
                meshWidth,
                meshHeight,
                verts,
                vertOffset,
                colors,
                colorOffset,
                nativePaint,
            )

        private fun nDrawVertices(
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
        ) =
            BaseCanvasNatives.nDrawVertices(
                nativeCanvas,
                mode,
                n,
                verts,
                vertOffset,
                texs,
                texOffset,
                colors,
                colorOffset,
                indices,
                indexOffset,
                indexCount,
                nativePaint,
            )

        private fun nDrawMesh(nativeCanvas: Long, nativeMesh: Long, mode: Int, nativePaint: Long) =
            BaseCanvasNatives.nDrawMesh(nativeCanvas, nativeMesh, mode, nativePaint)

        private fun nDrawGlyphs(
            nativeCanvas: Long,
            glyphIds: IntArray,
            positions: FloatArray,
            glyphIdStart: Int,
            positionStart: Int,
            glyphCount: Int,
            nativeFont: Long,
            nativePaint: Long,
        ) =
            BaseCanvasNatives.nDrawGlyphs(
                nativeCanvas,
                glyphIds,
                positions,
                glyphIdStart,
                positionStart,
                glyphCount,
                nativeFont,
                nativePaint,
            )

        private fun nDrawText(
            nativeCanvas: Long,
            text: CharArray,
            index: Int,
            count: Int,
            x: Float,
            y: Float,
            flags: Int,
            nativePaint: Long,
        ) = BaseCanvasNatives.nDrawText(nativeCanvas, text, index, count, x, y, flags, nativePaint)

        private fun nDrawText(
            nativeCanvas: Long,
            text: String,
            start: Int,
            end: Int,
            x: Float,
            y: Float,
            flags: Int,
            nativePaint: Long,
        ) = BaseCanvasNatives.nDrawText(nativeCanvas, text, start, end, x, y, flags, nativePaint)

        private fun nDrawTextRun(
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
        ) =
            BaseCanvasNatives.nDrawTextRun(
                nativeCanvas,
                text,
                start,
                end,
                contextStart,
                contextEnd,
                x,
                y,
                isRtl,
                nativePaint,
            )

        private fun nDrawTextRun(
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
        ) =
            BaseCanvasNatives.nDrawTextRun(
                nativeCanvas,
                text,
                start,
                count,
                contextStart,
                contextCount,
                x,
                y,
                isRtl,
                nativePaint,
                nativePrecomputedText,
            )

        private fun nDrawTextOnPath(
            nativeCanvas: Long,
            text: CharArray,
            index: Int,
            count: Int,
            nativePath: Long,
            hOffset: Float,
            vOffset: Float,
            bidiFlags: Int,
            nativePaint: Long,
        ) =
            BaseCanvasNatives.nDrawTextOnPath(
                nativeCanvas,
                text,
                index,
                count,
                nativePath,
                hOffset,
                vOffset,
                bidiFlags,
                nativePaint,
            )

        private fun nDrawTextOnPath(
            nativeCanvas: Long,
            text: String,
            nativePath: Long,
            hOffset: Float,
            vOffset: Float,
            flags: Int,
            nativePaint: Long,
        ) =
            BaseCanvasNatives.nDrawTextOnPath(
                nativeCanvas,
                text,
                nativePath,
                hOffset,
                vOffset,
                flags,
                nativePaint,
            )

        private fun nPunchHole(
            renderer: Long,
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            rx: Float,
            ry: Float,
            alpha: Float,
        ) = BaseCanvasNatives.nPunchHole(renderer, left, top, right, bottom, rx, ry, alpha)
    }
}
