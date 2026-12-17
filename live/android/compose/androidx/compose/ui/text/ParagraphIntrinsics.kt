// Copied from ui-text-android 1.13.1: androidMain/androidx/compose/ui/text/ParagraphIntrinsics.android.kt.
// Modified for Mirror’s WebAssembly runtime.
// SPDX-License-Identifier: Apache-2.0
/*
 * Copyright 2019 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

// Divergence: Wasm uses PlatformText to construct intrinsics. JvmName and Android factory overloads are omitted.
@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package androidx.compose.ui.text

import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextUtils
import androidx.compose.runtime.State
import androidx.compose.ui.text.android.LayoutCompat
import androidx.compose.ui.text.android.LayoutIntrinsics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.TypefaceResult
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.platform.AndroidTextPaint
import androidx.compose.ui.text.platform.createCharSequence
import androidx.compose.ui.text.platform.extensions.applySpanStyle
import androidx.compose.ui.text.platform.extensions.setTextMotion
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.util.fastFirstOrNull
import java.util.Locale as JavaLocale

/**
 * The maximum length of text in characters for which the single-line line-height optimization is
 * allowed. If the text length exceeds this threshold, we safely bypass the optimization by assuming
 * it may contain a newline. This ensures O(1) performance for the check.
 *
 * The threshold value (512) is chosen to comfortably cover typical single-line UI elements (labels,
 * buttons, text fields) while protecting the UI thread from jank on pathological inputs (massive
 * strings).
 */
private const val MaxSingleLineLengthThreshold = 512

internal class AndroidParagraphIntrinsics(
    val text: String,
    val style: TextStyle,
    val annotations: List<AnnotatedString.Range<out AnnotatedString.Annotation>>,
    val placeholders: List<AnnotatedString.Range<Placeholder>>,
    val fontFamilyResolver: FontFamily.Resolver,
    val defaultLocaleList: LocaleList,
    val density: Density,
    val softWrap: Boolean,
    // Divergence: CMP has no includeFontPadding field. The replay can pass the recorded value.
    val includeFontPadding: Boolean = false,
) : ParagraphIntrinsics {

    internal val textPaint = AndroidTextPaint(Paint.ANTI_ALIAS_FLAG, density.density)

    internal val charSequence: CharSequence

    internal val layoutIntrinsics: LayoutIntrinsics

    override val maxIntrinsicWidth: Float
        get() = layoutIntrinsics.maxIntrinsicWidth

    override val minIntrinsicWidth: Float
        get() = layoutIntrinsics.minIntrinsicWidth

    private var resolvedTypefaces: TypefaceDirtyTrackerLinkedList? = null

    // Divergence: EmojiCompat's Android runtime is unavailable. System emoji use font fallback.
    override val hasStaleResolvedFonts: Boolean
        get() = resolvedTypefaces?.isStaleResolvedFont ?: false

    internal val textDirectionHeuristic =
        resolveTextDirectionHeuristics(
            style.textDirection,
            style.localeList?.let { if (it.isEmpty()) null else it[0] } ?: defaultLocaleList.firstOrNull() ?: Locale.current,
        )

    /**
     * Whether [text] contains a hard new line. This is evaluated to apply certain optimizations.
     * Let's compute this only once when needed to avoid unnecessary O(n) call.
     *
     * To ensure O(1) complexity, we use a heuristic: if the text length exceeds
     * [MaxSingleLineLengthThreshold], we assume it contains a newline to safely bypass the
     * single-line optimization.
     */
    private var _mayHaveNewLine = -1
    internal val mayHaveNewLine: Boolean
        get() {
            if (_mayHaveNewLine == -1) {
                _mayHaveNewLine =
                    if (text.length > MaxSingleLineLengthThreshold || text.contains('\n')) {
                        1
                    } else {
                        0
                    }
            }
            return _mayHaveNewLine == 1
        }

    init {
        val resolveTypeface: (FontFamily?, FontWeight, FontStyle, FontSynthesis) -> Typeface =
            { fontFamily, fontWeight, fontStyle, fontSynthesis ->
                val result =
                    fontFamilyResolver.resolve(fontFamily, fontWeight, fontStyle, fontSynthesis)
                val typeface =
                    if (result !is TypefaceResult.Immutable) {
                        val newHead = TypefaceDirtyTrackerLinkedList(result, resolvedTypefaces)
                        resolvedTypefaces = newHead
                        newHead.typeface
                    } else {
                        result.value as Typeface
                    }
                // Divergence: the web resolver does not synthesize Android resource fonts.
                if (fontFamily is FontListFontFamily) {
                    typeface.synthesize(fontWeight, fontStyle, fontSynthesis)
                } else {
                    typeface
                }
            }

        textPaint.setTextMotion(style.textMotion)

        val notAppliedStyle =
            textPaint.applySpanStyle(
                style = style.toSpanStyle(),
                resolveTypeface = resolveTypeface,
                density = density,
                requiresLetterSpacing =
                    annotations.fastFirstOrNull { it.item is SpanStyle } != null,
                defaultLocaleList = defaultLocaleList,
            )

        val finalSpanStyles =
            if (notAppliedStyle != null) {
                // This is just a prepend operation, written in a lower alloc way
                // equivalent to: `AnnotatedString.Range(...) + spanStyles`
                List(annotations.size + 1) { position ->
                    when (position) {
                        0 ->
                            AnnotatedString.Range(
                                item = notAppliedStyle,
                                start = 0,
                                end = text.length,
                            )
                        else -> annotations[position - 1]
                    }
                }
            } else {
                annotations
            }
        charSequence =
            createCharSequence(
                text = text,
                contextFontSize = textPaint.textSize,
                contextTextStyle = style,
                annotations = finalSpanStyles,
                userAnnotations = annotations,
                placeholders = placeholders,
                density = density,
                resolveTypeface = resolveTypeface,
                includeFontPadding = includeFontPadding,
                softWrap = softWrap,
                mayHaveNewLine = mayHaveNewLine,
                defaultLocaleList = defaultLocaleList,
            )

        layoutIntrinsics = LayoutIntrinsics(charSequence, textPaint, textDirectionHeuristic)
    }
}

/**
 * For a given [TextDirection] return [androidx.compose.ui.text.android.TextLayout] constants for
 * text direction heuristics.
 */
internal fun resolveTextDirectionHeuristics(textDirection: TextDirection, locale: Locale): Int {
    return when (textDirection) {
        TextDirection.ContentOrLtr -> LayoutCompat.TEXT_DIRECTION_FIRST_STRONG_LTR
        TextDirection.ContentOrRtl -> LayoutCompat.TEXT_DIRECTION_FIRST_STRONG_RTL
        TextDirection.Ltr -> LayoutCompat.TEXT_DIRECTION_LTR
        TextDirection.Rtl -> LayoutCompat.TEXT_DIRECTION_RTL
        TextDirection.Content,
        TextDirection.Unspecified -> {
            // Divergence: convert CMP's web locale to the translated Android locale.
            val currentLocale = JavaLocale.forLanguageTag(locale.toLanguageTag())
            when (TextUtils.getLayoutDirectionFromLocale(currentLocale)) {
                0 -> LayoutCompat.TEXT_DIRECTION_FIRST_STRONG_LTR
                1 -> LayoutCompat.TEXT_DIRECTION_FIRST_STRONG_RTL
                else -> LayoutCompat.TEXT_DIRECTION_FIRST_STRONG_LTR
            }
        }
        else -> error("Invalid TextDirection.")
    }
}

private class TypefaceDirtyTrackerLinkedList(
    private val resolveResult: State<Any>,
    private val next: TypefaceDirtyTrackerLinkedList? = null,
) {
    val initial = resolveResult.value
    val typeface: Typeface
        get() = initial as Typeface

    val isStaleResolvedFont: Boolean
        get() = resolveResult.value !== initial || (next != null && next.isStaleResolvedFont)
}


private fun Typeface.synthesize(weight: FontWeight, style: FontStyle, synthesis: FontSynthesis): Typeface {
    val targetWeight =
        if (synthesis.isWeightOn && weight.weight >= 600 && this.weight < 600) weight.weight
        else this.weight
    val italic = if (synthesis.isStyleOn) style == FontStyle.Italic else isItalic
    return if (targetWeight == this.weight && italic == isItalic) this
    else Typeface.create(this, targetWeight, italic)
}
