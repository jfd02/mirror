// Translated from frameworks/base/libs/hwui/hwui/Paint.h (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2013 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics.hwui

import minikin.*

class Paint {
    constructor() { TODO("T2") }

    constructor(paint: Paint) { TODO("T2") }

    fun assign(other: Paint): Paint = TODO("T2")

    fun toSkPaint(): org.jetbrains.skia.Paint = TODO("T2")

    fun reset() { TODO("T2") }

    fun setAntiAlias(arg0: Boolean) { TODO("T2") }

    fun isAntiAlias(): Boolean = TODO("T2")

    fun setDither(dither: Boolean) { TODO("T2") }

    fun isDither(): Boolean = TODO("T2")

    fun getColor(): Int = TODO("T2")

    fun getColor4f(): org.jetbrains.skia.Color4f = TODO("T2")

    fun setColor(color: Int) { TODO("T2") }

    fun setColor(color: org.jetbrains.skia.Color4f, cs: org.jetbrains.skia.ColorSpace? = null) { TODO("T2") }

    fun setColor4f(color: org.jetbrains.skia.Color4f, cs: org.jetbrains.skia.ColorSpace? = null) { TODO("T2") }

    fun setAlpha(a: Int) { TODO("T2") }

    fun setAlphaf(a: Float) { TODO("T2") }

    fun getAlphaf(): Float = TODO("T2")

    fun getAlpha(): Int = TODO("T2")

    fun getStyle(): org.jetbrains.skia.PaintMode = TODO("T2")

    fun setStyle(style: org.jetbrains.skia.PaintMode) { TODO("T2") }

    fun getStrokeWidth(): Float = TODO("T2")

    fun setStrokeWidth(width: Float) { TODO("T2") }

    fun getStrokeMiter(): Float = TODO("T2")

    fun setStrokeMiter(miter: Float) { TODO("T2") }

    fun getStrokeCap(): org.jetbrains.skia.PaintStrokeCap = TODO("T2")

    fun setStrokeCap(cap: org.jetbrains.skia.PaintStrokeCap) { TODO("T2") }

    fun getStrokeJoin(): org.jetbrains.skia.PaintStrokeJoin = TODO("T2")

    fun setStrokeJoin(join: org.jetbrains.skia.PaintStrokeJoin) { TODO("T2") }

    fun setBlendMode(mode: org.jetbrains.skia.BlendMode) { TODO("T2") }

    fun asBlendMode(): org.jetbrains.skia.BlendMode? = TODO("T2")

    fun getBlendMode_or(defaultMode: org.jetbrains.skia.BlendMode): org.jetbrains.skia.BlendMode = TODO("T2")

    fun getShader(): org.jetbrains.skia.Shader = TODO("T2")

    fun refShader(): org.jetbrains.skia.Shader = TODO("T2")

    fun setShader(shader: org.jetbrains.skia.Shader) { TODO("T2") }

    fun getColorFilter(): org.jetbrains.skia.ColorFilter = TODO("T2")

    fun refColorFilter(): org.jetbrains.skia.ColorFilter = TODO("T2")

    fun setColorFilter(filter: org.jetbrains.skia.ColorFilter) { TODO("T2") }

    fun getPathEffect(): org.jetbrains.skia.PathEffect = TODO("T2")

    fun refPathEffect(): org.jetbrains.skia.PathEffect = TODO("T2")

    fun setPathEffect(effect: org.jetbrains.skia.PathEffect) { TODO("T2") }

    fun getMaskFilter(): org.jetbrains.skia.MaskFilter = TODO("T2")

    fun refMaskFilter(): org.jetbrains.skia.MaskFilter = TODO("T2")

    fun setMaskFilter(filter: org.jetbrains.skia.MaskFilter) { TODO("T2") }

    fun getImageFilter(): org.jetbrains.skia.ImageFilter = TODO("T2")

    fun refImageFilter(): org.jetbrains.skia.ImageFilter = TODO("T2")

    fun setImageFilter(filter: org.jetbrains.skia.ImageFilter) { TODO("T2") }

    fun getBlender(): org.jetbrains.skia.BlendMode = TODO("T2")

    fun refBlender(): org.jetbrains.skia.BlendMode = TODO("T2")

    fun setBlender(blender: org.jetbrains.skia.BlendMode) { TODO("T2") }

    fun canComputeFastBounds(): Boolean = TODO("T2")

    fun computeFastBounds(
        orig: org.jetbrains.skia.Rect,
        storage: org.jetbrains.skia.Rect,
    ): org.jetbrains.skia.Rect = TODO("T2")

    fun computeFastStrokeBounds(
        orig: org.jetbrains.skia.Rect,
        storage: org.jetbrains.skia.Rect,
    ): org.jetbrains.skia.Rect = TODO("T2")

    fun getSkFont(): org.jetbrains.skia.Font = TODO("T2")

    fun getLooper(): BlurDrawLooper = TODO("T2")

    fun setLooper(looper: BlurDrawLooper) { TODO("T2") }

    fun nothingToDraw(): Boolean = TODO("T2")

    fun setLetterSpacing(letterSpacing: Float) { TODO("T2") }

    fun getLetterSpacing(): Float = TODO("T2")

    fun setWordSpacing(wordSpacing: Float) { TODO("T2") }

    fun getWordSpacing(): Float = TODO("T2")

    fun setFontFeatureSettings(fontFeatures: String) { TODO("T2") }

    fun resetFontFeatures() { TODO("T2") }

    fun getFontFeatureSettings(): MutableList<FontFeature> = TODO("T2")

    fun setMinikinLocaleListId(minikinLocaleListId: Int) { TODO("T2") }

    fun getMinikinLocaleListId(): Int = TODO("T2")

    fun resetFamilyVariant() { TODO("T2") }

    fun setFamilyVariant(variant: FamilyVariant) { TODO("T2") }

    fun getFamilyVariant(): FamilyVariant? = TODO("T2")

    fun setStartHyphenEdit(startHyphen: Int) { TODO("T2") }

    fun setEndHyphenEdit(endHyphen: Int) { TODO("T2") }

    fun getStartHyphenEdit(): StartHyphenEdit = TODO("T2")

    fun getEndHyphenEdit(): EndHyphenEdit = TODO("T2")

    fun setAndroidTypeface(typeface: Typeface) { TODO("T2") }

    fun getAndroidTypeface(): Typeface = TODO("T2")

    enum class Align(val value: Int) {
        kLeft_Align(0),
        kCenter_Align(1),
        kRight_Align(2),
    }

    fun getTextAlign(): Align = TODO("T2")

    fun setTextAlign(align: Align) { TODO("T2") }

    fun isStrikeThru(): Boolean = TODO("T2")

    fun setStrikeThru(st: Boolean) { TODO("T2") }

    fun isUnderline(): Boolean = TODO("T2")

    fun setUnderline(u: Boolean) { TODO("T2") }

    fun isDevKern(): Boolean = TODO("T2")

    fun setDevKern(d: Boolean) { TODO("T2") }

    fun getRunFlag(): RunFlag = TODO("T2")

    fun setRunFlag(runFlag: RunFlag) { TODO("T2") }

    fun isFilterBitmap(): Boolean = TODO("T2")

    fun setFilterBitmap(filter: Boolean) { TODO("T2") }

    fun filterMode(): org.jetbrains.skia.FilterMode = TODO("T2")

    fun sampling(): org.jetbrains.skia.SamplingMode = TODO("T2")

    fun isVerticalText(): Boolean = TODO("T2")

    fun setVariationOverride(varSettings: VariationSettings) { TODO("T2") }

    fun getFontVariationOverride(): VariationSettings = TODO("T2")

    fun getJavaFlags(): Int = TODO("T2")

    fun setJavaFlags(arg0: Int) { TODO("T2") }

    private var mSkPaint: org.jetbrains.skia.Paint
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var mFont: org.jetbrains.skia.Font
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var mLooper: BlurDrawLooper
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var mLetterSpacing: Float
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var mWordSpacing: Float
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var mFontFeatureSettings: MutableList<FontFeature>
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var mFontVariationOverride: VariationSettings
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var mMinikinLocaleListId: Int
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var mFamilyVariant: FamilyVariant?
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var mHyphenEdit: Int
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private val mTypeface: Typeface
        get() = TODO("T2")

    private var mAlign: Align
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var mFilterBitmap: Boolean
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var mStrikeThru: Boolean
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var mUnderline: Boolean
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var mDevKern: Boolean
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var mRunFlag: RunFlag
        get() = TODO("T2")
        set(value) { TODO("T2") }

    private var mVerticalText: Boolean
        get() = TODO("T2")
        set(value) { TODO("T2") }

    companion object {
        const val kStdStrikeThru_Offset: Float = (-6.00f / 21.00f)

        const val kStdUnderline_Offset: Float = (1.00f / 9.00f)

        const val kStdUnderline_Thickness: Float = (1.00f / 18.00f)

        const val kStdUnderline_Top: Float = kStdUnderline_Offset - 0.05f * kStdUnderline_Thickness

        const val kStdStrikeThru_Thickness: Float = kStdUnderline_Thickness

        const val kStdStrikeThru_Top: Float = kStdStrikeThru_Offset - 0.05f * kStdStrikeThru_Thickness

        fun GetSkPaintJavaFlags(arg0: org.jetbrains.skia.Paint): Int = TODO("T2")

        fun SetSkPaintJavaFlags(arg0: org.jetbrains.skia.Paint, flags: Int) { TODO("T2") }
    }
}
