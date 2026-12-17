// One text layout, recorded on the JVM and replayed in the browser. Compiled into both the JVM render harness
// (render/init.gradle adds this directory to the app's unit tests) and the live build (live/build.gradle.kts), so the
// two sides encode, decode and measure with the same code. Samples are plain maps and lists: each side brings its own
// JSON library. Only Compose's common API is used here; what differs per platform goes through [TextPlatform].
package mirror.text

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.MultiParagraph
import androidx.compose.ui.text.MultiParagraphIntrinsics
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.GenericFontFamily
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** What differs between Android and the browser. */
interface TextPlatform {
    /** A font by Android resource entry name or Compose Multiplatform asset path. */
    fun resourceFont(name: String, weight: FontWeight, style: FontStyle, variations: Map<String, Float>): Font?

    /** The resource entry name or packaged asset path of [font]. Only the recorder calls this. */
    fun resourceName(font: Font): String?

    /** Resolved OpenType axes at the recorded layout's density. */
    fun resourceVariations(font: Font, density: Density): Map<String, Float> = emptyMap()

    /** Whether the recorder can try replaying without a provider font when a bundled fallback follows it. */
    fun canOmitFont(font: Font): Boolean = false

    /** Android's `PlatformTextStyle(includeFontPadding)`; null where the platform has no such setting. */
    fun platformStyle(includeFontPadding: Boolean): PlatformTextStyle?

    /** Android's `includeFontPadding` for [style], or null where the platform has no such setting. */
    fun includeFontPadding(style: TextStyle): Boolean?

    fun defaultLocales(input: TextLayoutInput): LocaleList

    fun lineHeightAlignmentRatio(alignment: LineHeightStyle.Alignment): Float

    fun lineHeightMode(style: LineHeightStyle): String

    fun lineHeightStyle(alignment: Float, trim: LineHeightStyle.Trim, mode: String): LineHeightStyle

    fun paragraphIntrinsics(
        text: AnnotatedString, style: TextStyle, density: Density, resolver: FontFamily.Resolver,
        softWrap: Boolean, locales: LocaleList,
    ): MultiParagraphIntrinsics

    fun paragraph(intrinsics: MultiParagraphIntrinsics, constraints: Constraints, maxLines: Int, overflow: String): MultiParagraph

    fun lineBaseline(paragraph: MultiParagraph, line: Int): Float
}

object TextSample {
    const val ASSET_FONT_PREFIX = "asset:"
    /** Positions and boxes are recorded for at most this many offsets per sample. */
    const val MAX_OFFSETS = 600
    // Normalize the value-class spelling emitted by older Compose versions in persisted samples.
    fun lineHeightModeName(mode: String?): String = when (mode) {
        null, "Mode(value=0)" -> FIXED_LINE_HEIGHT_MODE
        "Mode(value=1)" -> "LineHeightStyle.Mode.Minimum"
        else -> mode
    }

    const val FIXED_LINE_HEIGHT_MODE = "LineHeightStyle.Mode.Fixed"

    // ---- Encoding (the JVM recorder) ----

    /**
     * The sample for a laid-out text: everything [MultiParagraph] needs to lay it out again. [paragraph] supplies what
     * the foundation layer decided (the width and line limit it actually used), which the input alone doesn't say.
     */
    fun encode(input: TextLayoutInput, paragraph: MultiParagraph, platform: TextPlatform): MutableMap<String, Any?> {
        val text = input.text
        val lossy = ArrayList<String>()
        val out = linkedMapOf<String, Any?>(
            "text" to text.text,
            "style" to style(input.style, input.density, platform, lossy),
            "spans" to text.spanStyles.map { r ->
                linkedMapOf("start" to r.start, "end" to r.end, "style" to spanStyle(r.item, input.density, platform, lossy))
            }.takeIf { it.isNotEmpty() },
            "paragraphs" to text.paragraphStyles.map { r ->
                linkedMapOf("start" to r.start, "end" to r.end, "style" to paragraphStyle(r.item, platform, lossy))
            }.takeIf { it.isNotEmpty() },
            "width" to paragraph.width.takeIf { it < Constraints.Infinity.toFloat() },
            "maxHeight" to input.constraints.maxHeight.takeIf { input.constraints.hasBoundedHeight },
            "maxLines" to paragraph.maxLines.takeIf { it != Int.MAX_VALUE },
            "overflow" to input.overflow.toString(),
            "softWrap" to input.softWrap,
            "density" to input.density.density,
            "fontScale" to input.density.fontScale,
            "layoutDirection" to input.layoutDirection.toString(),
            "locales" to platform.defaultLocales(input).localeList.map { it.toLanguageTag() },
        )
        if (input.placeholders.isNotEmpty()) lossy += "placeholders"
        if (lossy.isNotEmpty()) out["unsupported"] = lossy.distinct()
        return out.filterValues { it != null }.toMutableMap()
    }

    private fun style(s: TextStyle, density: Density, platform: TextPlatform, lossy: MutableList<String>): Map<String, Any?> =
        spanStyle(s.toSpanStyle(), density, platform, lossy) + paragraphStyle(s.toParagraphStyle(), platform, lossy) +
            listOfNotNull(platform.includeFontPadding(s)?.let { "includeFontPadding" to it })

    private fun spanStyle(s: SpanStyle, density: Density, platform: TextPlatform, lossy: MutableList<String>): Map<String, Any?> =
        linkedMapOf<String, Any?>(
            "fontSize" to unit(s.fontSize),
            "fontWeight" to s.fontWeight?.weight,
            "fontStyle" to s.fontStyle?.toString(),
            "fontSynthesis" to s.fontSynthesis?.toString(),
            "fontFamily" to s.fontFamily?.let { family(it, density, platform, lossy) },
            "fontFeatureSettings" to s.fontFeatureSettings,
            "letterSpacing" to unit(s.letterSpacing),
            "baselineShift" to s.baselineShift?.multiplier,
            "textGeometricTransform" to s.textGeometricTransform?.let { listOf(it.scaleX, it.skewX) },
            "localeList" to s.localeList?.localeList?.map { it.toLanguageTag() },
        ).filterValues { it != null }

    private fun paragraphStyle(s: ParagraphStyle, platform: TextPlatform, lossy: MutableList<String>): Map<String, Any?> =
        linkedMapOf<String, Any?>(
            "textAlign" to s.textAlign.takeIf { it != TextAlign.Unspecified }?.toString(),
            "textDirection" to s.textDirection.takeIf { it != TextDirection.Unspecified }?.toString(),
            "lineHeight" to unit(s.lineHeight),
            "textIndent" to s.textIndent?.let { listOf(unit(it.firstLine), unit(it.restLine)) },
            "lineHeightStyle" to s.lineHeightStyle?.let {
                linkedMapOf("alignment" to platform.lineHeightAlignmentRatio(it.alignment), "trim" to it.trim.toString(), "mode" to platform.lineHeightMode(it))
            },
            "lineBreak" to s.lineBreak.takeIf { it != LineBreak.Unspecified }?.let { lb ->
                LINE_BREAKS.entries.firstOrNull { it.value == lb }?.key ?: "Other".also { lossy += "lineBreak $lb" }
            },
            "hyphens" to s.hyphens.takeIf { it != Hyphens.Unspecified }?.toString(),
            "textMotion" to s.textMotion?.let { m ->
                TEXT_MOTIONS.entries.firstOrNull { it.value == m }?.key ?: "Other".also { lossy += "textMotion $m" }
            },
        ).filterValues { it != null }

    private fun family(f: FontFamily, density: Density, platform: TextPlatform, lossy: MutableList<String>): Any = when {
        f == FontFamily.Default -> "Default"
        f is GenericFontFamily -> f.name
        f is FontListFontFamily -> f.fonts.mapIndexedNotNull { index, font ->
            val resource = platform.resourceName(font)
            if (resource == null && platform.canOmitFont(font) &&
                f.fonts.drop(index + 1).any {
                    it.weight == font.weight && it.style == font.style && platform.resourceName(it) != null
                }
            ) return@mapIndexedNotNull null
            val entry = linkedMapOf<String, Any>(
                "res" to (resource ?: "?".also { lossy += "font $font" }),
                "weight" to font.weight.weight,
                "style" to font.style.toString(),
            )
            if (resource != null) {
                val variations = platform.resourceVariations(font, density)
                if (variations.isNotEmpty()) entry["variations"] = variations
            }
            entry
        }
        else -> "?".also { lossy += "fontFamily $f" }
    }

    private fun unit(t: TextUnit): String? = when (t.type) {
        TextUnitType.Sp -> "${t.value}sp"
        TextUnitType.Em -> "${t.value}em"
        else -> null
    }

    // ---- Decoding (both sides) ----

    /** Lays [sample] out again with the given [density], as the recorded text was. */
    fun layout(sample: Map<String, Any?>, platform: TextPlatform, resolver: FontFamily.Resolver, density: Density): MultiParagraph {
        val text = sample["text"] as String
        val annotated = AnnotatedString(
            text,
            spanStyles = list(sample["spans"]).map { r ->
                val m = map(r)
                AnnotatedString.Range(toSpanStyle(map(m["style"]), platform), int(m["start"]), int(m["end"]))
            },
            paragraphStyles = list(sample["paragraphs"]).map { r ->
                val m = map(r)
                AnnotatedString.Range(toParagraphStyle(map(m["style"]), platform), int(m["start"]), int(m["end"]))
            },
        )
        val styleMap = map(sample["style"])
        val style = TextStyle.Default.merge(toSpanStyle(styleMap, platform)).merge(toParagraphStyle(styleMap, platform))
        val locales = LocaleList(list(sample["locales"]).map { Locale(it as String) })
        val softWrap = sample["softWrap"] as? Boolean ?: true
        val intrinsics = platform.paragraphIntrinsics(annotated, style, density, resolver, softWrap, locales)
        val width = (sample["width"] as? Number)?.toFloat()
        val constraints = Constraints(
            maxWidth = width?.let { kotlin.math.ceil(it).toInt() } ?: Constraints.Infinity,
            maxHeight = (sample["maxHeight"] as? Number)?.toInt() ?: Constraints.Infinity,
        )
        return platform.paragraph(
            intrinsics, constraints,
            maxLines = (sample["maxLines"] as? Number)?.toInt() ?: Int.MAX_VALUE,
            overflow = sample["overflow"] as? String ?: "Clip",
        )
    }

    private fun toSpanStyle(m: Map<String, Any?>, platform: TextPlatform): SpanStyle = SpanStyle(
        fontSize = unit(m["fontSize"]),
        fontWeight = (m["fontWeight"] as? Number)?.let { FontWeight(it.toInt()) },
        fontStyle = (m["fontStyle"] as? String)?.let { named(it, listOf(FontStyle.Normal, FontStyle.Italic)) },
        fontSynthesis = (m["fontSynthesis"] as? String)?.let {
            named(it, listOf(FontSynthesis.None, FontSynthesis.All, FontSynthesis.Weight, FontSynthesis.Style))
        },
        fontFamily = m["fontFamily"]?.let { toFamily(it, platform) },
        fontFeatureSettings = m["fontFeatureSettings"] as? String,
        letterSpacing = unit(m["letterSpacing"]),
        baselineShift = (m["baselineShift"] as? Number)?.let { BaselineShift(it.toFloat()) },
        textGeometricTransform = (m["textGeometricTransform"] as? List<*>)?.let {
            TextGeometricTransform((it[0] as Number).toFloat(), (it[1] as Number).toFloat())
        },
        localeList = (m["localeList"] as? List<*>)?.let { tags -> LocaleList(tags.map { Locale(it as String) }) },
    )

    private fun toParagraphStyle(m: Map<String, Any?>, platform: TextPlatform): ParagraphStyle = ParagraphStyle(
        textAlign = (m["textAlign"] as? String)?.let { named(it, TEXT_ALIGNS) } ?: TextAlign.Unspecified,
        textDirection = (m["textDirection"] as? String)?.let { named(it, TEXT_DIRECTIONS) } ?: TextDirection.Unspecified,
        lineHeight = unit(m["lineHeight"]),
        textIndent = (m["textIndent"] as? List<*>)?.let { TextIndent(unit(it[0]), unit(it[1])) },
        platformStyle = (m["includeFontPadding"] as? Boolean)?.let { platform.platformStyle(it) }?.paragraphStyle,
        lineHeightStyle = (m["lineHeightStyle"] as? Map<*, *>)?.let {
            platform.lineHeightStyle(
                (it["alignment"] as Number).toFloat(),
                named(it["trim"] as String, LINE_HEIGHT_TRIMS),
                lineHeightModeName(it["mode"] as? String),
            )
        },
        lineBreak = (m["lineBreak"] as? String)?.let { LINE_BREAKS[it] } ?: LineBreak.Unspecified,
        hyphens = (m["hyphens"] as? String)?.let { named(it, listOf(Hyphens.None, Hyphens.Auto)) } ?: Hyphens.Unspecified,
        textMotion = (m["textMotion"] as? String)?.let { TEXT_MOTIONS[it] },
    )

    private fun toFamily(v: Any, platform: TextPlatform): FontFamily = when (v) {
        "Default" -> FontFamily.Default
        FontFamily.SansSerif.name -> FontFamily.SansSerif
        FontFamily.Serif.name -> FontFamily.Serif
        FontFamily.Monospace.name -> FontFamily.Monospace
        FontFamily.Cursive.name -> FontFamily.Cursive
        is List<*> -> FontFamily(
            v.map { f ->
                val m = map(f)
                val weight = FontWeight(int(m["weight"]))
                val style = named(m["style"] as String, listOf(FontStyle.Normal, FontStyle.Italic))
                val variations = map(m["variations"]).mapValues { (_, value) -> (value as Number).toFloat() }
                platform.resourceFont(m["res"] as String, weight, style, variations)
                    ?: error("No font resource ${m["res"]}")
            },
        )
        else -> error("Unsupported font family $v")
    }

    private fun unit(v: Any?): TextUnit {
        val s = v as? String ?: return TextUnit.Unspecified
        return when {
            s.endsWith("sp") -> s.removeSuffix("sp").toFloat().sp
            s.endsWith("em") -> s.removeSuffix("em").toFloat().em
            else -> TextUnit.Unspecified
        }
    }

    // ---- Results (both sides) ----

    /** Every measurement the comparison checks: sizes, baselines, each line, and each offset's position and box. */
    fun results(p: MultiParagraph, textLength: Int, platform: TextPlatform): Map<String, Any?> {
        val n = minOf(textLength, MAX_OFFSETS)
        return linkedMapOf(
            "width" to p.width.takeIf { it < Constraints.Infinity.toFloat() },
            "height" to p.height,
            "minIntrinsicWidth" to p.minIntrinsicWidth,
            "maxIntrinsicWidth" to p.maxIntrinsicWidth,
            "firstBaseline" to p.firstBaseline,
            "lastBaseline" to p.lastBaseline,
            "didExceedMaxLines" to p.didExceedMaxLines,
            "lineCount" to p.lineCount,
            "lines" to (0 until p.lineCount).map { i ->
                listOf(
                    p.getLineStart(i), p.getLineEnd(i), p.getLineEnd(i, visibleEnd = true),
                    p.getLineTop(i), p.getLineBottom(i), platform.lineBaseline(p, i),
                    p.getLineLeft(i), p.getLineRight(i), p.getLineWidth(i), p.isLineEllipsized(i),
                )
            },
            "positions" to (0..n).map { p.getHorizontalPosition(it, usePrimaryDirection = true) },
            "boxes" to (0 until n).map { val r = p.getBoundingBox(it); listOf(r.left, r.top, r.right, r.bottom) },
        )
    }

    /** Field names of each entry in `results.lines`. */
    val LINE_FIELDS = listOf("start", "end", "visibleEnd", "top", "bottom", "baseline", "left", "right", "width", "ellipsized")

    // ---- Names ----

    private val TEXT_ALIGNS = listOf(TextAlign.Left, TextAlign.Right, TextAlign.Center, TextAlign.Justify, TextAlign.Start, TextAlign.End)
    private val TEXT_DIRECTIONS = listOf(TextDirection.Ltr, TextDirection.Rtl, TextDirection.Content, TextDirection.ContentOrLtr, TextDirection.ContentOrRtl)
    private val LINE_HEIGHT_TRIMS = listOf(LineHeightStyle.Trim.FirstLineTop, LineHeightStyle.Trim.LastLineBottom, LineHeightStyle.Trim.Both, LineHeightStyle.Trim.None)
    private val LINE_BREAKS = linkedMapOf("Simple" to LineBreak.Simple, "Heading" to LineBreak.Heading, "Paragraph" to LineBreak.Paragraph)
    private val TEXT_MOTIONS = linkedMapOf("Static" to TextMotion.Static, "Animated" to TextMotion.Animated)

    private fun <T> named(name: String, values: List<T>): T =
        values.firstOrNull { it.toString() == name } ?: error("Unknown value $name (expected one of $values)")

    private fun map(v: Any?): Map<String, Any?> {
        @Suppress("UNCHECKED_CAST")
        return v as? Map<String, Any?> ?: emptyMap()
    }

    private fun list(v: Any?): List<Any?> = v as? List<Any?> ?: emptyList()

    private fun int(v: Any?): Int = (v as Number).toInt()
}
