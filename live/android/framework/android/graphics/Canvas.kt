// Translated from frameworks/base/graphics/java/android/graphics/Canvas.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

import android.app.compat.CompatChanges
import android.graphics.fonts.Font
import android.graphics.natives.CanvasNatives
import android.graphics.text.MeasuredText
import android.util.DisplayMetrics
import libcore.util.NativeAllocationRegistry
import org.jetbrains.skia.Bitmap as SkBitmap
import org.jetbrains.skia.impl.getPtr
import org.jetbrains.skia.impl.reachabilityBarrier
import org.jetbrains.skiko.InternalSkikoApi

open class Canvas : BaseCanvas {
    open val nativeCanvasWrapper: Long
        get() = mNativeCanvasWrapper

    private var releaseNative: (() -> Unit)? = null

    constructor() : super() {
        if (!isHardwareAccelerated) {
            mNativeCanvasWrapper = nInitRaster(0L)
            releaseNative = NativeAllocationRegistry.register(this, mNativeCanvasWrapper, nGetNativeFinalizer())
        }
    }

    // Divergence: the host's Skiko Bitmap supplies the raster pixels.
    constructor(bitmap: Bitmap) : this(bitmap.skiaBitmap)

    @OptIn(InternalSkikoApi::class)
    constructor(bitmap: SkBitmap) : super() {
        mNativeCanvasWrapper = nInitRaster(getPtr(bitmap).toLong())
        releaseNative = NativeAllocationRegistry.register(this, mNativeCanvasWrapper, nGetNativeFinalizer())
        reachabilityBarrier(bitmap)
    }

    @OptIn(InternalSkikoApi::class)
    fun setBitmap(bitmap: Bitmap?) {
        nSetBitmap(mNativeCanvasWrapper, getPtr(bitmap?.skiaBitmap).toLong())
        reachabilityBarrier(bitmap)
    }

    constructor(nativeCanvas: Long) : super() {
        check(nativeCanvas != 0L)
        mNativeCanvasWrapper = nativeCanvas
        // Divergence: the browser uses the preview's density in place of
        // Bitmap.getDefaultDensity().
        mDensity = (DisplayMetrics.DENSITY * DisplayMetrics.DENSITY_DEFAULT).toInt()
    }

    override val isHardwareAccelerated: Boolean
        get() = false

    open fun enableZ() {}

    open fun disableZ() {}

    open val isHighContrastText: Boolean
        get() = nIsHighContrastText(mNativeCanvasWrapper)

    open val isOpaque: Boolean
        get() = nIsOpaque(mNativeCanvasWrapper)

    open val width: Int
        get() = nGetWidth(mNativeCanvasWrapper)

    open val height: Int
        get() = nGetHeight(mNativeCanvasWrapper)

    open var density: Int
        get() = mDensity
        set(value) {
            mDensity = value
        }

    open fun setScreenDensity(density: Int) {
        mScreenDensity = density
    }

    open fun save(): Int = nSave(mNativeCanvasWrapper, MATRIX_SAVE_FLAG or CLIP_SAVE_FLAG)

    open fun save(saveFlags: Int): Int = nSave(mNativeCanvasWrapper, saveFlags)

    open fun saveLayer(bounds: RectF?, paint: Paint?, saveFlags: Int = ALL_SAVE_FLAG): Int {
        val actualBounds = bounds ?: RectF(clipBounds)
        checkValidSaveFlags(saveFlags)
        return saveLayer(actualBounds.left, actualBounds.top, actualBounds.right, actualBounds.bottom, paint)
    }

    open fun saveLayer(
        left: Float, top: Float, right: Float, bottom: Float, paint: Paint?, saveFlags: Int = ALL_SAVE_FLAG,
    ): Int {
        checkValidSaveFlags(saveFlags)
        return nSaveLayer(mNativeCanvasWrapper, left, top, right, bottom, paint?.nativeInstance ?: 0L)
    }

    open fun saveLayerAlpha(bounds: RectF?, alpha: Int, saveFlags: Int = ALL_SAVE_FLAG): Int {
        val actualBounds = bounds ?: RectF(clipBounds)
        checkValidSaveFlags(saveFlags)
        return saveLayerAlpha(actualBounds.left, actualBounds.top, actualBounds.right, actualBounds.bottom, alpha)
    }

    open fun saveLayerAlpha(
        left: Float, top: Float, right: Float, bottom: Float, alpha: Int, saveFlags: Int = ALL_SAVE_FLAG,
    ): Int {
        checkValidSaveFlags(saveFlags)
        return nSaveLayerAlpha(mNativeCanvasWrapper, left, top, right, bottom, alpha.coerceIn(0, 255))
    }

    open fun saveUnclippedLayer(left: Int, top: Int, right: Int, bottom: Int): Int =
        nSaveUnclippedLayer(mNativeCanvasWrapper, left, top, right, bottom)

    open fun restoreUnclippedLayer(saveCount: Int, paint: Paint) {
        nRestoreUnclippedLayer(mNativeCanvasWrapper, saveCount, paint.nativeInstance)
    }

    open fun restore() {
        check(nRestore(mNativeCanvasWrapper)) { "Underflow in restore - more restores than saves" }
    }

    open val saveCount: Int
        get() = nGetSaveCount(mNativeCanvasWrapper)

    open fun restoreToCount(saveCount: Int) {
        require(saveCount >= 1) { "Underflow in restoreToCount - more restores than saves" }
        nRestoreToCount(mNativeCanvasWrapper, saveCount)
    }

    open fun translate(dx: Float, dy: Float) {
        if (dx == 0.0f && dy == 0.0f) return
        nTranslate(mNativeCanvasWrapper, dx, dy)
    }

    open fun scale(sx: Float, sy: Float) {
        if (sx == 1.0f && sy == 1.0f) return
        nScale(mNativeCanvasWrapper, sx, sy)
    }

    fun scale(sx: Float, sy: Float, px: Float, py: Float) {
        if (sx == 1.0f && sy == 1.0f) return
        translate(px, py)
        scale(sx, sy)
        translate(-px, -py)
    }

    open fun rotate(degrees: Float) {
        if (degrees == 0.0f) return
        nRotate(mNativeCanvasWrapper, degrees)
    }

    fun rotate(degrees: Float, px: Float, py: Float) {
        if (degrees == 0.0f) return
        translate(px, py)
        rotate(degrees)
        translate(-px, -py)
    }

    open fun skew(sx: Float, sy: Float) {
        if (sx == 0.0f && sy == 0.0f) return
        nSkew(mNativeCanvasWrapper, sx, sy)
    }

    open fun concat(matrix: Matrix?) {
        if (matrix != null) nConcat(mNativeCanvasWrapper, matrix.ni())
    }

    open fun concat(m: Matrix44?) {
        if (m != null) nConcat(mNativeCanvasWrapper, m.mBackingArray)
    }

    open fun setMatrix(matrix: Matrix?) {
        nSetMatrix(mNativeCanvasWrapper, (if (matrix == null) 0L else matrix.ni()))
    }

    open fun getMatrix(ctm: Matrix) {
        nGetMatrix(mNativeCanvasWrapper, ctm.ni())
    }

    var matrix: Matrix
        get() = Matrix().also { getMatrix(it) }
        set(value) {
            setMatrix(value)
        }

    open fun clipRect(rect: RectF, op: Region.Op): Boolean {
        checkValidClipOp(op)
        return nClipRect(
            mNativeCanvasWrapper,
            rect.left,
            rect.top,
            rect.right,
            rect.bottom,
            op.nativeInt,
        )
    }

    open fun clipRect(rect: Rect, op: Region.Op): Boolean {
        checkValidClipOp(op)
        return nClipRect(
            mNativeCanvasWrapper,
            rect.left.toFloat(),
            rect.top.toFloat(),
            rect.right.toFloat(),
            rect.bottom.toFloat(),
            op.nativeInt,
        )
    }

    open fun clipRect(rect: RectF): Boolean {
        return nClipRect(
            mNativeCanvasWrapper,
            rect.left,
            rect.top,
            rect.right,
            rect.bottom,
            Region.Op.INTERSECT.nativeInt,
        )
    }

    open fun clipRect(rect: Rect): Boolean {
        return nClipRect(
            mNativeCanvasWrapper,
            rect.left.toFloat(),
            rect.top.toFloat(),
            rect.right.toFloat(),
            rect.bottom.toFloat(),
            Region.Op.INTERSECT.nativeInt,
        )
    }

    open fun clipRect(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        op: Region.Op,
    ): Boolean {
        checkValidClipOp(op)
        return nClipRect(mNativeCanvasWrapper, left, top, right, bottom, op.nativeInt)
    }

    open fun clipRect(left: Float, top: Float, right: Float, bottom: Float): Boolean {
        return nClipRect(
            mNativeCanvasWrapper,
            left,
            top,
            right,
            bottom,
            Region.Op.INTERSECT.nativeInt,
        )
    }

    open fun clipRect(left: Int, top: Int, right: Int, bottom: Int): Boolean {
        return nClipRect(
            mNativeCanvasWrapper,
            left.toFloat(),
            top.toFloat(),
            right.toFloat(),
            bottom.toFloat(),
            Region.Op.INTERSECT.nativeInt,
        )
    }

    open fun clipOutRect(left: Float, top: Float, right: Float, bottom: Float): Boolean =
        nClipRect(mNativeCanvasWrapper, left, top, right, bottom, Region.Op.DIFFERENCE.nativeInt)

    open fun clipShader(shader: Shader) =
        nClipShader(mNativeCanvasWrapper, shader.nativeInstance, Region.Op.INTERSECT.nativeInt)

    open fun clipOutShader(shader: Shader) =
        nClipShader(mNativeCanvasWrapper, shader.nativeInstance, Region.Op.DIFFERENCE.nativeInt)

    open var drawFilter: DrawFilter? = null
        set(value) {
            nSetDrawFilter(mNativeCanvasWrapper, value?.mNativeInt ?: 0L)
            field = value
        }

    open fun clipPath(path: Path, op: Region.Op): Boolean {
        checkValidClipOp(op)
        return nClipPath(mNativeCanvasWrapper, path.readOnlyNI(), op.nativeInt)
    }

    open fun clipPath(path: Path): Boolean = clipPath(path, Region.Op.INTERSECT)

    enum class EdgeType {
        BW,
        AA,
    }

    open fun quickReject(rect: RectF, type: EdgeType): Boolean {
        return nQuickReject(mNativeCanvasWrapper, rect.left, rect.top, rect.right, rect.bottom)
    }

    open fun quickReject(rect: RectF): Boolean {
        return nQuickReject(mNativeCanvasWrapper, rect.left, rect.top, rect.right, rect.bottom)
    }

    open fun quickReject(path: Path, type: EdgeType): Boolean =
        nQuickReject(mNativeCanvasWrapper, path.readOnlyNI())

    open fun quickReject(path: Path): Boolean =
        nQuickReject(mNativeCanvasWrapper, path.readOnlyNI())

    open fun quickReject(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        type: EdgeType,
    ): Boolean = nQuickReject(mNativeCanvasWrapper, left, top, right, bottom)

    open fun quickReject(left: Float, top: Float, right: Float, bottom: Float): Boolean =
        nQuickReject(mNativeCanvasWrapper, left, top, right, bottom)

    open fun getClipBounds(bounds: Rect): Boolean = nGetClipBounds(mNativeCanvasWrapper, bounds)

    val clipBounds: Rect
        get() = Rect().also { getClipBounds(it) }

    enum class VertexMode(private val nativeInt: Int) {
        TRIANGLES(0),
        TRIANGLE_STRIP(1),
        TRIANGLE_FAN(2),
    }

    open fun release() {
        releaseNative?.invoke()
        releaseNative = null
        mNativeCanvasWrapper = 0L
    }

    override fun drawArc(
        oval: RectF,
        startAngle: Float,
        sweepAngle: Float,
        useCenter: Boolean,
        paint: Paint,
    ) {
        super.drawArc(oval, startAngle, sweepAngle, useCenter, paint)
    }

    override fun drawArc(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        startAngle: Float,
        sweepAngle: Float,
        useCenter: Boolean,
        paint: Paint,
    ) {
        super.drawArc(left, top, right, bottom, startAngle, sweepAngle, useCenter, paint)
    }

    override fun drawARGB(a: Int, r: Int, g: Int, b: Int) {
        super.drawARGB(a, r, g, b)
    }

    override fun drawCircle(cx: Float, cy: Float, radius: Float, paint: Paint) {
        super.drawCircle(cx, cy, radius, paint)
    }

    override fun drawColor(color: Int) {
        super.drawColor(color)
    }

    open fun drawColor(color: Long) {
        super.drawColor(color, BlendMode.SRC_OVER)
    }

    override fun drawColor(color: Int, mode: PorterDuff.Mode) {
        super.drawColor(color, mode)
    }

    override fun drawColor(color: Int, mode: BlendMode) {
        super.drawColor(color, mode)
    }

    override fun drawColor(color: Long, mode: BlendMode) {
        super.drawColor(color, mode)
    }

    override fun drawLine(startX: Float, startY: Float, stopX: Float, stopY: Float, paint: Paint) {
        super.drawLine(startX, startY, stopX, stopY, paint)
    }

    override fun drawLines(pts: FloatArray, offset: Int, count: Int, paint: Paint) {
        super.drawLines(pts, offset, count, paint)
    }

    override fun drawLines(pts: FloatArray, paint: Paint) {
        super.drawLines(pts, paint)
    }

    override fun drawOval(oval: RectF, paint: Paint) {
        super.drawOval(oval, paint)
    }

    override fun drawOval(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) {
        super.drawOval(left, top, right, bottom, paint)
    }

    override fun drawPaint(paint: Paint) {
        super.drawPaint(paint)
    }

    override fun drawPath(path: Path, paint: Paint) {
        super.drawPath(path, paint)
    }

    override fun drawPoint(x: Float, y: Float, paint: Paint) {
        super.drawPoint(x, y, paint)
    }

    override fun drawPoints(pts: FloatArray, offset: Int, count: Int, paint: Paint) {
        super.drawPoints(pts, offset, count, paint)
    }

    override fun drawPoints(pts: FloatArray, paint: Paint) {
        super.drawPoints(pts, paint)
    }

    override fun drawRect(rect: RectF, paint: Paint) {
        super.drawRect(rect, paint)
    }

    override fun drawRect(r: Rect, paint: Paint) {
        super.drawRect(r, paint)
    }

    override fun drawRect(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) {
        super.drawRect(left, top, right, bottom, paint)
    }

    override fun drawRGB(r: Int, g: Int, b: Int) {
        super.drawRGB(r, g, b)
    }

    override fun drawRoundRect(rect: RectF, rx: Float, ry: Float, paint: Paint) {
        super.drawRoundRect(rect, rx, ry, paint)
    }

    override fun drawRoundRect(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        rx: Float,
        ry: Float,
        paint: Paint,
    ) {
        super.drawRoundRect(left, top, right, bottom, rx, ry, paint)
    }

    override fun drawGlyphs(
        glyphIds: IntArray,
        glyphIdOffset: Int,
        positions: FloatArray,
        positionOffset: Int,
        glyphCount: Int,
        font: Font,
        paint: Paint,
    ) {
        super.drawGlyphs(
            glyphIds,
            glyphIdOffset,
            positions,
            positionOffset,
            glyphCount,
            font,
            paint,
        )
    }

    override fun drawText(
        text: CharArray,
        index: Int,
        count: Int,
        x: Float,
        y: Float,
        paint: Paint,
    ) {
        super.drawText(text, index, count, x, y, paint)
    }

    override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
        super.drawText(text, x, y, paint)
    }

    override fun drawText(text: String, start: Int, end: Int, x: Float, y: Float, paint: Paint) {
        super.drawText(text, start, end, x, y, paint)
    }

    override fun drawText(
        text: CharSequence,
        start: Int,
        end: Int,
        x: Float,
        y: Float,
        paint: Paint,
    ) {
        super.drawText(text, start, end, x, y, paint)
    }

    override fun drawTextOnPath(
        text: CharArray,
        index: Int,
        count: Int,
        path: Path,
        hOffset: Float,
        vOffset: Float,
        paint: Paint,
    ) {
        super.drawTextOnPath(text, index, count, path, hOffset, vOffset, paint)
    }

    override fun drawTextOnPath(
        text: String,
        path: Path,
        hOffset: Float,
        vOffset: Float,
        paint: Paint,
    ) {
        super.drawTextOnPath(text, path, hOffset, vOffset, paint)
    }

    override fun drawTextRun(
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
        super.drawTextRun(text, index, count, contextIndex, contextCount, x, y, isRtl, paint)
    }

    override fun drawTextRun(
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
        super.drawTextRun(text, start, end, contextStart, contextEnd, x, y, isRtl, paint)
    }

    override fun drawTextRun(
        text: MeasuredText,
        start: Int,
        end: Int,
        contextStart: Int,
        contextEnd: Int,
        x: Float,
        y: Float,
        isRtl: Boolean,
        paint: Paint,
    ) {
        super.drawTextRun(text, start, end, contextStart, contextEnd, x, y, isRtl, paint)
    }

    companion object {
        fun freeCaches() = nFreeCaches()

        fun freeTextLayoutCaches() = nFreeTextLayoutCaches()

        internal fun setCompatibilityVersion(apiLevel: Int) = nSetCompatibilityVersion(apiLevel)

        private fun checkValidSaveFlags(flags: Int) {
            if (CompatChanges.targetSdkVersion >= 28) {
                require(flags == ALL_SAVE_FLAG) { "Invalid Layer Save Flag - only ALL_SAVE_FLAGS is allowed" }
            }
        }

        private fun checkValidClipOp(op: Region.Op) {
            // The API 37 text path permits only INTERSECT and DIFFERENCE.
            require(op == Region.Op.INTERSECT || op == Region.Op.DIFFERENCE) {
                "Invalid Region.Op - only INTERSECT and DIFFERENCE are allowed"
            }
        }

        private fun nFreeCaches() = CanvasNatives.nFreeCaches()

        private fun nFreeTextLayoutCaches() = CanvasNatives.nFreeTextLayoutCaches()

        private fun nGetNativeFinalizer(): Long = CanvasNatives.nGetNativeFinalizer()

        private fun nSetCompatibilityVersion(apiLevel: Int) =
            CanvasNatives.nSetCompatibilityVersion(apiLevel)

        private fun nInitRaster(bitmapHandle: Long): Long = CanvasNatives.nInitRaster(bitmapHandle)

        private fun nSetBitmap(canvasHandle: Long, bitmapHandle: Long) =
            CanvasNatives.nSetBitmap(canvasHandle, bitmapHandle)

        private fun nGetClipBounds(nativeCanvas: Long, bounds: Rect): Boolean =
            CanvasNatives.nGetClipBounds(nativeCanvas, bounds)

        private fun nIsOpaque(canvasHandle: Long): Boolean = CanvasNatives.nIsOpaque(canvasHandle)

        private fun nIsHighContrastText(canvasHandle: Long): Boolean =
            CanvasNatives.nIsHighContrastText(canvasHandle)

        private fun nGetWidth(canvasHandle: Long): Int = CanvasNatives.nGetWidth(canvasHandle)

        private fun nGetHeight(canvasHandle: Long): Int = CanvasNatives.nGetHeight(canvasHandle)

        private fun nSave(canvasHandle: Long, saveFlags: Int): Int =
            CanvasNatives.nSave(canvasHandle, saveFlags)

        private fun nSaveLayer(
            nativeCanvas: Long,
            l: Float,
            t: Float,
            r: Float,
            b: Float,
            nativePaint: Long,
        ): Int = CanvasNatives.nSaveLayer(nativeCanvas, l, t, r, b, nativePaint)

        private fun nSaveLayerAlpha(
            nativeCanvas: Long,
            l: Float,
            t: Float,
            r: Float,
            b: Float,
            alpha: Int,
        ): Int = CanvasNatives.nSaveLayerAlpha(nativeCanvas, l, t, r, b, alpha)

        private fun nSaveUnclippedLayer(nativeCanvas: Long, l: Int, t: Int, r: Int, b: Int): Int =
            CanvasNatives.nSaveUnclippedLayer(nativeCanvas, l, t, r, b)

        private fun nRestoreUnclippedLayer(nativeCanvas: Long, saveCount: Int, nativePaint: Long) =
            CanvasNatives.nRestoreUnclippedLayer(nativeCanvas, saveCount, nativePaint)

        private fun nRestore(canvasHandle: Long): Boolean = CanvasNatives.nRestore(canvasHandle)

        private fun nRestoreToCount(canvasHandle: Long, saveCount: Int) =
            CanvasNatives.nRestoreToCount(canvasHandle, saveCount)

        private fun nGetSaveCount(canvasHandle: Long): Int =
            CanvasNatives.nGetSaveCount(canvasHandle)

        private fun nTranslate(canvasHandle: Long, dx: Float, dy: Float) =
            CanvasNatives.nTranslate(canvasHandle, dx, dy)

        private fun nScale(canvasHandle: Long, sx: Float, sy: Float) =
            CanvasNatives.nScale(canvasHandle, sx, sy)

        private fun nRotate(canvasHandle: Long, degrees: Float) =
            CanvasNatives.nRotate(canvasHandle, degrees)

        private fun nSkew(canvasHandle: Long, sx: Float, sy: Float) =
            CanvasNatives.nSkew(canvasHandle, sx, sy)

        private fun nConcat(nativeCanvas: Long, nativeMatrix: Long) =
            CanvasNatives.nConcat(nativeCanvas, nativeMatrix)

        private fun nConcat(nativeCanvas: Long, mat: FloatArray) =
            CanvasNatives.nConcat(nativeCanvas, mat)

        private fun nSetMatrix(nativeCanvas: Long, nativeMatrix: Long) =
            CanvasNatives.nSetMatrix(nativeCanvas, nativeMatrix)

        private fun nClipRect(
            nativeCanvas: Long,
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            regionOp: Int,
        ): Boolean = CanvasNatives.nClipRect(nativeCanvas, left, top, right, bottom, regionOp)

        private fun nClipPath(nativeCanvas: Long, nativePath: Long, regionOp: Int): Boolean =
            CanvasNatives.nClipPath(nativeCanvas, nativePath, regionOp)

        private fun nClipShader(nativeCanvas: Long, nativeShader: Long, regionOp: Int) =
            CanvasNatives.nClipShader(nativeCanvas, nativeShader, regionOp)

        private fun nSetDrawFilter(nativeCanvas: Long, nativeFilter: Long) =
            CanvasNatives.nSetDrawFilter(nativeCanvas, nativeFilter)

        private fun nGetMatrix(nativeCanvas: Long, nativeMatrix: Long) =
            CanvasNatives.nGetMatrix(nativeCanvas, nativeMatrix)

        private fun nQuickReject(nativeCanvas: Long, nativePath: Long): Boolean =
            CanvasNatives.nQuickReject(nativeCanvas, nativePath)

        private fun nQuickReject(
            nativeCanvas: Long,
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
        ): Boolean = CanvasNatives.nQuickReject(nativeCanvas, left, top, right, bottom)

        private const val MAXIMUM_BITMAP_SIZE: Int = 32766

        const val MATRIX_SAVE_FLAG: Int = 1

        const val CLIP_SAVE_FLAG: Int = 2

        const val HAS_ALPHA_LAYER_SAVE_FLAG: Int = 4

        const val FULL_COLOR_LAYER_SAVE_FLAG: Int = 8

        const val CLIP_TO_LAYER_SAVE_FLAG: Int = 16

        const val ALL_SAVE_FLAG: Int = 31
    }
}
