// Translated from frameworks/base/graphics/java/android/graphics/Paint.java (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2006 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.graphics

import libcore.util.NativeAllocationRegistry
import android.app.compat.CompatChanges
import android.graphics.fonts.FontVariationAxis
import android.graphics.natives.PaintNatives
import android.os.LocaleList
import android.text.GraphicsOperations
import android.text.SpannableString
import android.text.SpannedString
import android.text.TextUtils
import android.util.Log
import java.util.Locale

open class Paint {
    private val releaseNative: () -> Unit
    internal fun releaseNativeObject() = releaseNative()

    private var mNativePaint: Long

    private var mNativeShader: Long = 0L

    private var mNativeColorFilter: Long = 0L

    private var mNativeXfermode: Long = 0L

    private var mColor: Long = 0L

    private var mColorFilter: ColorFilter? = null

    private var mMaskFilter: MaskFilter? = null

    private var mPathEffect: PathEffect? = null

    private var mShader: Shader? = null

    private var mTypeface: Typeface? = null

    private var mXfermode: Xfermode? = null

    private var mHasCompatScaling: Boolean = false

    private var mCompatScaling: Float = 0f

    private var mInvCompatScaling: Float = 0f

    private var mLocales: LocaleList? = null

    private var mFontFeatureSettings: String? = null

    private var mFontVariationSettings: String? = null

    private var mFontVariationOverride: String? = null

    private var mShadowLayerRadius: Float = 0f

    private var mShadowLayerDx: Float = 0f

    private var mShadowLayerDy: Float = 0f

    private var mShadowLayerColor: Long = 0L

    var mBidiFlags: Int = BIDI_DEFAULT_LTR

    private open class ClassAttributesHolder {

        companion object {
            val sStyleArray: Array<Style> = arrayOf(Style.FILL, Style.STROKE, Style.FILL_AND_STROKE)

            val sCapArray: Array<Cap> = arrayOf(Cap.BUTT, Cap.ROUND, Cap.SQUARE)

            val sJoinArray: Array<Join> = arrayOf(Join.MITER, Join.ROUND, Join.BEVEL)

            val sAlignArray: Array<Align> = arrayOf(Align.LEFT, Align.CENTER, Align.RIGHT)
        }
    }

    enum class Style(internal val nativeInt: Int) {
        FILL(0),
        STROKE(1),
        FILL_AND_STROKE(2),
    }

    enum class Cap(internal val nativeInt: Int) {
        BUTT(0),
        ROUND(1),
        SQUARE(2),
    }

    enum class Join(internal val nativeInt: Int) {
        MITER(0),
        ROUND(1),
        BEVEL(2),
    }

    enum class Align(internal val nativeInt: Int) {
        LEFT(0),
        CENTER(1),
        RIGHT(2),
    }

    constructor() : this(ANTI_ALIAS_FLAG)

    constructor(flags: Int) {
        mNativePaint = nInit()
        releaseNative = NativeAllocationRegistry.register(this, mNativePaint, nGetNativeFinalizer())
        this.flags = flags or HIDDEN_DEFAULT_PAINT_FLAGS
        // TODO: Turning off hinting has undesirable side effects, we need to
        //       revisit hinting once we add support for subpixel positioning
        // setHinting(DisplayMetrics.DENSITY_DEVICE >= DisplayMetrics.DENSITY_TV
        //        ? HINTING_OFF : HINTING_ON);
        mInvCompatScaling = 1f
        mCompatScaling = mInvCompatScaling
        textLocales = LocaleList.adjustedDefault
        mColor = Color.pack(Color.BLACK)
        resetElegantTextHeight()
    }

    constructor(paint: Paint) {
        mNativePaint = nInitWithPaint(paint.nativeInstance)
        releaseNative = NativeAllocationRegistry.register(this, mNativePaint, nGetNativeFinalizer())
        setClassVariablesFrom(paint)
    }

    open fun reset() {
        nReset(mNativePaint)
        flags = HIDDEN_DEFAULT_PAINT_FLAGS or ANTI_ALIAS_FLAG

        // TODO: Turning off hinting has undesirable side effects, we need to
        //       revisit hinting once we add support for subpixel positioning
        // setHinting(DisplayMetrics.DENSITY_DEVICE >= DisplayMetrics.DENSITY_TV
        //        ? HINTING_OFF : HINTING_ON);

        mColor = Color.pack(Color.BLACK)
        mColorFilter = null
        mMaskFilter = null
        mPathEffect = null
        mShader = null
        mNativeShader = 0L
        mNativeXfermode = 0L
        mTypeface = null
        mXfermode = null

        mHasCompatScaling = false
        mCompatScaling = 1f
        mInvCompatScaling = 1f

        mBidiFlags = BIDI_DEFAULT_LTR
        textLocales = LocaleList.adjustedDefault
        resetElegantTextHeight()
        mFontFeatureSettings = null
        setFontVariationSettings(null)
        fontVariationOverride = null
        setTypeface(null)

        mShadowLayerRadius = 0.0f
        mShadowLayerDx = 0.0f
        mShadowLayerDy = 0.0f
        mShadowLayerColor = Color.pack(0)
    }

    open fun `set`(src: Paint) {
        if (this !== src) {
            // copy over the native settings
            nSet(mNativePaint, src.mNativePaint)
            setClassVariablesFrom(src)
        }
    }

    private fun setClassVariablesFrom(paint: Paint) {
        mColor = paint.mColor
        mColorFilter = paint.mColorFilter
        mMaskFilter = paint.mMaskFilter
        mPathEffect = paint.mPathEffect
        mShader = paint.mShader
        mNativeShader = paint.mNativeShader
        mTypeface = paint.mTypeface
        mXfermode = paint.mXfermode
        mNativeXfermode = paint.mNativeXfermode

        mHasCompatScaling = paint.mHasCompatScaling
        mCompatScaling = paint.mCompatScaling
        mInvCompatScaling = paint.mInvCompatScaling

        mBidiFlags = paint.mBidiFlags
        mLocales = paint.mLocales
        mFontFeatureSettings = paint.mFontFeatureSettings
        mFontVariationSettings = paint.mFontVariationSettings

        mShadowLayerRadius = paint.mShadowLayerRadius
        mShadowLayerDx = paint.mShadowLayerDx
        mShadowLayerDy = paint.mShadowLayerDy
        mShadowLayerColor = paint.mShadowLayerColor
    }

    private fun resetElegantTextHeight() {
        if (CompatChanges.isChangeEnabled(DEPRECATE_UI_FONT, 35)) {
            nSetElegantTextHeight(mNativePaint, ELEGANT_TEXT_HEIGHT_UNSET)
        } else {
            nSetElegantTextHeight(mNativePaint, ELEGANT_TEXT_HEIGHT_DISABLED)
        }
    }

    open fun setCompatibilityScaling(factor: Float) {
        if (factor == 1f) {
            mHasCompatScaling = false
            mInvCompatScaling = 1.0f
            mCompatScaling = mInvCompatScaling
        } else {
            mHasCompatScaling = true
            mCompatScaling = factor
            mInvCompatScaling = 1.0f / factor
        }
    }

    open val nativeInstance: Long
        get() {
            val filter = isFilterBitmap
            val newNativeShader = mShader?.getNativeInstance(filter) ?: 0L
            if (newNativeShader != mNativeShader) {
                mNativeShader = newNativeShader
                nSetShader(mNativePaint, mNativeShader)
            }
            val newNativeColorFilter = mColorFilter?.nativeInstance ?: 0L
            if (newNativeColorFilter != mNativeColorFilter) {
                mNativeColorFilter = newNativeColorFilter
                nSetColorFilter(mNativePaint, mNativeColorFilter)
            }
            // Not ported: runtime shaders and blenders are outside the text path.
            return mNativePaint
        }

    private fun syncTextLocalesWithMinikin() {
        val languageTags = textLocales.toLanguageTags()
        val minikinLocaleListId = sMinikinLocaleListIdCache[languageTags]
        if (minikinLocaleListId == null) {
            val newID = nSetTextLocales(mNativePaint, languageTags)
            sMinikinLocaleListIdCache[languageTags] = newID
            return
        }
        nSetTextLocalesByMinikinLocaleListId(mNativePaint, minikinLocaleListId)
    }

    private fun installXfermode(xfermode: Xfermode?): Xfermode? {
        // Not ported: RuntimeXfermode is outside the text path.
        val newMode =
            (xfermode as? PorterDuffXfermode)?.porterDuffMode ?: PorterDuffXfermode.DEFAULT
        val curMode =
            (mXfermode as? PorterDuffXfermode)?.porterDuffMode ?: PorterDuffXfermode.DEFAULT
        if (newMode != curMode) nSetXfermode(mNativePaint, newMode)
        mXfermode = xfermode
        return xfermode
    }

    open var bidiFlags: Int
        get() = mBidiFlags
        set(value) {
            var flags = value
            // only flag value is the 3-bit BIDI control setting
            val maskedFlags = value and BIDI_FLAG_MASK
            if (maskedFlags > BIDI_MAX_FLAG_VALUE) {
                throw IllegalArgumentException("unknown bidi flag: " + maskedFlags)
            }
            mBidiFlags = maskedFlags
        }

    open var flags: Int
        get() = nGetFlags(mNativePaint)
        set(value) {
            nSetFlags(mNativePaint, value)
        }

    open var hinting: Int
        get() = nGetHinting(mNativePaint)
        set(value) {
            nSetHinting(mNativePaint, value)
        }

    var isAntiAlias: Boolean
        get() = (flags and ANTI_ALIAS_FLAG) != 0
        set(value) {
            nSetAntiAlias(mNativePaint, value)
        }

    var isDither: Boolean
        get() = (flags and DITHER_FLAG) != 0
        set(value) {
            nSetDither(mNativePaint, value)
        }

    var isLinearText: Boolean
        get() = (flags and LINEAR_TEXT_FLAG) != 0
        set(value) {
            nSetLinearText(mNativePaint, value)
        }

    var isSubpixelText: Boolean
        get() = (flags and SUBPIXEL_TEXT_FLAG) != 0
        set(value) {
            nSetSubpixelText(mNativePaint, value)
        }

    var isUnderlineText: Boolean
        get() = (flags and UNDERLINE_TEXT_FLAG) != 0
        set(value) {
            nSetUnderlineText(mNativePaint, value)
        }

    open val underlinePosition: Float
        get() = nGetUnderlinePosition(mNativePaint)

    open val underlineThickness: Float
        get() = nGetUnderlineThickness(mNativePaint)

    var isStrikeThruText: Boolean
        get() = (flags and STRIKE_THRU_TEXT_FLAG) != 0
        set(value) {
            nSetStrikeThruText(mNativePaint, value)
        }

    open val strikeThruPosition: Float
        get() = nGetStrikeThruPosition(mNativePaint)

    open val strikeThruThickness: Float
        get() = nGetStrikeThruThickness(mNativePaint)

    var isFakeBoldText: Boolean
        get() = (flags and FAKE_BOLD_TEXT_FLAG) != 0
        set(value) {
            nSetFakeBoldText(mNativePaint, value)
        }

    var isFilterBitmap: Boolean
        get() = (flags and FILTER_BITMAP_FLAG) != 0
        set(value) {
            nSetFilterBitmap(mNativePaint, value)
        }

    open var style: Style
        get() = ClassAttributesHolder.sStyleArray[nGetStyle(mNativePaint)]
        set(value) {
            nSetStyle(mNativePaint, value.nativeInt)
        }

    open var color: Int
        get() = Color.toArgb(mColor)
        set(value) {
            nSetColor(mNativePaint, value)
            mColor = Color.pack(value)
        }

    open val colorLong: Long
        get() = mColor

    open fun setColor(color: Long) {
        val cs = Color.colorSpace(color)

        nSetColor(mNativePaint, cs.nativeInstance, color)
        mColor = color
    }

    open var alpha: Int
        get() = androidRound(Color.alpha(mColor) * 255.0f)
        set(value) {
            // FIXME: No need to unpack this. Instead, just update the alpha bits.
            // b/122959599
            val cs = Color.colorSpace(mColor)
            val r = Color.red(mColor)
            val g = Color.green(mColor)
            val b = Color.blue(mColor)
            mColor = Color.pack(r, g, b, value * (1.0f / 255), cs)
            nSetAlpha(mNativePaint, value)
        }

    open fun setARGB(a: Int, r: Int, g: Int, b: Int) {
        color = (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    open var strokeWidth: Float
        get() = nGetStrokeWidth(mNativePaint)
        set(value) {
            nSetStrokeWidth(mNativePaint, value)
        }

    open var strokeMiter: Float
        get() = nGetStrokeMiter(mNativePaint)
        set(value) {
            nSetStrokeMiter(mNativePaint, value)
        }

    open var strokeCap: Cap
        get() = ClassAttributesHolder.sCapArray[nGetStrokeCap(mNativePaint)]
        set(value) {
            nSetStrokeCap(mNativePaint, value.nativeInt)
        }

    open var strokeJoin: Join
        get() = ClassAttributesHolder.sJoinArray[nGetStrokeJoin(mNativePaint)]
        set(value) {
            nSetStrokeJoin(mNativePaint, value.nativeInt)
        }

    open fun getFillPath(src: Path, dst: Path): Boolean =
        nGetFillPath(mNativePaint, src.readOnlyNI(), dst.mutateNI())

    open var shader: Shader?
        get() = mShader
        set(value) {
            setShader(value)
        }

    open fun setShader(shader: Shader?): Shader? {
        // If mShader changes, cached value of native shader aren't valid, since
        // old shader's pointer may be reused by another shader allocation later
        if (mShader != shader) {
            mNativeShader = -1L
            // Release any native references to the old shader content
            nSetShader(mNativePaint, 0L)
        }
        // Defer setting the shader natively until getNativeInstance() is called
        mShader = shader
        return shader
    }

    open var colorFilter: ColorFilter?
        get() = mColorFilter
        set(value) {
            setColorFilter(value)
        }

    open fun setColorFilter(filter: ColorFilter?): ColorFilter? {
        // If mColorFilter changes, cached value of native shader aren't valid, since
        // old shader's pointer may be reused by another shader allocation later
        if (mColorFilter != filter) {
            mNativeColorFilter = -1L
        }

        // Defer setting the filter natively until getNativeInstance() is called
        mColorFilter = filter
        return filter
    }

    open var xfermode: Xfermode?
        get() = mXfermode
        set(value) {
            setXfermode(value)
        }

    open var blendMode: BlendMode?
        get() {
            if (mXfermode == null || !(mXfermode is PorterDuffXfermode)) {
                return null
            } else {
                return BlendMode.fromValue(((mXfermode as PorterDuffXfermode)).porterDuffMode)
            }
        }
        set(value) {
            installXfermode((if (value != null) value.xfermode else null))
        }

    open fun setXfermode(xfermode: Xfermode?): Xfermode? = installXfermode(xfermode)

    open var pathEffect: PathEffect?
        get() = mPathEffect
        set(value) {
            setPathEffect(value)
        }

    open fun setPathEffect(effect: PathEffect?): PathEffect? {
        var effectNative = 0L
        if (effect != null) {
            effectNative = effect.native_instance
        }
        nSetPathEffect(mNativePaint, effectNative)
        mPathEffect = effect
        return effect
    }

    open var maskFilter: MaskFilter?
        get() = mMaskFilter
        set(value) {
            setMaskFilter(value)
        }

    open fun setMaskFilter(maskfilter: MaskFilter?): MaskFilter? {
        var maskfilterNative = 0L
        if (maskfilter != null) {
            maskfilterNative = maskfilter.native_instance
        }
        nSetMaskFilter(mNativePaint, maskfilterNative)
        mMaskFilter = maskfilter
        return maskfilter
    }

    open var typeface: Typeface?
        get() = mTypeface
        set(value) {
            setTypeface(value)
        }

    open fun setTypeface(typeface: Typeface?): Typeface? {
        val typefaceNative = (if (typeface == null) 0L else typeface.nativeInstance)
        nSetTypeface(mNativePaint, typefaceNative)
        mTypeface = typeface
        return typeface
    }

    open var rasterizer: Rasterizer?
        get() = null
        set(value) {
            setRasterizer(value)
        }

    open fun setRasterizer(rasterizer: Rasterizer?): Rasterizer? = rasterizer

    open fun setShadowLayer(radius: Float, dx: Float, dy: Float, shadowColor: Int) {
        setShadowLayer(radius, dx, dy, Color.pack(shadowColor))
    }

    open fun setShadowLayer(radius: Float, dx: Float, dy: Float, shadowColor: Long) {
        val cs = Color.colorSpace(shadowColor)
        nSetShadowLayer(mNativePaint, radius, dx, dy, cs.nativeInstance, shadowColor)

        mShadowLayerRadius = radius
        mShadowLayerDx = dx
        mShadowLayerDy = dy
        mShadowLayerColor = shadowColor
    }

    open fun clearShadowLayer() {
        setShadowLayer(0f, 0f, 0f, 0)
    }

    open fun hasShadowLayer(): Boolean = nHasShadowLayer(mNativePaint)

    open val shadowLayerRadius: Float
        get() = mShadowLayerRadius

    open val shadowLayerDx: Float
        get() = mShadowLayerDx

    open val shadowLayerDy: Float
        get() = mShadowLayerDy

    open val shadowLayerColor: Int
        get() = Color.toArgb(mShadowLayerColor)

    open val shadowLayerColorLong: Long
        get() = mShadowLayerColor

    open var textAlign: Align
        get() = ClassAttributesHolder.sAlignArray[nGetTextAlign(mNativePaint)]
        set(value) {
            nSetTextAlign(mNativePaint, value.nativeInt)
        }

    open var textLocale: Locale
        get() = checkNotNull(mLocales)[0]!!
        set(value) {
            if (value == null) {
                throw IllegalArgumentException("locale cannot be null")
            }
            if (mLocales != null && mLocales?.size == 1 && value == checkNotNull(mLocales)[0]!!) {
                return
            }
            mLocales = LocaleList(value)
            syncTextLocalesWithMinikin()
        }

    open var textLocales: LocaleList
        get() = checkNotNull(mLocales)
        set(value) {
            if (value == null || value.isEmpty) {
                throw IllegalArgumentException("locales cannot be null or empty")
            }
            if (value == mLocales) return
            mLocales = value
            syncTextLocalesWithMinikin()
        }

    open var isElegantTextHeight: Boolean
        get() = nGetElegantTextHeight(mNativePaint) != ELEGANT_TEXT_HEIGHT_DISABLED
        set(value) {
            if (!value && CompatChanges.isChangeEnabled(DEPRECATE_UI_FONT_ENFORCE, 36)) {
                Log.w(TAG, "The elegant text height cannot be turned off.")
                return
            }
            nSetElegantTextHeight(
                mNativePaint,
                (if (value) ELEGANT_TEXT_HEIGHT_ENABLED else ELEGANT_TEXT_HEIGHT_DISABLED),
            )
        }

    open var textSize: Float
        get() = nGetTextSize(mNativePaint)
        set(value) {
            nSetTextSize(mNativePaint, value)
        }

    open var textScaleX: Float
        get() = nGetTextScaleX(mNativePaint)
        set(value) {
            nSetTextScaleX(mNativePaint, value)
        }

    open var textSkewX: Float
        get() = nGetTextSkewX(mNativePaint)
        set(value) {
            nSetTextSkewX(mNativePaint, value)
        }

    open var letterSpacing: Float
        get() = nGetLetterSpacing(mNativePaint)
        set(value) {
            nSetLetterSpacing(mNativePaint, value)
        }

    open var wordSpacing: Float
        get() = nGetWordSpacing(mNativePaint)
        set(value) {
            nSetWordSpacing(mNativePaint, value)
        }

    open var fontFeatureSettings: String?
        get() = mFontFeatureSettings
        set(value) {
            var settings = value
            if (settings != null && settings == "") {
                settings = null
            }
            if (
                (settings == null && mFontFeatureSettings == null) ||
                    (settings != null && settings == mFontFeatureSettings)
            ) {
                return
            }
            mFontFeatureSettings = settings
            nSetFontFeatureSettings(mNativePaint, settings)
        }

    open var fontVariationSettings: String?
        get() = mFontVariationSettings
        set(value) {
            setFontVariationSettings(value)
        }

    open fun setFontVariationSettings(fontVariationSettings: String?): Boolean {
        val settings = fontVariationSettings?.takeUnless { it.isEmpty() }
        if (
            settings == mFontVariationSettings ||
                (settings != null && settings == mFontVariationSettings)
        ) {
            return true
        }

        if (settings == null || settings.length == 0) {
            mFontVariationSettings = null
            setTypeface(Typeface.createFromTypefaceWithVariation(mTypeface, emptyList()))
            return true
        }

        // The null typeface is valid and it is equivalent to Typeface.DEFAULT.
        // To call isSupportedAxes method, use Typeface.DEFAULT instance.
        val targetTypeface = (mTypeface ?: Typeface.DEFAULT)
        val axes = FontVariationAxis.fromFontVariationSettings(settings)
        val filteredAxes = ArrayList<FontVariationAxis>()
        for (axis in axes.orEmpty()) {
            if (targetTypeface.isSupportedAxes(axis.openTypeTagValue)) {
                filteredAxes.add(axis)
            }
        }
        if (filteredAxes.isEmpty()) {
            return false
        }
        mFontVariationSettings = settings
        setTypeface(Typeface.createFromTypefaceWithVariation(targetTypeface, filteredAxes))
        return true
    }

    open fun setFontVariationOverride(fontVariationOverride: String?) {
        if (fontVariationOverride == mFontVariationOverride) {
            return
        }

        val axes = FontVariationAxis.fromFontVariationSettingsForList(fontVariationOverride)
        val builderPtr = nCreateFontVariationBuilder(axes.size)
        for (i in 0 until axes.size) {
            val axis = axes[i]
            nAddFontVariationToBuilder(builderPtr, axis.openTypeTagValue, axis.styleValue)
        }
        nSetFontVariationOverride(mNativePaint, builderPtr)
        mFontVariationOverride = fontVariationOverride
    }

    open var fontVariationOverride: String?
        get() = mFontVariationOverride
        set(value) {
            setFontVariationOverride(value)
        }

    open var startHyphenEdit: Int
        get() = nGetStartHyphenEdit(mNativePaint)
        set(value) {
            nSetStartHyphenEdit(mNativePaint, value)
        }

    open var endHyphenEdit: Int
        get() = nGetEndHyphenEdit(mNativePaint)
        set(value) {
            nSetEndHyphenEdit(mNativePaint, value)
        }

    open fun ascent(): Float = nAscent(mNativePaint)

    open fun descent(): Float = nDescent(mNativePaint)

    open class FontMetrics {
        var top: Float = 0f

        var ascent: Float = 0f

        var descent: Float = 0f

        var bottom: Float = 0f

        var leading: Float = 0f

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other == null || !(other is FontMetrics)) return false
            val that = (other as FontMetrics)
            return that.top == top &&
                that.ascent == ascent &&
                that.descent == descent &&
                that.bottom == bottom &&
                that.leading == leading
        }

        override fun hashCode(): Int =
            arrayOf(top, ascent, descent, bottom, leading).contentHashCode()

        override fun toString(): String {
            return "FontMetrics{" +
                "top=" +
                top +
                ", ascent=" +
                ascent +
                ", descent=" +
                descent +
                ", bottom=" +
                bottom +
                ", leading=" +
                leading +
                '}'
        }
    }

    open fun getFontMetrics(metrics: FontMetrics?): Float =
        nGetFontMetrics(mNativePaint, metrics, false)

    open val fontMetrics: FontMetrics
        get() = FontMetrics().also { getFontMetrics(it) }

    open fun getFontMetricsForLocale(metrics: FontMetrics) {
        nGetFontMetrics(mNativePaint, metrics, true)
    }

    open fun getFontMetricsInt(
        text: CharSequence,
        start: Int,
        count: Int,
        contextStart: Int,
        contextCount: Int,
        isRtl: Boolean,
        outMetrics: FontMetricsInt,
    ) {

        if (text == null) {
            throw IllegalArgumentException("text must not be null")
        }
        if (start < 0 || start >= text.length) {
            throw IllegalArgumentException("start argument is out of bounds.")
        }
        if (count < 0 || start + count > text.length) {
            throw IllegalArgumentException("count argument is out of bounds.")
        }
        if (contextStart < 0 || contextStart >= text.length) {
            throw IllegalArgumentException("ctxStart argument is out of bounds.")
        }
        if (contextCount < 0 || contextStart + contextCount > text.length) {
            throw IllegalArgumentException("ctxCount argument is out of bounds.")
        }
        if (outMetrics == null) {
            throw IllegalArgumentException("outMetrics must not be null.")
        }

        if (count == 0) {
            getFontMetricsInt(outMetrics)
            return
        }

        if (text is String) {
            nGetFontMetricsIntForText(
                mNativePaint,
                (text as String),
                start,
                count,
                contextStart,
                contextCount,
                isRtl,
                outMetrics,
            )
        } else {
            val buf = TemporaryBuffer.obtain(contextCount)
            try {
                TextUtils.getChars(text, contextStart, contextStart + contextCount, buf, 0)
                nGetFontMetricsIntForText(
                    mNativePaint,
                    buf,
                    start - contextStart,
                    count,
                    0,
                    contextCount,
                    isRtl,
                    outMetrics,
                )
            } finally {
                TemporaryBuffer.recycle(buf)
            }
        }
    }

    open fun getFontMetricsInt(
        text: CharArray,
        start: Int,
        count: Int,
        contextStart: Int,
        contextCount: Int,
        isRtl: Boolean,
        outMetrics: FontMetricsInt,
    ) {
        if (text == null) {
            throw IllegalArgumentException("text must not be null")
        }
        if (start < 0 || start >= text.size) {
            throw IllegalArgumentException("start argument is out of bounds.")
        }
        if (count < 0 || start + count > text.size) {
            throw IllegalArgumentException("count argument is out of bounds.")
        }
        if (contextStart < 0 || contextStart >= text.size) {
            throw IllegalArgumentException("ctxStart argument is out of bounds.")
        }
        if (contextCount < 0 || contextStart + contextCount > text.size) {
            throw IllegalArgumentException("ctxCount argument is out of bounds.")
        }
        if (outMetrics == null) {
            throw IllegalArgumentException("outMetrics must not be null.")
        }

        if (count == 0) {
            getFontMetricsInt(outMetrics)
            return
        }

        nGetFontMetricsIntForText(
            mNativePaint,
            text,
            start,
            count,
            contextStart,
            contextCount,
            isRtl,
            outMetrics,
        )
    }

    open class FontMetricsInt {
        var top: Int = 0

        var ascent: Int = 0

        var descent: Int = 0

        var bottom: Int = 0

        var leading: Int = 0

        open fun `set`(fontMetricsInt: FontMetricsInt) {
            top = fontMetricsInt.top
            ascent = fontMetricsInt.ascent
            descent = fontMetricsInt.descent
            bottom = fontMetricsInt.bottom
            leading = fontMetricsInt.leading
        }

        open fun `set`(fontMetrics: FontMetrics) {
            // See GraphicsJNI::set_metrics_int method for consistency.
            top = kotlin.math.floor(fontMetrics.top).toInt()
            ascent = androidRound(fontMetrics.ascent)
            descent = androidRound(fontMetrics.descent)
            bottom = kotlin.math.ceil(fontMetrics.bottom).toInt()
            leading = androidRound(fontMetrics.leading)
        }

        override fun toString(): String {
            return "FontMetricsInt: top=" +
                top +
                " ascent=" +
                ascent +
                " descent=" +
                descent +
                " bottom=" +
                bottom +
                " leading=" +
                leading
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (!(other is FontMetricsInt)) return false
            val that = (other as FontMetricsInt)
            return top == that.top &&
                ascent == that.ascent &&
                descent == that.descent &&
                bottom == that.bottom &&
                leading == that.leading
        }

        override fun hashCode(): Int =
            arrayOf(top, ascent, descent, bottom, leading).contentHashCode()
    }

    open fun getFontMetricsInt(fmi: FontMetricsInt?): Int =
        nGetFontMetricsInt(mNativePaint, fmi, false)

    open val fontMetricsInt: FontMetricsInt
        get() = FontMetricsInt().also { getFontMetricsInt(it) }

    open fun getFontMetricsIntForLocale(metrics: FontMetricsInt) {
        nGetFontMetricsInt(mNativePaint, metrics, true)
    }

    class RunInfo {
        private var mClusterCount: Int = 0

        var clusterCount: Int
            get() = mClusterCount
            set(value) {
                mClusterCount = value
            }
    }

    open val fontSpacing: Float
        get() = getFontMetrics(null)

    open fun measureText(text: CharArray, index: Int, count: Int): Float {
        if (text == null) {
            throw IllegalArgumentException("text cannot be null")
        }
        if ((index or count) < 0 || index + count > text.size) {
            throw IndexOutOfBoundsException()
        }

        if (text.size == 0 || count == 0) {
            return 0f
        }
        val oldFlag = flags
        flags = flags or (TEXT_RUN_FLAG_LEFT_EDGE or TEXT_RUN_FLAG_RIGHT_EDGE)
        try {

            if (!mHasCompatScaling) {
                return kotlin.math
                    .ceil(
                        nGetTextAdvances(
                            mNativePaint,
                            text,
                            index,
                            count,
                            index,
                            count,
                            mBidiFlags,
                            null,
                            0,
                        )
                    )
                    .toFloat()
            }

            val oldSize = textSize
            textSize = oldSize * mCompatScaling
            val w =
                nGetTextAdvances(
                    mNativePaint,
                    text,
                    index,
                    count,
                    index,
                    count,
                    mBidiFlags,
                    null,
                    0,
                )
            textSize = oldSize
            return kotlin.math.ceil(w * mInvCompatScaling).toFloat()
        } finally {
            flags = oldFlag
        }
    }

    open fun measureText(text: String, start: Int, end: Int): Float {
        if (text == null) {
            throw IllegalArgumentException("text cannot be null")
        }
        if ((start or end or (end - start) or (text.length - end)) < 0) {
            throw IndexOutOfBoundsException()
        }

        if (text.length == 0 || start == end) {
            return 0f
        }
        val oldFlag = flags
        flags = flags or (TEXT_RUN_FLAG_LEFT_EDGE or TEXT_RUN_FLAG_RIGHT_EDGE)
        try {
            if (!mHasCompatScaling) {
                return kotlin.math
                    .ceil(
                        nGetTextAdvances(
                            mNativePaint,
                            text,
                            start,
                            end,
                            start,
                            end,
                            mBidiFlags,
                            null,
                            0,
                        )
                    )
                    .toFloat()
            }
            val oldSize = textSize
            textSize = oldSize * mCompatScaling
            val w =
                nGetTextAdvances(mNativePaint, text, start, end, start, end, mBidiFlags, null, 0)
            textSize = oldSize
            return kotlin.math.ceil(w * mInvCompatScaling).toFloat()
        } finally {
            flags = oldFlag
        }
    }

    open fun measureText(text: String): Float {
        if (text == null) {
            throw IllegalArgumentException("text cannot be null")
        }
        return measureText(text, 0, text.length)
    }

    open fun measureText(text: CharSequence, start: Int, end: Int): Float {
        if (text == null) {
            throw IllegalArgumentException("text cannot be null")
        }
        if ((start or end or (end - start) or (text.length - end)) < 0) {
            throw IndexOutOfBoundsException()
        }

        if (text.length == 0 || start == end) {
            return 0f
        }
        if (text is String) {
            return measureText((text as String), start, end)
        }
        if (text is SpannedString || text is SpannableString) {
            return measureText(text.toString(), start, end)
        }
        if (text is GraphicsOperations) {
            return ((text as GraphicsOperations)).measureText(start, end, this)
        }

        val buf = TemporaryBuffer.obtain(end - start)
        TextUtils.getChars(text, start, end, buf, 0)
        val result = measureText(buf, 0, end - start)
        TemporaryBuffer.recycle(buf)
        return result
    }

    open fun breakText(
        text: CharArray,
        index: Int,
        count: Int,
        maxWidth: Float,
        measuredWidth: FloatArray?,
    ): Int {
        if (text == null) {
            throw IllegalArgumentException("text cannot be null")
        }
        if (index < 0 || text.size - index < kotlin.math.abs(count)) {
            throw IndexOutOfBoundsException()
        }

        if (text.size == 0 || count == 0) {
            return 0
        }
        if (!mHasCompatScaling) {
            return nBreakText(mNativePaint, text, index, count, maxWidth, mBidiFlags, measuredWidth)
        }

        val oldSize = textSize
        textSize = oldSize * mCompatScaling
        val res =
            nBreakText(
                mNativePaint,
                text,
                index,
                count,
                maxWidth * mCompatScaling,
                mBidiFlags,
                measuredWidth,
            )
        textSize = oldSize
        if (measuredWidth != null) measuredWidth[0] *= mInvCompatScaling
        return res
    }

    open fun breakText(
        text: CharSequence,
        start: Int,
        end: Int,
        measureForwards: Boolean,
        maxWidth: Float,
        measuredWidth: FloatArray?,
    ): Int {
        if (text == null) {
            throw IllegalArgumentException("text cannot be null")
        }
        if ((start or end or (end - start) or (text.length - end)) < 0) {
            throw IndexOutOfBoundsException()
        }

        if (text.length == 0 || start == end) {
            return 0
        }
        if (start == 0 && text is String && end == text.length) {
            return breakText((text as String), measureForwards, maxWidth, measuredWidth)
        }

        val buf = TemporaryBuffer.obtain(end - start)
        var result: Int

        TextUtils.getChars(text, start, end, buf, 0)

        if (measureForwards) {
            result = breakText(buf, 0, end - start, maxWidth, measuredWidth)
        } else {
            result = breakText(buf, 0, -(end - start), maxWidth, measuredWidth)
        }

        TemporaryBuffer.recycle(buf)
        return result
    }

    open fun breakText(
        text: String,
        measureForwards: Boolean,
        maxWidth: Float,
        measuredWidth: FloatArray?,
    ): Int {
        if (text == null) {
            throw IllegalArgumentException("text cannot be null")
        }

        if (text.length == 0) {
            return 0
        }
        if (!mHasCompatScaling) {
            return nBreakText(
                mNativePaint,
                text,
                measureForwards,
                maxWidth,
                mBidiFlags,
                measuredWidth,
            )
        }

        val oldSize = textSize
        textSize = oldSize * mCompatScaling
        val res =
            nBreakText(
                mNativePaint,
                text,
                measureForwards,
                maxWidth * mCompatScaling,
                mBidiFlags,
                measuredWidth,
            )
        textSize = oldSize
        if (measuredWidth != null) measuredWidth[0] *= mInvCompatScaling
        return res
    }

    open fun getTextWidths(text: CharArray, index: Int, count: Int, widths: FloatArray): Int {
        if (text == null) {
            throw IllegalArgumentException("text cannot be null")
        }
        if ((index or count) < 0 || index + count > text.size || count > widths.size) {
            throw IndexOutOfBoundsException()
        }

        if (text.size == 0 || count == 0) {
            return 0
        }
        val oldFlag = flags
        flags = flags or (TEXT_RUN_FLAG_LEFT_EDGE or TEXT_RUN_FLAG_RIGHT_EDGE)
        try {
            if (!mHasCompatScaling) {
                nGetTextAdvances(
                    mNativePaint,
                    text,
                    index,
                    count,
                    index,
                    count,
                    mBidiFlags,
                    widths,
                    0,
                )
                return count
            }

            val oldSize = textSize
            textSize = oldSize * mCompatScaling
            nGetTextAdvances(mNativePaint, text, index, count, index, count, mBidiFlags, widths, 0)
            textSize = oldSize
            for (i in 0 until count) {
                widths[i] *= mInvCompatScaling
            }
            return count
        } finally {
            flags = oldFlag
        }
    }

    open fun getTextWidths(text: CharSequence, start: Int, end: Int, widths: FloatArray): Int {
        if (text == null) {
            throw IllegalArgumentException("text cannot be null")
        }
        if ((start or end or (end - start) or (text.length - end)) < 0) {
            throw IndexOutOfBoundsException()
        }
        if (end - start > widths.size) {
            throw IndexOutOfBoundsException()
        }

        if (text.length == 0 || start == end) {
            return 0
        }
        if (text is String) {
            return getTextWidths((text as String), start, end, widths)
        }
        if (text is SpannedString || text is SpannableString) {
            return getTextWidths(text.toString(), start, end, widths)
        }
        if (text is GraphicsOperations) {
            return ((text as GraphicsOperations)).getTextWidths(start, end, widths, this)
        }

        val buf = TemporaryBuffer.obtain(end - start)
        TextUtils.getChars(text, start, end, buf, 0)
        val result = getTextWidths(buf, 0, end - start, widths)
        TemporaryBuffer.recycle(buf)
        return result
    }

    open fun getTextWidths(text: String, start: Int, end: Int, widths: FloatArray): Int {
        if (text == null) {
            throw IllegalArgumentException("text cannot be null")
        }
        if ((start or end or (end - start) or (text.length - end)) < 0) {
            throw IndexOutOfBoundsException()
        }
        if (end - start > widths.size) {
            throw IndexOutOfBoundsException()
        }

        if (text.length == 0 || start == end) {
            return 0
        }
        val oldFlag = flags
        flags = flags or (TEXT_RUN_FLAG_LEFT_EDGE or TEXT_RUN_FLAG_RIGHT_EDGE)
        try {
            if (!mHasCompatScaling) {
                nGetTextAdvances(mNativePaint, text, start, end, start, end, mBidiFlags, widths, 0)
                return end - start
            }

            val oldSize = textSize
            textSize = oldSize * mCompatScaling
            nGetTextAdvances(mNativePaint, text, start, end, start, end, mBidiFlags, widths, 0)
            textSize = oldSize
            for (i in 0 until end - start) {
                widths[i] *= mInvCompatScaling
            }
            return end - start
        } finally {
            flags = oldFlag
        }
    }

    open fun getTextWidths(text: String, widths: FloatArray): Int =
        getTextWidths(text, 0, text.length, widths)

    open fun getTextRunAdvances(
        chars: CharArray,
        index: Int,
        count: Int,
        contextIndex: Int,
        contextCount: Int,
        isRtl: Boolean,
        advances: FloatArray?,
        advancesIndex: Int,
    ): Float {
        if (chars == null) {
            throw IllegalArgumentException("text cannot be null")
        }
        if (
            (index or
                count or
                contextIndex or
                contextCount or
                advancesIndex or
                (index - contextIndex) or
                (contextCount - count) or
                ((contextIndex + contextCount) - (index + count)) or
                (chars.size - (contextIndex + contextCount)) or
                ((if (advances == null) 0 else (advances.size - (advancesIndex + count))))) < 0
        ) {
            throw IndexOutOfBoundsException()
        }

        if (chars.size == 0 || count == 0) {
            return 0f
        }
        if (!mHasCompatScaling) {
            return nGetTextAdvances(
                mNativePaint,
                chars,
                index,
                count,
                contextIndex,
                contextCount,
                (if (isRtl) BIDI_FORCE_RTL else BIDI_FORCE_LTR),
                advances,
                advancesIndex,
            )
        }

        val oldSize = textSize
        textSize = oldSize * mCompatScaling
        val res =
            nGetTextAdvances(
                mNativePaint,
                chars,
                index,
                count,
                contextIndex,
                contextCount,
                (if (isRtl) BIDI_FORCE_RTL else BIDI_FORCE_LTR),
                advances,
                advancesIndex,
            )
        textSize = oldSize

        if (advances != null) {
            for (i in advancesIndex until advancesIndex + count) {
                advances[i] *= mInvCompatScaling
            }
        }
        return res * mInvCompatScaling // assume errors are not significant
    }

    open fun getTextRunCursor(
        text: CharArray,
        contextStart: Int,
        contextLength: Int,
        isRtl: Boolean,
        offset: Int,
        cursorOpt: Int,
    ): Int {
        val contextEnd = contextStart + contextLength
        if (
            ((contextStart or
                contextEnd or
                offset or
                (contextEnd - contextStart) or
                (offset - contextStart) or
                (contextEnd - offset) or
                (text.size - contextEnd) or
                cursorOpt) < 0) || cursorOpt > CURSOR_OPT_MAX_VALUE
        ) {
            throw IndexOutOfBoundsException()
        }

        return nGetTextRunCursor(
            mNativePaint,
            text,
            contextStart,
            contextLength,
            (if (isRtl) DIRECTION_RTL else DIRECTION_LTR),
            offset,
            cursorOpt,
        )
    }

    open fun getTextRunCursor(
        text: CharSequence,
        contextStart: Int,
        contextEnd: Int,
        isRtl: Boolean,
        offset: Int,
        cursorOpt: Int,
    ): Int {

        if (text is String || text is SpannedString || text is SpannableString) {
            return getTextRunCursor(
                text.toString(),
                contextStart,
                contextEnd,
                isRtl,
                offset,
                cursorOpt,
            )
        }
        if (text is GraphicsOperations) {
            return ((text as GraphicsOperations)).getTextRunCursor(
                contextStart,
                contextEnd,
                isRtl,
                offset,
                cursorOpt,
                this,
            )
        }

        val contextLen = contextEnd - contextStart
        val buf = TemporaryBuffer.obtain(contextLen)
        TextUtils.getChars(text, contextStart, contextEnd, buf, 0)
        val relPos = getTextRunCursor(buf, 0, contextLen, isRtl, offset - contextStart, cursorOpt)
        TemporaryBuffer.recycle(buf)
        return (if ((relPos == -1)) -1 else relPos + contextStart)
    }

    open fun getTextRunCursor(
        text: String,
        contextStart: Int,
        contextEnd: Int,
        isRtl: Boolean,
        offset: Int,
        cursorOpt: Int,
    ): Int {
        if (
            ((contextStart or
                contextEnd or
                offset or
                (contextEnd - contextStart) or
                (offset - contextStart) or
                (contextEnd - offset) or
                (text.length - contextEnd) or
                cursorOpt) < 0) || cursorOpt > CURSOR_OPT_MAX_VALUE
        ) {
            throw IndexOutOfBoundsException()
        }

        return nGetTextRunCursor(
            mNativePaint,
            text,
            contextStart,
            contextEnd,
            (if (isRtl) DIRECTION_RTL else DIRECTION_LTR),
            offset,
            cursorOpt,
        )
    }

    open fun getTextPath(text: CharArray, index: Int, count: Int, x: Float, y: Float, path: Path) {
        if ((index or count) < 0 || index + count > text.size) {
            throw IndexOutOfBoundsException()
        }
        nGetTextPath(mNativePaint, mBidiFlags, text, index, count, x, y, path.mutateNI())
    }

    open fun getTextPath(text: String, start: Int, end: Int, x: Float, y: Float, path: Path) {
        if ((start or end or (end - start) or (text.length - end)) < 0) {
            throw IndexOutOfBoundsException()
        }
        nGetTextPath(mNativePaint, mBidiFlags, text, start, end, x, y, path.mutateNI())
    }

    open fun getTextBounds(text: String, start: Int, end: Int, bounds: Rect) {
        if ((start or end or (end - start) or (text.length - end)) < 0) {
            throw IndexOutOfBoundsException()
        }
        if (bounds == null) {
            throw NullPointerException("need bounds Rect")
        }
        nGetStringBounds(mNativePaint, text, start, end, mBidiFlags, bounds)
    }

    open fun getTextBounds(text: CharSequence, start: Int, end: Int, bounds: Rect) {
        if ((start or end or (end - start) or (text.length - end)) < 0) {
            throw IndexOutOfBoundsException()
        }
        if (bounds == null) {
            throw NullPointerException("need bounds Rect")
        }
        val buf = TemporaryBuffer.obtain(end - start)
        TextUtils.getChars(text, start, end, buf, 0)
        getTextBounds(buf, 0, end - start, bounds)
        TemporaryBuffer.recycle(buf)
    }

    open fun getTextBounds(text: CharArray, index: Int, count: Int, bounds: Rect) {
        if ((index or count) < 0 || index + count > text.size) {
            throw IndexOutOfBoundsException()
        }
        if (bounds == null) {
            throw NullPointerException("need bounds Rect")
        }
        nGetCharArrayBounds(mNativePaint, text, index, count, mBidiFlags, bounds)
    }

    open fun hasGlyph(string: String): Boolean = nHasGlyph(mNativePaint, mBidiFlags, string)

    open fun getRunAdvance(
        text: CharArray,
        start: Int,
        end: Int,
        contextStart: Int,
        contextEnd: Int,
        isRtl: Boolean,
        offset: Int,
    ): Float {
        if (text == null) {
            throw IllegalArgumentException("text cannot be null")
        }
        if (
            (contextStart or
                start or
                offset or
                end or
                contextEnd or
                start - contextStart or
                offset - start or
                end - offset or
                contextEnd - end or
                text.size - contextEnd) < 0
        ) {
            throw IndexOutOfBoundsException()
        }
        if (end == start) {
            return 0.0f
        }
        // TODO: take mCompatScaling into account (or eliminate compat scaling)?
        return nGetRunAdvance(
            mNativePaint,
            text,
            start,
            end,
            contextStart,
            contextEnd,
            isRtl,
            offset,
        )
    }

    open fun getRunAdvance(
        text: CharSequence,
        start: Int,
        end: Int,
        contextStart: Int,
        contextEnd: Int,
        isRtl: Boolean,
        offset: Int,
    ): Float {
        if (text == null) {
            throw IllegalArgumentException("text cannot be null")
        }
        if (
            (contextStart or
                start or
                offset or
                end or
                contextEnd or
                start - contextStart or
                offset - start or
                end - offset or
                contextEnd - end or
                text.length - contextEnd) < 0
        ) {
            throw IndexOutOfBoundsException()
        }
        if (end == start) {
            return 0.0f
        }
        // TODO performance: specialized alternatives to avoid buffer copy, if win is significant
        val buf = TemporaryBuffer.obtain(contextEnd - contextStart)
        TextUtils.getChars(text, contextStart, contextEnd, buf, 0)
        val result =
            getRunAdvance(
                buf,
                start - contextStart,
                end - contextStart,
                0,
                contextEnd - contextStart,
                isRtl,
                offset - contextStart,
            )
        TemporaryBuffer.recycle(buf)
        return result
    }

    open fun getRunCharacterAdvance(
        text: CharArray,
        start: Int,
        end: Int,
        contextStart: Int,
        contextEnd: Int,
        isRtl: Boolean,
        offset: Int,
        advances: FloatArray?,
        advancesIndex: Int,
    ): Float {
        return getRunCharacterAdvance(
            text,
            start,
            end,
            contextStart,
            contextEnd,
            isRtl,
            offset,
            advances,
            advancesIndex,
            null,
            null,
        )
    }

    open fun getRunCharacterAdvance(
        text: CharArray,
        start: Int,
        end: Int,
        contextStart: Int,
        contextEnd: Int,
        isRtl: Boolean,
        offset: Int,
        advances: FloatArray?,
        advancesIndex: Int,
        drawBounds: RectF?,
        runInfo: RunInfo?,
    ): Float {
        if (text == null) {
            throw IllegalArgumentException("text cannot be null")
        }
        if (contextStart < 0 || contextEnd > text.size) {
            throw IndexOutOfBoundsException(
                "Invalid Context Range: " +
                    contextStart +
                    ", " +
                    contextEnd +
                    " must be in 0, " +
                    text.size
            )
        }

        if (start < contextStart || contextEnd < end) {
            throw IndexOutOfBoundsException(
                "Invalid start/end range: " +
                    start +
                    ", " +
                    end +
                    " must be in " +
                    contextStart +
                    ", " +
                    contextEnd
            )
        }

        if (offset < start || end < offset) {
            throw IndexOutOfBoundsException(
                "Invalid offset position: " + offset + " must be in " + start + ", " + end
            )
        }

        if (advances != null && advances.size < advancesIndex - start + end) {
            throw IndexOutOfBoundsException(
                "Given array doesn't have enough space to receive " +
                    "the result, advances.length: " +
                    advances.size +
                    " advanceIndex: " +
                    advancesIndex +
                    " needed space: " +
                    (offset - start)
            )
        }

        if (end == start) {
            if (runInfo != null) {
                runInfo.clusterCount = 0
            }
            return 0.0f
        }

        return nGetRunCharacterAdvance(
            mNativePaint,
            text,
            start,
            end,
            contextStart,
            contextEnd,
            isRtl,
            offset,
            advances,
            advancesIndex,
            drawBounds,
            runInfo,
        )
    }

    open fun getRunCharacterAdvance(
        text: CharSequence,
        start: Int,
        end: Int,
        contextStart: Int,
        contextEnd: Int,
        isRtl: Boolean,
        offset: Int,
        advances: FloatArray?,
        advancesIndex: Int,
    ): Float {
        return getRunCharacterAdvance(
            text,
            start,
            end,
            contextStart,
            contextEnd,
            isRtl,
            offset,
            advances,
            advancesIndex,
            null,
            null,
        )
    }

    open fun getRunCharacterAdvance(
        text: CharSequence,
        start: Int,
        end: Int,
        contextStart: Int,
        contextEnd: Int,
        isRtl: Boolean,
        offset: Int,
        advances: FloatArray?,
        advancesIndex: Int,
        drawBounds: RectF?,
        runInfo: RunInfo?,
    ): Float {
        if (text == null) {
            throw IllegalArgumentException("text cannot be null")
        }
        if (contextStart < 0 || contextEnd > text.length) {
            throw IndexOutOfBoundsException(
                "Invalid Context Range: " +
                    contextStart +
                    ", " +
                    contextEnd +
                    " must be in 0, " +
                    text.length
            )
        }

        if (start < contextStart || contextEnd < end) {
            throw IndexOutOfBoundsException(
                "Invalid start/end range: " +
                    start +
                    ", " +
                    end +
                    " must be in " +
                    contextStart +
                    ", " +
                    contextEnd
            )
        }

        if (offset < start || end < offset) {
            throw IndexOutOfBoundsException(
                "Invalid offset position: " + offset + " must be in " + start + ", " + end
            )
        }

        if (advances != null && advances.size < advancesIndex - start + end) {
            throw IndexOutOfBoundsException(
                "Given array doesn't have enough space to receive " +
                    "the result, advances.length: " +
                    advances.size +
                    " advanceIndex: " +
                    advancesIndex +
                    " needed space: " +
                    (offset - start)
            )
        }

        if (end == start) {
            return 0.0f
        }

        val buf = TemporaryBuffer.obtain(contextEnd - contextStart)
        TextUtils.getChars(text, contextStart, contextEnd, buf, 0)
        val result =
            getRunCharacterAdvance(
                buf,
                start - contextStart,
                end - contextStart,
                0,
                contextEnd - contextStart,
                isRtl,
                offset - contextStart,
                advances,
                advancesIndex,
                drawBounds,
                runInfo,
            )
        TemporaryBuffer.recycle(buf)
        return result
    }

    open fun getOffsetForAdvance(
        text: CharArray,
        start: Int,
        end: Int,
        contextStart: Int,
        contextEnd: Int,
        isRtl: Boolean,
        advance: Float,
    ): Int {
        if (text == null) {
            throw IllegalArgumentException("text cannot be null")
        }
        if (
            (contextStart or
                start or
                end or
                contextEnd or
                start - contextStart or
                end - start or
                contextEnd - end or
                text.size - contextEnd) < 0
        ) {
            throw IndexOutOfBoundsException()
        }
        // TODO: take mCompatScaling into account (or eliminate compat scaling)?
        return nGetOffsetForAdvance(
            mNativePaint,
            text,
            start,
            end,
            contextStart,
            contextEnd,
            isRtl,
            advance,
        )
    }

    open fun getOffsetForAdvance(
        text: CharSequence,
        start: Int,
        end: Int,
        contextStart: Int,
        contextEnd: Int,
        isRtl: Boolean,
        advance: Float,
    ): Int {
        if (text == null) {
            throw IllegalArgumentException("text cannot be null")
        }
        if (
            (contextStart or
                start or
                end or
                contextEnd or
                start - contextStart or
                end - start or
                contextEnd - end or
                text.length - contextEnd) < 0
        ) {
            throw IndexOutOfBoundsException()
        }
        // TODO performance: specialized alternatives to avoid buffer copy, if win is significant
        val buf = TemporaryBuffer.obtain(contextEnd - contextStart)
        TextUtils.getChars(text, contextStart, contextEnd, buf, 0)
        val result =
            getOffsetForAdvance(
                buf,
                start - contextStart,
                end - contextStart,
                0,
                contextEnd - contextStart,
                isRtl,
                advance,
            ) + contextStart
        TemporaryBuffer.recycle(buf)
        return result
    }

    open fun equalsForTextMeasurement(other: Paint): Boolean =
        nEqualsForTextMeasurement(mNativePaint, other.mNativePaint)

    private fun nGetTextRunCursor(
        paintPtr: Long,
        text: CharArray,
        contextStart: Int,
        contextLength: Int,
        dir: Int,
        offset: Int,
        cursorOpt: Int,
    ): Int =
        PaintNatives.nGetTextRunCursor(
            paintPtr,
            text,
            contextStart,
            contextLength,
            dir,
            offset,
            cursorOpt,
        )

    private fun nGetTextRunCursor(
        paintPtr: Long,
        text: String,
        contextStart: Int,
        contextEnd: Int,
        dir: Int,
        offset: Int,
        cursorOpt: Int,
    ): Int =
        PaintNatives.nGetTextRunCursor(
            paintPtr,
            text,
            contextStart,
            contextEnd,
            dir,
            offset,
            cursorOpt,
        )

    companion object {
        private fun nGetNativeFinalizer(): Long = PaintNatives.nGetNativeFinalizer()

        private fun nInit(): Long = PaintNatives.nInit()

        private fun nInitWithPaint(paint: Long): Long = PaintNatives.nInitWithPaint(paint)

        private fun nBreakText(
            nObject: Long,
            text: CharArray,
            index: Int,
            count: Int,
            maxWidth: Float,
            bidiFlags: Int,
            measuredWidth: FloatArray?,
        ): Int =
            PaintNatives.nBreakText(nObject, text, index, count, maxWidth, bidiFlags, measuredWidth)

        private fun nBreakText(
            nObject: Long,
            text: String,
            measureForwards: Boolean,
            maxWidth: Float,
            bidiFlags: Int,
            measuredWidth: FloatArray?,
        ): Int =
            PaintNatives.nBreakText(
                nObject,
                text,
                measureForwards,
                maxWidth,
                bidiFlags,
                measuredWidth,
            )

        private fun nGetTextAdvances(
            paintPtr: Long,
            text: CharArray,
            index: Int,
            count: Int,
            contextIndex: Int,
            contextCount: Int,
            bidiFlags: Int,
            advances: FloatArray?,
            advancesIndex: Int,
        ): Float =
            PaintNatives.nGetTextAdvances(
                paintPtr,
                text,
                index,
                count,
                contextIndex,
                contextCount,
                bidiFlags,
                advances,
                advancesIndex,
            )

        private fun nGetTextAdvances(
            paintPtr: Long,
            text: String,
            start: Int,
            end: Int,
            contextStart: Int,
            contextEnd: Int,
            bidiFlags: Int,
            advances: FloatArray?,
            advancesIndex: Int,
        ): Float =
            PaintNatives.nGetTextAdvances(
                paintPtr,
                text,
                start,
                end,
                contextStart,
                contextEnd,
                bidiFlags,
                advances,
                advancesIndex,
            )

        private fun nGetTextPath(
            paintPtr: Long,
            bidiFlags: Int,
            text: CharArray,
            index: Int,
            count: Int,
            x: Float,
            y: Float,
            path: Long,
        ) = PaintNatives.nGetTextPath(paintPtr, bidiFlags, text, index, count, x, y, path)

        private fun nGetTextPath(
            paintPtr: Long,
            bidiFlags: Int,
            text: String,
            start: Int,
            end: Int,
            x: Float,
            y: Float,
            path: Long,
        ) = PaintNatives.nGetTextPath(paintPtr, bidiFlags, text, start, end, x, y, path)

        private fun nGetStringBounds(
            nativePaint: Long,
            text: String,
            start: Int,
            end: Int,
            bidiFlags: Int,
            bounds: Rect,
        ) = PaintNatives.nGetStringBounds(nativePaint, text, start, end, bidiFlags, bounds)

        private fun nGetCharArrayBounds(
            nativePaint: Long,
            text: CharArray,
            index: Int,
            count: Int,
            bidiFlags: Int,
            bounds: Rect,
        ) = PaintNatives.nGetCharArrayBounds(nativePaint, text, index, count, bidiFlags, bounds)

        private fun nHasGlyph(paintPtr: Long, bidiFlags: Int, string: String): Boolean =
            PaintNatives.nHasGlyph(paintPtr, bidiFlags, string)

        private fun nGetRunAdvance(
            paintPtr: Long,
            text: CharArray,
            start: Int,
            end: Int,
            contextStart: Int,
            contextEnd: Int,
            isRtl: Boolean,
            offset: Int,
        ): Float =
            PaintNatives.nGetRunAdvance(
                paintPtr,
                text,
                start,
                end,
                contextStart,
                contextEnd,
                isRtl,
                offset,
            )

        private fun nGetRunCharacterAdvance(
            paintPtr: Long,
            text: CharArray,
            start: Int,
            end: Int,
            contextStart: Int,
            contextEnd: Int,
            isRtl: Boolean,
            offset: Int,
            advances: FloatArray?,
            advancesIndex: Int,
            drawingBounds: RectF?,
            runInfo: RunInfo?,
        ): Float =
            PaintNatives.nGetRunCharacterAdvance(
                paintPtr,
                text,
                start,
                end,
                contextStart,
                contextEnd,
                isRtl,
                offset,
                advances,
                advancesIndex,
                drawingBounds,
                runInfo,
            )

        private fun nGetOffsetForAdvance(
            paintPtr: Long,
            text: CharArray,
            start: Int,
            end: Int,
            contextStart: Int,
            contextEnd: Int,
            isRtl: Boolean,
            advance: Float,
        ): Int =
            PaintNatives.nGetOffsetForAdvance(
                paintPtr,
                text,
                start,
                end,
                contextStart,
                contextEnd,
                isRtl,
                advance,
            )

        private fun nGetFontMetricsIntForText(
            paintPtr: Long,
            text: CharArray,
            start: Int,
            count: Int,
            ctxStart: Int,
            ctxCount: Int,
            isRtl: Boolean,
            outMetrics: FontMetricsInt,
        ) =
            PaintNatives.nGetFontMetricsIntForText(
                paintPtr,
                text,
                start,
                count,
                ctxStart,
                ctxCount,
                isRtl,
                outMetrics,
            )

        private fun nGetFontMetricsIntForText(
            paintPtr: Long,
            text: String,
            start: Int,
            count: Int,
            ctxStart: Int,
            ctxCount: Int,
            isRtl: Boolean,
            outMetrics: FontMetricsInt,
        ) =
            PaintNatives.nGetFontMetricsIntForText(
                paintPtr,
                text,
                start,
                count,
                ctxStart,
                ctxCount,
                isRtl,
                outMetrics,
            )

        private fun nSetTextLocales(paintPtr: Long, locales: String): Int =
            PaintNatives.nSetTextLocales(paintPtr, locales)

        private fun nSetFontFeatureSettings(paintPtr: Long, settings: String?) =
            PaintNatives.nSetFontFeatureSettings(paintPtr, settings)

        private fun nGetFontMetrics(
            paintPtr: Long,
            metrics: FontMetrics?,
            useLocale: Boolean,
        ): Float = PaintNatives.nGetFontMetrics(paintPtr, metrics, useLocale)

        private fun nGetFontMetricsInt(
            paintPtr: Long,
            fmi: FontMetricsInt?,
            useLocale: Boolean,
        ): Int = PaintNatives.nGetFontMetricsInt(paintPtr, fmi, useLocale)

        private fun nReset(paintPtr: Long) = PaintNatives.nReset(paintPtr)

        private fun nSet(paintPtrDest: Long, paintPtrSrc: Long) =
            PaintNatives.nSet(paintPtrDest, paintPtrSrc)

        private fun nGetStyle(paintPtr: Long): Int = PaintNatives.nGetStyle(paintPtr)

        private fun nSetStyle(paintPtr: Long, style: Int) = PaintNatives.nSetStyle(paintPtr, style)

        private fun nGetStrokeCap(paintPtr: Long): Int = PaintNatives.nGetStrokeCap(paintPtr)

        private fun nSetStrokeCap(paintPtr: Long, cap: Int) =
            PaintNatives.nSetStrokeCap(paintPtr, cap)

        private fun nGetStrokeJoin(paintPtr: Long): Int = PaintNatives.nGetStrokeJoin(paintPtr)

        private fun nSetStrokeJoin(paintPtr: Long, join: Int) =
            PaintNatives.nSetStrokeJoin(paintPtr, join)

        private fun nGetFillPath(paintPtr: Long, src: Long, dst: Long): Boolean =
            PaintNatives.nGetFillPath(paintPtr, src, dst)

        private fun nSetShader(paintPtr: Long, shader: Long): Long =
            PaintNatives.nSetShader(paintPtr, shader)

        private fun nSetColorFilter(paintPtr: Long, filter: Long): Long =
            PaintNatives.nSetColorFilter(paintPtr, filter)

        private fun nSetXfermode(paintPtr: Long, xfermode: Int) =
            PaintNatives.nSetXfermode(paintPtr, xfermode)

        private fun nSetXfermode(paintPtr: Long, xfermodePtr: Long) =
            PaintNatives.nSetXfermode(paintPtr, xfermodePtr)

        private fun nSetPathEffect(paintPtr: Long, effect: Long): Long =
            PaintNatives.nSetPathEffect(paintPtr, effect)

        private fun nSetMaskFilter(paintPtr: Long, maskfilter: Long): Long =
            PaintNatives.nSetMaskFilter(paintPtr, maskfilter)

        private fun nSetTypeface(paintPtr: Long, typeface: Long) =
            PaintNatives.nSetTypeface(paintPtr, typeface)

        private fun nGetTextAlign(paintPtr: Long): Int = PaintNatives.nGetTextAlign(paintPtr)

        private fun nSetTextAlign(paintPtr: Long, align: Int) =
            PaintNatives.nSetTextAlign(paintPtr, align)

        private fun nSetTextLocalesByMinikinLocaleListId(
            paintPtr: Long,
            mMinikinLocaleListId: Int,
        ) = PaintNatives.nSetTextLocalesByMinikinLocaleListId(paintPtr, mMinikinLocaleListId)

        private fun nSetShadowLayer(
            paintPtr: Long,
            radius: Float,
            dx: Float,
            dy: Float,
            colorSpaceHandle: Long,
            shadowColor: Long,
        ) = PaintNatives.nSetShadowLayer(paintPtr, radius, dx, dy, colorSpaceHandle, shadowColor)

        private fun nHasShadowLayer(paintPtr: Long): Boolean =
            PaintNatives.nHasShadowLayer(paintPtr)

        private fun nGetLetterSpacing(paintPtr: Long): Float =
            PaintNatives.nGetLetterSpacing(paintPtr)

        private fun nSetLetterSpacing(paintPtr: Long, letterSpacing: Float) =
            PaintNatives.nSetLetterSpacing(paintPtr, letterSpacing)

        private fun nGetWordSpacing(paintPtr: Long): Float = PaintNatives.nGetWordSpacing(paintPtr)

        private fun nSetWordSpacing(paintPtr: Long, wordSpacing: Float) =
            PaintNatives.nSetWordSpacing(paintPtr, wordSpacing)

        private fun nGetStartHyphenEdit(paintPtr: Long): Int =
            PaintNatives.nGetStartHyphenEdit(paintPtr)

        private fun nGetEndHyphenEdit(paintPtr: Long): Int =
            PaintNatives.nGetEndHyphenEdit(paintPtr)

        private fun nSetStartHyphenEdit(paintPtr: Long, hyphen: Int) =
            PaintNatives.nSetStartHyphenEdit(paintPtr, hyphen)

        private fun nSetEndHyphenEdit(paintPtr: Long, hyphen: Int) =
            PaintNatives.nSetEndHyphenEdit(paintPtr, hyphen)

        private fun nSetStrokeMiter(paintPtr: Long, miter: Float) =
            PaintNatives.nSetStrokeMiter(paintPtr, miter)

        private fun nGetStrokeMiter(paintPtr: Long): Float = PaintNatives.nGetStrokeMiter(paintPtr)

        private fun nSetStrokeWidth(paintPtr: Long, width: Float) =
            PaintNatives.nSetStrokeWidth(paintPtr, width)

        private fun nGetStrokeWidth(paintPtr: Long): Float = PaintNatives.nGetStrokeWidth(paintPtr)

        private fun nSetAlpha(paintPtr: Long, a: Int) = PaintNatives.nSetAlpha(paintPtr, a)

        private fun nSetDither(paintPtr: Long, dither: Boolean) =
            PaintNatives.nSetDither(paintPtr, dither)

        private fun nGetFlags(paintPtr: Long): Int = PaintNatives.nGetFlags(paintPtr)

        private fun nSetFlags(paintPtr: Long, flags: Int) = PaintNatives.nSetFlags(paintPtr, flags)

        private fun nGetHinting(paintPtr: Long): Int = PaintNatives.nGetHinting(paintPtr)

        private fun nSetHinting(paintPtr: Long, mode: Int) =
            PaintNatives.nSetHinting(paintPtr, mode)

        private fun nSetAntiAlias(paintPtr: Long, aa: Boolean) =
            PaintNatives.nSetAntiAlias(paintPtr, aa)

        private fun nSetLinearText(paintPtr: Long, linearText: Boolean) =
            PaintNatives.nSetLinearText(paintPtr, linearText)

        private fun nSetSubpixelText(paintPtr: Long, subpixelText: Boolean) =
            PaintNatives.nSetSubpixelText(paintPtr, subpixelText)

        private fun nSetUnderlineText(paintPtr: Long, underlineText: Boolean) =
            PaintNatives.nSetUnderlineText(paintPtr, underlineText)

        private fun nSetFakeBoldText(paintPtr: Long, fakeBoldText: Boolean) =
            PaintNatives.nSetFakeBoldText(paintPtr, fakeBoldText)

        private fun nSetFilterBitmap(paintPtr: Long, filter: Boolean) =
            PaintNatives.nSetFilterBitmap(paintPtr, filter)

        private fun nSetColor(paintPtr: Long, colorSpaceHandle: Long, color: Long) =
            PaintNatives.nSetColor(paintPtr, colorSpaceHandle, color)

        private fun nSetColor(paintPtr: Long, color: Int) = PaintNatives.nSetColor(paintPtr, color)

        private fun nSetStrikeThruText(paintPtr: Long, strikeThruText: Boolean) =
            PaintNatives.nSetStrikeThruText(paintPtr, strikeThruText)

        private fun nGetElegantTextHeight(paintPtr: Long): Int =
            PaintNatives.nGetElegantTextHeight(paintPtr)

        private fun nSetElegantTextHeight(paintPtr: Long, elegant: Int) =
            PaintNatives.nSetElegantTextHeight(paintPtr, elegant)

        private fun nGetTextSize(paintPtr: Long): Float = PaintNatives.nGetTextSize(paintPtr)

        private fun nGetTextScaleX(paintPtr: Long): Float = PaintNatives.nGetTextScaleX(paintPtr)

        private fun nSetTextScaleX(paintPtr: Long, scaleX: Float) =
            PaintNatives.nSetTextScaleX(paintPtr, scaleX)

        private fun nGetTextSkewX(paintPtr: Long): Float = PaintNatives.nGetTextSkewX(paintPtr)

        private fun nSetTextSkewX(paintPtr: Long, skewX: Float) =
            PaintNatives.nSetTextSkewX(paintPtr, skewX)

        private fun nAscent(paintPtr: Long): Float = PaintNatives.nAscent(paintPtr)

        private fun nDescent(paintPtr: Long): Float = PaintNatives.nDescent(paintPtr)

        private fun nGetUnderlinePosition(paintPtr: Long): Float =
            PaintNatives.nGetUnderlinePosition(paintPtr)

        private fun nGetUnderlineThickness(paintPtr: Long): Float =
            PaintNatives.nGetUnderlineThickness(paintPtr)

        private fun nGetStrikeThruPosition(paintPtr: Long): Float =
            PaintNatives.nGetStrikeThruPosition(paintPtr)

        private fun nGetStrikeThruThickness(paintPtr: Long): Float =
            PaintNatives.nGetStrikeThruThickness(paintPtr)

        private fun nSetTextSize(paintPtr: Long, textSize: Float) =
            PaintNatives.nSetTextSize(paintPtr, textSize)

        private fun nEqualsForTextMeasurement(leftPaintPtr: Long, rightPaintPtr: Long): Boolean =
            PaintNatives.nEqualsForTextMeasurement(leftPaintPtr, rightPaintPtr)

        private fun nCreateFontVariationBuilder(size: Int): Long =
            PaintNatives.nCreateFontVariationBuilder(size)

        private fun nAddFontVariationToBuilder(builderPtr: Long, tag: Int, value: Float) =
            PaintNatives.nAddFontVariationToBuilder(builderPtr, tag, value)

        private fun nSetFontVariationOverride(paintPtr: Long, builderPtr: Long) =
            PaintNatives.nSetFontVariationOverride(paintPtr, builderPtr)

        private fun nGetRunCharacterAdvance(
            paintPtr: Long,
            text: CharArray,
            start: Int,
            end: Int,
            contextStart: Int,
            contextEnd: Int,
            isRtl: Boolean,
            offset: Int,
            advances: FloatArray?,
            advancesIndex: Int,
            drawingBounds: RectF?,
        ): Float =
            PaintNatives.nGetRunCharacterAdvance(
                paintPtr,
                text,
                start,
                end,
                contextStart,
                contextEnd,
                isRtl,
                offset,
                advances,
                advancesIndex,
                drawingBounds,
            )

        private fun androidRound(value: Float): Int =
            kotlin.math.floor(value.toDouble() + 0.5).toInt()

        private const val TAG: String = "Paint"

        // Not ported: the locale cache is accessed on the browser thread.
        private val sMinikinLocaleListIdCache: HashMap<String, Int> = HashMap()

        const val ANTI_ALIAS_FLAG: Int = 1

        const val FILTER_BITMAP_FLAG: Int = 2

        const val DITHER_FLAG: Int = 4

        const val UNDERLINE_TEXT_FLAG: Int = 8

        const val STRIKE_THRU_TEXT_FLAG: Int = 16

        const val FAKE_BOLD_TEXT_FLAG: Int = 32

        const val LINEAR_TEXT_FLAG: Int = 64

        const val SUBPIXEL_TEXT_FLAG: Int = 128

        const val DEV_KERN_TEXT_FLAG: Int = 256

        const val LCD_RENDER_TEXT_FLAG: Int = 512

        const val EMBEDDED_BITMAP_TEXT_FLAG: Int = 1024

        const val AUTO_HINTING_TEXT_FLAG: Int = 2048

        const val VERTICAL_TEXT_FLAG: Int = 4096

        const val TEXT_RUN_FLAG_LEFT_EDGE: Int = 8192

        const val TEXT_RUN_FLAG_RIGHT_EDGE: Int = 16384

        const val HIDDEN_DEFAULT_PAINT_FLAGS: Int =
            DEV_KERN_TEXT_FLAG or EMBEDDED_BITMAP_TEXT_FLAG or FILTER_BITMAP_FLAG

        const val HINTING_OFF: Int = 0

        const val HINTING_ON: Int = 1

        const val BIDI_LTR: Int = 0

        const val BIDI_RTL: Int = 1

        const val BIDI_DEFAULT_LTR: Int = 2

        const val BIDI_DEFAULT_RTL: Int = 3

        const val BIDI_FORCE_LTR: Int = 4

        const val BIDI_FORCE_RTL: Int = 5

        private const val BIDI_MAX_FLAG_VALUE: Int = BIDI_FORCE_RTL

        private const val BIDI_FLAG_MASK: Int = 7

        const val DIRECTION_LTR: Int = 0

        const val DIRECTION_RTL: Int = 1

        const val CURSOR_AFTER: Int = 0

        const val CURSOR_AT_OR_AFTER: Int = 1

        const val CURSOR_BEFORE: Int = 2

        const val CURSOR_AT_OR_BEFORE: Int = 3

        const val CURSOR_AT: Int = 4

        private const val CURSOR_OPT_MAX_VALUE: Int = CURSOR_AT

        const val START_HYPHEN_EDIT_NO_EDIT: Int = 0

        const val START_HYPHEN_EDIT_INSERT_HYPHEN: Int = 1

        const val START_HYPHEN_EDIT_INSERT_ZWJ: Int = 2

        const val END_HYPHEN_EDIT_NO_EDIT: Int = 0

        const val END_HYPHEN_EDIT_REPLACE_WITH_HYPHEN: Int = 1

        const val END_HYPHEN_EDIT_INSERT_HYPHEN: Int = 2

        const val END_HYPHEN_EDIT_INSERT_ARMENIAN_HYPHEN: Int = 3

        const val END_HYPHEN_EDIT_INSERT_MAQAF: Int = 4

        const val END_HYPHEN_EDIT_INSERT_UCAS_HYPHEN: Int = 5

        const val END_HYPHEN_EDIT_INSERT_ZWJ_AND_HYPHEN: Int = 6

        private const val ELEGANT_TEXT_HEIGHT_UNSET: Int = -1

        private const val ELEGANT_TEXT_HEIGHT_ENABLED: Int = 0

        private const val ELEGANT_TEXT_HEIGHT_DISABLED: Int = 1

        const val DEPRECATE_UI_FONT: Long = 279646685L

        const val DEPRECATE_UI_FONT_ENFORCE: Long = 349519475L
    }
}
