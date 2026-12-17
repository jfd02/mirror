// Translated from frameworks/base/core/java/android/text/style/TextAppearanceSpan.java
// (android-17.0.0_r2).
// Modified for Mirror’s WebAssembly runtime.
// Copyright (C) 2008 The Android Open Source Project
// SPDX-License-Identifier: Apache-2.0
package android.text.style

import android.content.Context
import android.graphics.Typeface
import android.graphics.fonts.FontStyle
import android.os.LocaleList
import android.text.TextPaint

open class TextAppearanceSpan
private constructor(
    private val mFamilyName: String?,
    private val mStyle: Int,
    private val mTextSize: Int,
    private val mTypeface: Typeface?,
    private val mTextFontWeight: Int,
    private val mTextLocales: LocaleList?,
    private val mShadowRadius: Float,
    private val mShadowDx: Float,
    private val mShadowDy: Float,
    private val mShadowColor: Int,
    private val mHasElegantTextHeight: Boolean,
    private val mElegantTextHeight: Boolean,
    private val mHasLetterSpacing: Boolean,
    private val mLetterSpacing: Float,
    private val mFontFeatureSettings: String?,
    private val mFontVariationSettings: String?,
) : MetricAffectingSpan() {
    constructor(context: Context, appearance: Int) : this(context, appearance, -1)

    // Not ported: obtaining the TextAppearance and Theme styled attributes requires TypedArray
    // and ColorStateList resource support, neither of which is declared in this worktree.
    constructor(
        context: Context,
        appearance: Int,
        colorList: Int,
    ) : this(
        unavailableAppearance(appearance),
        0,
        -1,
        null,
        FontStyle.FONT_WEIGHT_UNSPECIFIED,
        null,
        0f,
        0f,
        0f,
        0,
        false,
        false,
        false,
        0f,
        null,
        null,
    )

    open val family: String?
        get() = mFamilyName

    open val textSize: Int
        get() = mTextSize

    open val textStyle: Int
        get() = mStyle

    open val textFontWeight: Int
        get() = mTextFontWeight

    open val textLocales: LocaleList?
        get() = mTextLocales

    open val typeface: Typeface?
        get() = mTypeface

    open val shadowColor: Int
        get() = mShadowColor

    open val shadowDx: Float
        get() = mShadowDx

    open val shadowDy: Float
        get() = mShadowDy

    open val shadowRadius: Float
        get() = mShadowRadius

    open val fontFeatureSettings: String?
        get() = mFontFeatureSettings

    open val fontVariationSettings: String?
        get() = mFontVariationSettings

    open val isElegantTextHeight: Boolean
        get() = mElegantTextHeight

    open val letterSpacing: Float
        get() = mLetterSpacing

    override fun updateDrawState(ds: TextPaint) {
        updateMeasureState(ds)
        // Not ported: text and link colors require ColorStateList.
        if (mShadowColor != 0) {
            ds.setShadowLayer(mShadowRadius, mShadowDx, mShadowDy, mShadowColor)
        }
    }

    override fun updateMeasureState(ds: TextPaint) {
        val styledTypeface: Typeface?
        var style = 0
        if (mTypeface != null) {
            style = mStyle
            styledTypeface = Typeface.create(mTypeface, style)
        } else if (mFamilyName != null || mStyle != 0) {
            val tf = ds.typeface
            if (tf != null) style = tf.style
            style = style or mStyle
            styledTypeface =
                if (mFamilyName != null) {
                    Typeface.create(mFamilyName, style)
                } else if (tf == null) {
                    Typeface.defaultFromStyle(style)
                } else {
                    Typeface.create(tf, style)
                }
        } else {
            styledTypeface = null
        }

        if (styledTypeface != null) {
            val readyTypeface =
                if (mTextFontWeight >= 0) {
                    val weight = minOf(FontStyle.FONT_WEIGHT_MAX, mTextFontWeight)
                    val italic = (style and Typeface.ITALIC) != 0
                    Typeface.create(styledTypeface, weight, italic).also { ds.typeface = it }
                } else {
                    styledTypeface
                }

            val fake = style and readyTypeface.style.inv()
            if ((fake and Typeface.BOLD) != 0) ds.isFakeBoldText = true
            if ((fake and Typeface.ITALIC) != 0) ds.textSkewX = -0.25f
            ds.typeface = readyTypeface
        }

        if (mTextSize > 0) ds.textSize = mTextSize.toFloat()
        if (mTextLocales != null) ds.textLocales = mTextLocales
        if (mHasElegantTextHeight) ds.isElegantTextHeight = mElegantTextHeight
        if (mHasLetterSpacing) ds.letterSpacing = mLetterSpacing
        if (mFontFeatureSettings != null) ds.fontFeatureSettings = mFontFeatureSettings
        if (mFontVariationSettings != null) ds.fontVariationSettings = mFontVariationSettings
    }

    override fun toString(): String =
        "TextAppearanceSpan{familyName='$family', style=$textStyle, textSize=$textSize" +
            ", textColor=null, textColorLink=null, typeface=$typeface, textFontWeight=$textFontWeight" +
            ", textLocales=$textLocales, shadowRadius=$shadowRadius, shadowDx=$shadowDx, shadowDy=$shadowDy" +
            ", shadowColor=#" +
            shadowColor.toUInt().toString(16).uppercase().padStart(8, '0') +
            ", elegantTextHeight=$isElegantTextHeight, letterSpacing=$letterSpacing" +
            ", fontFeatureSettings='$fontFeatureSettings', fontVariationSettings='$fontVariationSettings'}"

    open fun hasElegantTextHeight(): Boolean = mHasElegantTextHeight

    open fun hasLetterSpacing(): Boolean = mHasLetterSpacing

    private companion object {
        private fun unavailableAppearance(appearance: Int): String? =
            throw UnsupportedOperationException(
                "TextAppearance resource $appearance requires styled attributes"
            )
    }
}
