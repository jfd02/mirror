@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")
@file:OptIn(ExperimentalTextApi::class, InternalComposeUiApi::class)

package mirror.live

import android.graphics.Typeface
import android.graphics.fonts.FontVariationAxis
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.text.AndroidParagraph
import androidx.compose.ui.text.AndroidParagraphIntrinsics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.FontHinting
import androidx.compose.ui.text.FontRasterizationSettings
import androidx.compose.ui.text.FontSmoothing
import androidx.compose.ui.text.ParagraphIntrinsics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlatformParagraph
import androidx.compose.ui.text.SkikoText
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.GenericFontFamily
import androidx.compose.ui.text.font.PlatformTypefacesLoader
import androidx.compose.ui.text.font.createPlatformFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.platform.LoadedFont
import androidx.compose.ui.text.platform.PlatformText
import androidx.compose.ui.text.platform.PlatformTextRegistry
import androidx.compose.ui.text.platform.SystemFont
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import java.nio.ByteBuffer
import kotlin.coroutines.CoroutineContext
import kotlin.math.ceil
import android.graphics.fonts.Font as AndroidFont
import android.graphics.fonts.FontFamily as AndroidFontFamily
import android.graphics.fonts.FontStyle as AndroidFontStyle

/**
 * Text that measures like Android's. CMP picks rasterization from the browser's host OS (Normal hinting on a Mac,
 * which wasm Skia applies through FreeType). And on Android every Density converts sp non-linearly above 1.03×
 * (FontScaling's default does), while on web only an explicit Density could, and text measures with the layout
 * node's own; so paragraphs get the Android conversion here, where all their sp values become px.
 * Skia Paragraph also only breaks lines greedily, so LineBreak.Heading/Paragraph get Android's breaks (see [androidBreaks]).
 */
private class AndroidLikeText(override val defaultFontRasterizationSettings: FontRasterizationSettings) : PlatformText by SkikoText {
    override fun createParagraph(
        text: String,
        style: TextStyle,
        annotations: List<AnnotatedString.Range<out AnnotatedString.Annotation>>,
        placeholders: List<AnnotatedString.Range<Placeholder>>,
        maxLines: Int,
        overflow: TextOverflow,
        constraints: Constraints,
        density: Density,
        fontFamilyResolver: FontFamily.Resolver,
        defaultLocaleList: LocaleList,
    ): PlatformParagraph = createParagraph(
        createParagraphIntrinsics(text, style, annotations, placeholders, density, fontFamilyResolver, defaultLocaleList),
        maxLines, overflow, constraints,
    )

    override fun createParagraph(
        paragraphIntrinsics: ParagraphIntrinsics,
        maxLines: Int,
        overflow: TextOverflow,
        constraints: Constraints,
    ): PlatformParagraph {
        val source = sources[paragraphIntrinsics]
        val broken = source?.let { androidBreaks(it, paragraphIntrinsics, maxLines, overflow, constraints) }
        val intrinsics = if (source == null || broken == null) paragraphIntrinsics else SkikoText.createParagraphIntrinsics(
            broken, source.style, source.annotations, source.placeholders, source.density, source.fontFamilyResolver, source.defaultLocaleList,
        )
        return SkikoText.createParagraph(intrinsics, maxLines, overflow, constraints)
    }

    override fun createParagraphIntrinsics(
        text: String,
        style: TextStyle,
        annotations: List<AnnotatedString.Range<out AnnotatedString.Annotation>>,
        placeholders: List<AnnotatedString.Range<Placeholder>>,
        density: Density,
        fontFamilyResolver: FontFamily.Resolver,
        defaultLocaleList: LocaleList,
    ): ParagraphIntrinsics {
        val source = Source(text, style.androidLineHeight(density), annotations, placeholders, density.android(), fontFamilyResolver, defaultLocaleList)
        val intrinsics = SkikoText.createParagraphIntrinsics(
            text, source.style, annotations, placeholders, source.density, fontFamilyResolver, defaultLocaleList,
        )
        if (source.style.lineBreak == LineBreak.Heading || source.style.lineBreak == LineBreak.Paragraph) {
            if (sources.size > 4096) sources.remove(sources.keys.first())
            sources[intrinsics] = source
        }
        return intrinsics
    }

    private class Source(
        val text: String,
        val style: TextStyle,
        val annotations: List<AnnotatedString.Range<out AnnotatedString.Annotation>>,
        val placeholders: List<AnnotatedString.Range<Placeholder>>,
        val density: Density,
        val fontFamilyResolver: FontFamily.Resolver,
        val defaultLocaleList: LocaleList,
    )

    /** Intrinsics we made, so a paragraph can be rebuilt with Android's line breaks once its width is known. */
    private val sources = LinkedHashMap<ParagraphIntrinsics, Source>()

    /**
     * The text with Android's optimal line breaks made explicit, or null to keep Skia's greedy ones. Minikin's
     * OptimalLineBreaker (Balanced for Heading, HighQuality for Paragraph; no hyphenation, as Compose leaves it off),
     * over break opportunities at spaces, measured by Skia. A chosen space becomes a newline: same length, so every
     * offset, span and placeholder stays where it was.
     */
    private fun androidBreaks(
        source: Source,
        intrinsics: ParagraphIntrinsics,
        maxLines: Int,
        overflow: TextOverflow,
        constraints: Constraints,
    ): String? {
        val text = source.text
        val style = source.style
        val balanced = style.lineBreak == LineBreak.Heading
        if (!constraints.hasBoundedWidth || ' ' !in text || style.textAlign == TextAlign.Justify) return null
        if (style.textIndent != null && style.textIndent != TextIndent.None) return null
        if (text.any { it.code in 0x0590..0x08FF || it.code in 0xFB1D..0xFEFF }) return null
        val width = constraints.maxWidth.toFloat()
        if (intrinsics.maxIntrinsicWidth <= width) return null

        val probe = SkikoText.createParagraph(
            intrinsics, Int.MAX_VALUE, TextOverflow.Clip, Constraints(maxWidth = ceil(intrinsics.maxIntrinsicWidth).toInt() + 2),
        )
        fun x(offset: Int) = probe.getHorizontalPosition(offset, true).toDouble()
        val fontPx = with(source.density) { if (style.fontSize.isSp) style.fontSize.toPx() else 14.sp.toPx() }
        val linePenalty = fontPx.toDouble() * width
        val forced = if (overflow == TextOverflow.Ellipsis && maxLines != Int.MAX_VALUE) maxLines - 1 else Int.MAX_VALUE

        val out = text.toCharArray()
        var lines = 0
        var changed = false
        var start = 0
        while (start <= text.length && lines < forced) {
            val end = text.indexOf('\n', start).let { if (it < 0) text.length else it }
            val breaks = segmentBreaks(text, start, end, width.toDouble(), balanced, linePenalty, ::x)
            if (breaks == null) {
                // Skia's greedy breaks stand for this paragraph; their count is unknown, so stop counting toward maxLines.
                if (forced != Int.MAX_VALUE) break
            } else {
                for (b in breaks) {
                    if (lines >= forced) break
                    out[b] = '\n'
                    lines++
                    changed = true
                }
            }
            lines++
            start = end + 1
        }
        return if (changed) out.concatToString() else null
    }

    private fun Density.android(): Density = this as? AndroidDensity ?: AndroidDensity(density, fontScale)

    /** With non-linear scaling Android keeps an sp line height proportional to the font size (SpannableExtensions). */
    private fun TextStyle.androidLineHeight(density: Density): TextStyle {
        if (density.fontScale < 1.03f || !lineHeight.isSp) return this
        val fontSp = if (fontSize.isSp) fontSize.value else 14f
        return copy(lineHeight = (lineHeight.value / fontSp).em)
    }
}

/**
 * Indexes of the spaces to turn into newlines in text[start, end), or null when the optimum needs a break we can't
 * force (inside a dashed word) or a word doesn't fit at all. Opportunities follow UAX #14 for Latin text: after
 * spaces, after hyphens and en dashes between letters, either side of an em dash.
 */
private fun segmentBreaks(
    text: String, start: Int, end: Int, width: Double, balanced: Boolean, linePenalty: Double, x: (Int) -> Double,
): List<Int>? {
    var contentStart = start
    while (contentStart < end && text[contentStart] == ' ') contentStart++
    var contentEnd = end
    while (contentEnd > contentStart && text[contentEnd - 1] == ' ') contentEnd--
    if (contentStart >= contentEnd) return emptyList()

    // Candidate k: the line before it ends at ends[k - 1]; the next line begins at begins[k].
    val ends = mutableListOf<Int>()
    val begins = mutableListOf(contentStart)
    val spaces = mutableListOf(false)
    fun add(endAt: Int, beginAt: Int, space: Boolean) {
        if (endAt <= begins.last() || beginAt >= contentEnd) return
        ends += endAt; begins += beginAt; spaces += space
    }
    var i = contentStart
    while (i < contentEnd) {
        val c = text[i]
        when {
            c == ' ' -> {
                val runStart = i
                while (i < contentEnd && text[i] == ' ') i++
                add(runStart, i, true)
                continue
            }
            c == '\u2014' -> {
                if (text[i - 1] != ' ' && text[i - 1] != '\u2014') add(i, i, false)
                if (i + 1 < contentEnd && text[i + 1] != ' ' && text[i + 1] != '\u2014') add(i + 1, i + 1, false)
            }
            (c == '-' || c == '\u2010' || c == '\u2013') && i > contentStart && i + 1 < contentEnd &&
                text[i - 1].isLetter() && text[i + 1].isLetter() -> add(i + 1, i + 1, false)
        }
        i++
    }
    ends += contentEnd
    val n = begins.size
    val post = DoubleArray(n + 1)
    val pre = DoubleArray(n + 1)
    pre[0] = x(begins[0])
    for (k in 1..n) {
        post[k] = x(ends[k - 1])
        if (k < n) pre[k] = x(begins[k])
    }
    for (k in 1..n) if (post[k] - pre[k - 1] > width) return null

    // Minikin's OptimalLineBreaker scoring: squared slack per line (the last line too when balanced), a fixed
    // penalty per line, overfull lines all but forbidden; ties go to the later break.
    val score = DoubleArray(n + 1) { Double.MAX_VALUE }
    val prev = IntArray(n + 1)
    score[0] = 0.0
    for (k in 1..n) {
        var best = Double.MAX_VALUE
        for (j in 0 until k) {
            val delta = width - (post[k] - pre[j])
            val widthScore = when {
                delta < 0 -> 1e12
                k == n && !balanced -> 0.0
                else -> delta * delta
            }
            val s = score[j] + widthScore
            if (s <= best) { best = s; prev[k] = j }
        }
        score[k] = best + linePenalty
    }
    val chosen = mutableListOf<Int>()
    var k = prev[n]
    while (k > 0) {
        if (!spaces[k]) return null
        chosen += begins[k] - 1
        k = prev[k]
    }
    return chosen.asReversed()
}

private class AndroidText(
    override val defaultFontRasterizationSettings: FontRasterizationSettings,
    resourceFontScale: Float,
) : PlatformText by SkikoText {
    private val typefaces = AndroidTypefaces(resourceFontScale)

    override fun createParagraph(
        text: String,
        style: TextStyle,
        annotations: List<AnnotatedString.Range<out AnnotatedString.Annotation>>,
        placeholders: List<AnnotatedString.Range<Placeholder>>,
        maxLines: Int,
        overflow: TextOverflow,
        constraints: Constraints,
        density: Density,
        fontFamilyResolver: FontFamily.Resolver,
        defaultLocaleList: LocaleList,
    ): PlatformParagraph = createParagraph(
        createParagraphIntrinsics(text, style, annotations, placeholders, density, fontFamilyResolver, defaultLocaleList),
        maxLines, overflow, constraints,
    )

    override fun createParagraph(
        paragraphIntrinsics: ParagraphIntrinsics,
        maxLines: Int,
        overflow: TextOverflow,
        constraints: Constraints,
    ): PlatformParagraph =
        AndroidParagraph(paragraphIntrinsics as AndroidParagraphIntrinsics, maxLines, overflow, constraints)

    override fun createParagraphIntrinsics(
        text: String,
        style: TextStyle,
        annotations: List<AnnotatedString.Range<out AnnotatedString.Annotation>>,
        placeholders: List<AnnotatedString.Range<Placeholder>>,
        density: Density,
        fontFamilyResolver: FontFamily.Resolver,
        defaultLocaleList: LocaleList,
    ): ParagraphIntrinsics {
        // CMP 1.13's PlatformText hook does not carry softWrap or Android's platform style.
        val androidDensity = density as? AndroidDensity ?: AndroidDensity(density.density, density.fontScale)
        return AndroidParagraphIntrinsics(
            text, style, annotations, placeholders, fontFamilyResolver, defaultLocaleList, androidDensity,
            softWrap = androidDensity.softWrap,
            includeFontPadding = androidDensity.includeFontPadding,
        )
    }

    override fun createFontFamilyResolver(): FontFamily.Resolver =
        createPlatformFontFamilyResolver(typefaces)

    override fun createFontFamilyResolver(coroutineContext: CoroutineContext): FontFamily.Resolver =
        createPlatformFontFamilyResolver(typefaces, coroutineContext)
}

internal fun previewFontFamilyResolver(fontScale: Float) = createPlatformFontFamilyResolver(AndroidTypefaces(fontScale))

private class AndroidTypefaces(resourceFontScale: Float) : PlatformTypefacesLoader {
    // Android resolves resource font axes with the configuration's font scale.
    private val resourceDensity = Density(1f, resourceFontScale)
    override val cacheKey: Any get() = this
    // Android initializes its native default before Paint is used. A paragraph without font
    // attributes can reach Paint without calling the resolver, so initialize it with the loader.
    override val fontCollection: Any = Typeface.sSystemFontMap

    override fun loadBlocking(font: Font): Typeface? = when (font) {
        is LoadedFont -> {
            val bytes = font.data
            val buffer = ByteBuffer.allocateDirect(bytes.size).put(bytes).flip()
            val builder = AndroidFont.Builder(buffer)
                .setWeight(font.weight.weight)
                .setSlant(if (font.style == FontStyle.Italic) AndroidFontStyle.FONT_SLANT_ITALIC else AndroidFontStyle.FONT_SLANT_UPRIGHT)
            val axes = font.variationSettings.settings
            if (axes.isNotEmpty()) {
                builder.setFontVariationSettings(
                    axes.map { FontVariationAxis(it.axisName, it.toVariationValue(resourceDensity)) }.toTypedArray()
                )
            }
            val nativeFont = builder.build()
            Typeface.CustomFallbackBuilder(AndroidFontFamily.Builder(nativeFont).build())
                .setStyle(nativeFont.style)
                .build()
        }
        is SystemFont -> systemTypeface(font.identity, font.weight, font.style)
        else -> null
    }

    override suspend fun awaitLoad(font: Font): Typeface? = loadBlocking(font)

    override fun loadPlatformTypes(fontFamily: FontFamily, fontWeight: FontWeight, fontStyle: FontStyle): Typeface =
        systemTypeface((fontFamily as? GenericFontFamily)?.name, fontWeight, fontStyle)

    private fun systemTypeface(name: String?, weight: FontWeight, style: FontStyle): Typeface =
        Typeface.create(Typeface.create(name, Typeface.NORMAL), weight.weight, style == FontStyle.Italic)
}

fun useAndroidTextRasterization(hinting: String?, subpixel: Boolean, androidText: Boolean, resourceFontScale: Float = 1f) {
    val settings = FontRasterizationSettings(
        smoothing = FontSmoothing.AntiAlias,
        hinting = when (hinting) {
            "none" -> FontHinting.None
            "normal" -> FontHinting.Normal
            "full" -> FontHinting.Full
            else -> FontHinting.Slight
        },
        subpixelPositioning = subpixel,
        autoHintingForced = false,
    )
    PlatformTextRegistry.clear()
    PlatformTextRegistry.register(if (androidText) AndroidText(settings, resourceFontScale) else AndroidLikeText(settings))
}
