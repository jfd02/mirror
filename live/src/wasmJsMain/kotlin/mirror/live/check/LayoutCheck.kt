package mirror.live.check

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily
import android.graphics.fonts.FontStyle
import android.graphics.text.LineBreakConfig
import android.os.LocaleList
import android.text.BoringLayout
import android.text.Layout
import android.text.SpannableString
import android.text.StaticLayout
import android.text.TextDirectionHeuristic
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.AbsoluteSizeSpan
import android.text.style.AlignmentSpan
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.LeadingMarginSpan
import android.text.style.LineHeightSpan as AndroidLineHeightSpan
import android.text.style.RelativeSizeSpan
import android.text.style.ScaleXSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.SubscriptSpan
import android.text.style.SuperscriptSpan
import android.text.style.TabStopSpan
import android.text.style.UnderlineSpan
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.android.style.BaselineShiftSpan
import androidx.compose.ui.text.android.style.FontFeatureSpan
import androidx.compose.ui.text.android.style.IndentationFixSpan
import androidx.compose.ui.text.android.style.LetterSpacingSpanEm
import androidx.compose.ui.text.android.style.LetterSpacingSpanPx
import androidx.compose.ui.text.android.style.LineHeightSpan
import androidx.compose.ui.text.android.style.LineHeightStyleSpan
import androidx.compose.ui.text.android.style.PlaceholderSpan
import androidx.compose.ui.text.android.style.ShadowSpan
import androidx.compose.ui.text.android.style.SkewXSpan
import androidx.compose.ui.text.android.style.TextDecorationSpan
import androidx.compose.ui.text.android.style.TypefaceSpan
import androidx.compose.ui.text.style.LineHeightStyle
import mirror.live.AndroidDensity
import mirror.live.AppResources
import mirror.live.fetchText
import mirror.live.publishTextCheck
import java.nio.ByteBuffer
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.time.TimeSource

/**
 * `?textcheck=layout` (owner: task T3). For each sample in text/corpus.json, for each recorded Android paragraph
 * (`sample.android[i]`: `start`/`end` in the sample's text, `class`, `width`, `paint`, `params`, `spans`), rebuilds
 * the paragraph's Spannable (Compose's spans from `spans[*].class`/`fields`, e.g. LineHeightStyleSpan,
 * LetterSpacingSpanPx, TypefaceSpan, IndentationFixSpan, AbsoluteSizeSpan) and the TextPaint, lays it out with the
 * translated `android.text.StaticLayout.Builder` (or BoringLayout when `class` says so) using `params` (alignment,
 * spacing, break strategy, hyphenation, justification, line break config, fallback line spacing, include pad, indents,
 * ellipsize, max lines, text direction, use bounds for width, minimum font metrics), and publishes, through
 * [publishTextCheck]:
 *
 * `{"ms": n, "results": [{"id": sampleId, "paragraphs": [{"height": h, "lines": [[…one value per lineFields…]]}]}]}`
 *
 * with the same `lineFields` order as the recording (start, end, top, bottom, baseline, ascent, descent, left, right,
 * width, max, direction, ellipsisStart, ellipsisCount, startHyphenEdit, endHyphenEdit). A paragraph or sample that
 * fails is `{"error": "…"}` in its place. `mirror text <app> --level layout` grades it.
 */
@Composable
fun LayoutCheck() {
    LaunchedEffect(Unit) {
        val started = TimeSource.Monotonic.markNow()
        val output = try {
            val corpus = checkNotNull(fetchText("text/corpus.json")) { "text/corpus.json could not be loaded" }
            val replay = LayoutReplay()
            val results = Json.parseToJsonElement(corpus).jsonArray.map { item ->
                val sample = item.jsonObject
                val id = sample.getValue("id")
                try {
                    val paragraphs = sample.getValue("android").jsonArray.map { paragraph ->
                        try {
                            replay.measure(sample, paragraph.jsonObject)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Throwable) {
                            JsonObject(mapOf("error" to JsonPrimitive(e.toString())))
                        }
                    }
                    JsonObject(mapOf("id" to id, "paragraphs" to JsonArray(paragraphs)))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    JsonObject(mapOf("id" to id, "error" to JsonPrimitive(e.toString())))
                }
            }
            mapOf("results" to JsonArray(results))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            mapOf("results" to JsonArray(emptyList()), "error" to JsonPrimitive(e.toString()))
        }
        publishTextCheck(JsonObject(output + ("ms" to JsonPrimitive(started.elapsedNow().inWholeMilliseconds))).toString())
    }
}

private class LayoutReplay {
    private val resourceTypefaces = mutableMapOf<String, Typeface>()

    fun measure(sample: JsonObject, paragraph: JsonObject): JsonObject {
        paragraph["error"]?.let { return JsonObject(mapOf("error" to it)) }
        val paragraphStart = paragraph.int("start")
        val paragraphEnd = paragraph.int("end")
        val source = sample.string("text").orEmpty().substring(paragraphStart, paragraphEnd)
        val style = sample.getValue("style").jsonObject
        val paraStyle = sample.array("paragraphs").firstOrNull {
            val range = it.jsonObject
            range.int("start") <= paragraphStart && range.int("end") >= paragraphEnd
        }?.jsonObject?.get("style")?.jsonObject
        val params = paragraph.getValue("params").jsonObject
        val paint = makePaint(paragraph.getValue("paint").jsonObject, style["fontFamily"], sample.float("density", 1f))
        val spans = paragraph.array("spans")
        val text = if (spans.isEmpty() && paragraph["spans"] !is JsonArray) source else SpannableString(source).apply {
            for (entry in spans) {
                val span = entry.jsonObject
                setSpan(makeSpan(sample, style, paragraphStart, span), span.int("start"), span.int("end"), span.int("flags"))
            }
        }

        val width = paragraph.int("width")
        val alignment = params.string("alignment")?.let(Layout.Alignment::valueOf) ?: Layout.Alignment.ALIGN_NORMAL
        val direction = textDirection(sample, params, style, paraStyle)
        val spacingMult = params.float("spacingMultiplier", Layout.DEFAULT_LINESPACING_MULTIPLIER)
        val spacingAdd = params.float("spacingAdd", Layout.DEFAULT_LINESPACING_ADDITION)
        val includePad = params.bool("includePad", false)
        val useFallback = params.bool("fallbackLineSpacing", true)
        val ellipsize = params.string("ellipsize")?.let(TextUtils.TruncateAt::valueOf)
        val ellipsizedWidth = params.int("ellipsizedWidth", width)
        val useBoundsForWidth = params.bool("useBoundsForWidth", false)
        val shiftOverhang = params.bool("shiftDrawingOffsetForStartOverhang", false)
        val minimumFontMetrics = params.array("minimumFontMetrics").takeIf { it.isNotEmpty() }?.let { metrics ->
            Paint.FontMetrics().apply {
                top = metrics[0].jsonPrimitive.float
                ascent = metrics[1].jsonPrimitive.float
                descent = metrics[2].jsonPrimitive.float
                bottom = metrics[3].jsonPrimitive.float
                leading = metrics[4].jsonPrimitive.float
            }
        }
        val layout = when (val layoutClass = paragraph.string("class")) {
            "BoringLayout" -> {
                // Compose's BoringLayoutFactory measures eligibility with fallback spacing enabled.
                val metrics = checkNotNull(BoringLayout.isBoring(text, paint, direction, true, minimumFontMetrics, null)) {
                    "Recorded BoringLayout input requires StaticLayout"
                }
                BoringLayout(text, paint, width, alignment, spacingMult, spacingAdd, includePad,
                    useFallback, ellipsizedWidth, ellipsize, metrics, useBoundsForWidth, shiftOverhang, minimumFontMetrics)
            }
            "StaticLayout" -> {
                val leftIndents = params.intArray("leftIndents")
                val rightIndents = params.intArray("rightIndents")
                val builder = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                    .setTextDirection(direction)
                    .setAlignment(alignment)
                    .setMaxLines(params.int("maxLines", Int.MAX_VALUE))
                    .setEllipsize(ellipsize)
                    .setEllipsizedWidth(ellipsizedWidth)
                    .setLineSpacing(spacingAdd, spacingMult)
                    .setIncludePad(includePad)
                    .setBreakStrategy(params.int("breakStrategy", Layout.BREAK_STRATEGY_SIMPLE))
                    .setHyphenationFrequency(params.int("hyphenationFrequency", Layout.HYPHENATION_FREQUENCY_NONE))
                    .setIndents(leftIndents, rightIndents)
                    .setJustificationMode(params.int("justificationMode", Layout.JUSTIFICATION_MODE_NONE))
                    .setUseLineSpacingFromFallbacks(useFallback)
                params["lineBreakConfig"]?.jsonArray?.let { builder.setLineBreakConfig(lineBreakConfig(it)) }
                builder.setUseBoundsForWidth(useBoundsForWidth)
                    .setShiftDrawingOffsetForStartOverhang(shiftOverhang)
                    .setMinimumFontMetrics(minimumFontMetrics)
                    .build()
            }
            else -> error("Unknown recorded Android layout class $layoutClass")
        }

        val lines = (0 until layout.lineCount).map { line ->
            JsonArray(listOf(
                JsonPrimitive(layout.getLineStart(line)),
                JsonPrimitive(layout.getLineEnd(line)),
                JsonPrimitive(layout.getLineTop(line)),
                JsonPrimitive(layout.getLineBottom(line)),
                JsonPrimitive(layout.getLineBaseline(line)),
                JsonPrimitive(layout.getLineAscent(line)),
                JsonPrimitive(layout.getLineDescent(line)),
                finite(layout.getLineLeft(line)),
                finite(layout.getLineRight(line)),
                finite(layout.getLineWidth(line)),
                finite(layout.getLineMax(line)),
                JsonPrimitive(layout.getParagraphDirection(line)),
                JsonPrimitive(layout.getEllipsisStart(line)),
                JsonPrimitive(layout.getEllipsisCount(line)),
                JsonPrimitive(layout.getStartHyphenEdit(line)),
                JsonPrimitive(layout.getEndHyphenEdit(line)),
            ))
        }
        return JsonObject(mapOf("height" to JsonPrimitive(layout.height), "lines" to JsonArray(lines)))
    }

    private fun makePaint(record: JsonObject, family: JsonElement?, density: Float): TextPaint =
        TextPaint().apply {
            flags = record.int("flags")
            this.density = density
            textSize = record.float("textSize")
            textScaleX = record.float("textScaleX", 1f)
            textSkewX = record.float("textSkewX", 0f)
            letterSpacing = record.float("letterSpacing", 0f)
            wordSpacing = record.float("wordSpacing", 0f)
            record["hinting"]?.let { hinting = it.jsonPrimitive.int }
            record.string("locales")?.let { textLocales = LocaleList.forLanguageTags(it) }
            val face = record["typeface"] as? JsonObject
            if (face != null) {
                typeface = typeface(family, face.string("family"), face.int("weight"), face.bool("italic", false))
            }
            record.string("fontFeatureSettings")?.let { fontFeatureSettings = it }
            record.string("fontVariationSettings")?.let { setFontVariationSettings(it) }
        }

    private fun makeSpan(sample: JsonObject, style: JsonObject, paragraphStart: Int, span: JsonObject): Any {
        val fields = span.getValue("fields").jsonObject
        return when (val className = span.string("class")) {
            "androidx.compose.ui.text.android.style.LineHeightStyleSpan" -> LineHeightStyleSpan(
                fields.float("lineHeight"), fields.int("startIndex"), fields.int("endIndex"),
                fields.bool("trimFirstLineTop", false), fields.bool("trimLastLineBottom", false),
                fields.float("topRatio"),
                // Older Compose spans used a boolean for the two original modes.
                when (val mode = fields["mode"]?.jsonPrimitive?.int
                    ?: if (fields.bool("preserveMinimumHeight", false)) 1 else 0) {
                    0 -> LineHeightStyle.Mode.Fixed
                    1 -> LineHeightStyle.Mode.Minimum
                    2 -> LineHeightStyle.Mode.Tight
                    3 -> LineHeightStyle.Mode.PerLine
                    else -> error("Unknown recorded line height mode $mode")
                },
            )
            "androidx.compose.ui.text.android.style.LineHeightSpan" -> LineHeightSpan(fields.float("lineHeight"))
            "androidx.compose.ui.text.android.style.IndentationFixSpan" -> IndentationFixSpan()
            "androidx.compose.ui.text.android.style.LetterSpacingSpanPx" -> LetterSpacingSpanPx(fields.float("letterSpacing"))
            "androidx.compose.ui.text.android.style.LetterSpacingSpanEm" -> LetterSpacingSpanEm(fields.float("letterSpacing"))
            "androidx.compose.ui.text.android.style.BaselineShiftSpan" -> BaselineShiftSpan(fields.float("multiplier"))
            "androidx.compose.ui.text.android.style.SkewXSpan" -> SkewXSpan(fields.float("skewX"))
            "androidx.compose.ui.text.android.style.FontFeatureSpan" -> FontFeatureSpan(fields.string("fontFeatureSettings").orEmpty())
            "androidx.compose.ui.text.android.style.TextDecorationSpan" ->
                TextDecorationSpan(fields.bool("isUnderlineText", false), fields.bool("isStrikethroughText", false))
            "androidx.compose.ui.text.android.style.ShadowSpan" ->
                ShadowSpan(fields.int("color"), fields.float("offsetX"), fields.float("offsetY"), fields.float("radius"))
            "androidx.compose.ui.text.android.style.PlaceholderSpan" -> PlaceholderSpan(
                fields.float("width"), fields.int("widthUnit"), fields.float("height"), fields.int("heightUnit"),
                AndroidDensity(sample.float("density", 1f), sample.float("fontScale", 1f)), fields.int("verticalAlign"),
            )
            "androidx.compose.ui.text.android.style.TypefaceSpan" -> {
                val face = checkNotNull(RECORDED_TYPEFACE.matchEntire(fields.string("typeface").orEmpty())) {
                    "Missing recorded typeface for TypefaceSpan"
                }
                val start = paragraphStart + span.int("start")
                val end = paragraphStart + span.int("end")
                // The recorder flattens Typeface to weight and italic. Find the original
                // Compose span's font family at the Android span's start.
                val family = sample.array("spans").map { it.jsonObject }.lastOrNull {
                    it.int("start") <= start && it.int("end") >= end && "fontFamily" in it.getValue("style").jsonObject
                }?.getValue("style")?.jsonObject?.get("fontFamily") ?: style["fontFamily"]
                TypefaceSpan(typeface(family, null, face.groupValues[1].toInt(), face.groupValues[2].toBoolean()))
            }
            "android.text.style.AbsoluteSizeSpan" -> AbsoluteSizeSpan(fields.int("mSize"), fields.bool("mDip", false))
            "android.text.style.RelativeSizeSpan" -> RelativeSizeSpan(fields.float("mProportion"))
            "android.text.style.ScaleXSpan" -> ScaleXSpan(fields.float("mProportion"))
            "android.text.style.StyleSpan" -> StyleSpan(fields.int("mStyle"), fields.int("mFontWeightAdjustment", Int.MAX_VALUE))
            "android.text.style.ForegroundColorSpan" -> ForegroundColorSpan(fields.int("mColor"))
            "android.text.style.BackgroundColorSpan" -> BackgroundColorSpan(fields.int("mColor"))
            "android.text.style.UnderlineSpan" -> UnderlineSpan()
            "android.text.style.StrikethroughSpan" -> StrikethroughSpan()
            "android.text.style.SuperscriptSpan" -> SuperscriptSpan()
            "android.text.style.SubscriptSpan" -> SubscriptSpan()
            "android.text.style.LeadingMarginSpan\$Standard" -> LeadingMarginSpan.Standard(fields.int("mFirst"), fields.int("mRest"))
            "android.text.style.TabStopSpan\$Standard" -> TabStopSpan.Standard(fields.int("mTabOffset"))
            "android.text.style.AlignmentSpan\$Standard" -> AlignmentSpan.Standard(Layout.Alignment.valueOf(
                checkNotNull(fields.string("mAlignment")) { "Missing recorded paragraph alignment" },
            ))
            "android.text.style.LineHeightSpan\$Standard" -> AndroidLineHeightSpan.Standard(fields.int("mHeight"))
            else -> error("Unsupported recorded span $className")
        }
    }

    private fun typeface(
        family: JsonElement?, systemFamily: String?, weight: Int, italic: Boolean,
    ): Typeface {
        if (family is JsonArray && systemFamily == null) {
            val fonts = family.map { font ->
                val value = font.jsonObject
                ResourceFont(value.string("res").orEmpty(), value.int("weight"), value.string("style") == "Italic")
            }
            val styleMatches = fonts.filter { it.italic == italic }.ifEmpty { fonts }
            val selected = styleMatches.minByOrNull { weightRank(weight, it.weight) }
                ?: error("No fonts in the recorded resource family")
            val id = AppResources.fontId(selected.name)
            if (id == null && AppResources.fontId(selected.name, includeUnavailable = true) != null) {
                return Typeface.create(Typeface.DEFAULT, weight, italic)
            }
            val resource = resourceTypefaces.getOrPut(selected.name) {
                val data = checkNotNull(AppResources.recordedFontData(selected.name)) { "No font resource ${selected.name}" }
                val font = Font.Builder(ByteBuffer.allocateDirect(data.size).put(data).rewind()).build()
                val fontFamily = FontFamily.Builder(font).build()
                val fontStyle = if (selected.italic) FontStyle.FONT_SLANT_ITALIC else FontStyle.FONT_SLANT_UPRIGHT
                Typeface.CustomFallbackBuilder(fontFamily).setStyle(FontStyle(selected.weight, fontStyle)).build()
            }
            return if (selected.weight == weight && selected.italic == italic) resource else Typeface.create(resource, weight, italic)
        }
        val name = systemFamily ?: (family as? JsonPrimitive)?.contentOrNull
        val base = if (name == null || name == "Default") Typeface.DEFAULT else Typeface.create(name, Typeface.NORMAL)
        return Typeface.create(base, weight, italic)
    }

    private data class ResourceFont(val name: String, val weight: Int, val italic: Boolean)

    private fun weightRank(requested: Int, candidate: Int): Int = when {
        requested < 400 -> if (candidate <= requested) requested - candidate else 1000 + candidate - requested
        requested > 500 -> if (candidate >= requested) candidate - requested else 1000 + requested - candidate
        candidate in requested..500 -> candidate - requested
        candidate < requested -> 1000 + requested - candidate
        else -> 2000 + candidate - requested
    }
}

private val RECORDED_TYPEFACE = Regex("""Typeface\(weight=(\d+), italic=(true|false)\)""")

private fun textDirection(
    sample: JsonObject, params: JsonObject, style: JsonObject, paraStyle: JsonObject?,
): TextDirectionHeuristic = when (params.string("textDirection")) {
    "TextDirectionHeuristicLocale", "LOCALE" -> TextDirectionHeuristics.LOCALE
    "LTR" -> TextDirectionHeuristics.LTR
    "RTL" -> TextDirectionHeuristics.RTL
    "FIRSTSTRONG_LTR" -> TextDirectionHeuristics.FIRSTSTRONG_LTR
    "FIRSTSTRONG_RTL" -> TextDirectionHeuristics.FIRSTSTRONG_RTL
    "ANYRTL_LTR" -> TextDirectionHeuristics.ANYRTL_LTR
    // Android records the same Java implementation class for multiple heuristics.
    else -> when (paraStyle?.string("textDirection") ?: style.string("textDirection")) {
        "Ltr" -> TextDirectionHeuristics.LTR
        "Rtl" -> TextDirectionHeuristics.RTL
        "ContentOrLtr" -> TextDirectionHeuristics.FIRSTSTRONG_LTR
        "ContentOrRtl" -> TextDirectionHeuristics.FIRSTSTRONG_RTL
        "Content", "Unspecified", null -> {
            val tag = style.array("localeList").firstOrNull() ?: sample.array("locales").firstOrNull()
            val locale = Locale.forLanguageTag(tag?.jsonPrimitive?.contentOrNull ?: "en")
            if (TextUtils.getLayoutDirectionFromLocale(locale) == 1) TextDirectionHeuristics.FIRSTSTRONG_RTL
            else TextDirectionHeuristics.FIRSTSTRONG_LTR
        }
        else -> error("Unknown recorded Compose text direction")
    }
}

private fun lineBreakConfig(values: JsonArray): LineBreakConfig {
    val builder = LineBreakConfig.Builder()
    values.getOrNull(0)?.let { builder.setLineBreakStyle(it.jsonPrimitive.int) }
    values.getOrNull(1)?.let { builder.setLineBreakWordStyle(it.jsonPrimitive.int) }
    values.getOrNull(2)?.let { builder.setHyphenation(it.jsonPrimitive.int) }
    return builder.build()
}

private fun finite(value: Float) = if (value.isFinite()) JsonPrimitive(value) else JsonNull
private fun JsonObject.string(key: String): String? = get(key)?.jsonPrimitive?.contentOrNull
private fun JsonObject.int(key: String): Int = getValue(key).jsonPrimitive.int
private fun JsonObject.int(key: String, default: Int): Int = get(key)?.jsonPrimitive?.int ?: default
private fun JsonObject.float(key: String): Float = getValue(key).jsonPrimitive.float
private fun JsonObject.float(key: String, default: Float): Float = get(key)?.jsonPrimitive?.float ?: default
private fun JsonObject.bool(key: String, default: Boolean): Boolean = get(key)?.jsonPrimitive?.boolean ?: default
private fun JsonObject.array(key: String): JsonArray = get(key) as? JsonArray ?: JsonArray(emptyList())
private fun JsonObject.intArray(key: String): IntArray? =
    (get(key) as? JsonArray)?.map { it.jsonPrimitive.int }?.toIntArray()
