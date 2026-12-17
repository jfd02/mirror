package mirror.render

import android.content.res.Resources
import android.graphics.text.TextRunShaper
import android.text.Layout
import android.text.Spanned
import android.text.style.MetricAffectingSpan
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.MultiParagraph
import androidx.compose.ui.text.MultiParagraphIntrinsics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextLayoutInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.AndroidFont
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.ResourceFont
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import mirror.text.TextPlatform
import mirror.text.TextSample
import java.io.File
import java.util.Collections
import java.util.IdentityHashMap

/**
 * Records every text layout in a render as a sample for `mirror text`, which replays the samples in the browser and
 * compares. Each sample carries Compose's measurements and, beneath them, Android's own: the StaticLayout lines, the
 * paint and layout settings it ran with, and the glyphs its shaper produced, so translated layers can be checked one
 * at a time. Written to `<out>/../text/samples/<preview id>.json` when `canvas.text` is set.
 */
class TextRecorder(private val resources: Resources, private val packageName: String) : TextPlatform {

    @OptIn(ExperimentalTextApi::class)
    override fun resourceFont(name: String, weight: FontWeight, style: FontStyle, variations: Map<String, Float>): Font? {
        val settings = variations.map { (axis, value) -> FontVariation.Setting(axis, value) }
        if (name.startsWith(TextSample.ASSET_FONT_PREFIX)) {
            val path = name.removePrefix(TextSample.ASSET_FONT_PREFIX)
            if (variations.isEmpty()) return androidx.compose.ui.text.font.Font(path, resources.assets, weight, style)
            return androidx.compose.ui.text.font.Font(path, resources.assets, weight, style, FontVariation.Settings(*settings.toTypedArray()))
        }
        val id = resources.getIdentifier(name, "font", packageName)
        if (id == 0) return null
        if (variations.isEmpty()) return androidx.compose.ui.text.font.Font(id, weight, style)
        return androidx.compose.ui.text.font.Font(id, weight, style, variationSettings = FontVariation.Settings(*settings.toTypedArray()))
    }

    override fun resourceName(font: Font): String? {
        if (font is ResourceFont) return runCatching { resources.getResourceEntryName(font.resId) }.getOrNull()
        if (font.javaClass.name != "androidx.compose.ui.text.font.AndroidAssetFont") return null
        val path = runCatching { assetFontPath?.invoke(font) as? String }.getOrNull()
        return path?.let { TextSample.ASSET_FONT_PREFIX + it }
    }

    @OptIn(ExperimentalTextApi::class)
    override fun resourceVariations(font: Font, density: Density): Map<String, Float> {
        val settings = when (font) {
            is ResourceFont -> font.variationSettings
            is AndroidFont -> font.variationSettings
            else -> return emptyMap()
        }
        return settings.settings.associate { it.axisName to it.toVariationValue(density) }
    }

    // Play Services is absent in the reference runtime. The sample's JVM replay still checks
    // that omitting a download leaves the measured layout unchanged.
    override fun canOmitFont(font: Font): Boolean =
        font.javaClass.packageName == "androidx.compose.ui.text.googlefonts"

    override fun platformStyle(includeFontPadding: Boolean): PlatformTextStyle? = PlatformTextStyle(includeFontPadding)

    override fun includeFontPadding(style: TextStyle): Boolean? = style.platformStyle?.paragraphStyle?.includeFontPadding

    override fun defaultLocales(input: TextLayoutInput): LocaleList =
        defaultLocalesGetter?.invoke(input) as? LocaleList ?: LocaleList.current

    override fun lineHeightAlignmentRatio(alignment: LineHeightStyle.Alignment): Float = alignmentRatioField.getFloat(alignment)

    override fun lineHeightMode(style: LineHeightStyle): String {
        val mode = lineHeightModeGetter?.invoke(style) as? Int ?: return TextSample.FIXED_LINE_HEIGHT_MODE
        return lineHeightModes.entries.single { it.value == mode }.key
    }

    override fun lineHeightStyle(alignment: Float, trim: LineHeightStyle.Trim, mode: String): LineHeightStyle {
        val constructor = lineHeightStyleConstructor ?: return LineHeightStyle(LineHeightStyle.Alignment(alignment), trim)
        val value = lineHeightModes[mode] ?: error("Unknown line-height mode $mode")
        return constructor.newInstance(alignment, trimUnbox.invoke(trim), value, null)
    }

    override fun paragraphIntrinsics(
        text: AnnotatedString, style: TextStyle, density: Density, resolver: FontFamily.Resolver,
        softWrap: Boolean, locales: LocaleList,
    ): MultiParagraphIntrinsics {
        val constructor = intrinsicsConstructor
            ?: return MultiParagraphIntrinsics(text, style, emptyList(), density, resolver)
        val arguments = arrayOf(text, style, emptyList<Any>(), density, resolver, softWrap, locales)
        return constructor.newInstance(*arguments.copyOf(constructor.parameterCount))
    }

    override fun paragraph(intrinsics: MultiParagraphIntrinsics, constraints: Constraints, maxLines: Int, overflow: String): MultiParagraph {
        val direction = textOverflows[overflow] ?: error("Unknown text overflow $overflow")
        val value = if (paragraphConstructor.parameterTypes[3] == Boolean::class.javaPrimitiveType) {
            direction == textOverflows.getValue("Ellipsis")
        } else direction
        return paragraphConstructor.newInstance(intrinsics, constraintsUnbox.invoke(constraints), maxLines, value, null)
    }

    override fun lineBaseline(paragraph: MultiParagraph, line: Int): Float {
        lineBaselineGetter?.let { return it.invoke(paragraph, line) as Float }
        // Older MultiParagraph exposes baselines only through each Android paragraph's TextLayout.
        val info = (field(paragraph, "paragraphInfoList") as List<*>).filterNotNull().first {
            line < field(it, "endLineIndex") as Int
        }
        val layout = field(checkNotNull(field(info, "paragraph")), "layout")!!
        val localLine = line - (field(info, "startLineIndex") as Int)
        val baseline = layout.javaClass.getMethod("getLineBaseline", Int::class.javaPrimitiveType)
        return (field(info, "top") as Float) + (baseline.invoke(layout, localLine) as Float)
    }

    fun record(entry: Entry, roots: List<SemanticsNode>) {
        val seen = Collections.newSetFromMap(IdentityHashMap<TextLayoutResult, Boolean>())
        val samples = ArrayList<Map<String, Any?>>()
        fun visit(node: SemanticsNode) {
            val results = ArrayList<TextLayoutResult>()
            runCatching { node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results) }
            results.firstOrNull()?.takeIf { seen.add(it) && it.layoutInput.text.isNotEmpty() }?.let { result ->
                samples += sample(result, "${entry.id}#${samples.size}")
            }
            node.children.forEach(::visit)
        }
        roots.forEach(::visit)
        val f = File(Settings.textSamples, "${entry.id}.json")
        Settings.textSamples.mkdirs()
        f.writeText(Json.encodePrecise(mapOf("preview" to entry.id, "samples" to samples)))
    }

    private fun sample(result: TextLayoutResult, id: String): Map<String, Any?> {
        val input = result.layoutInput
        val sample = TextSample.encode(input, result.multiParagraph, this)
        val compose = TextSample.results(result.multiParagraph, input.text.length, this)
        // Self-check: the sample must lay out exactly as the original did, or it lost something on the way.
        val replay = runCatching {
            val again = TextSample.layout(sample, this, input.fontFamilyResolver, input.density)
            firstDifference(compose, TextSample.results(again, input.text.length, this)) ?: "same"
        }.getOrElse { "error: $it" }
        return linkedMapOf("id" to id) + sample + mapOf(
            "replay" to replay,
            "compose" to compose,
            "android" to runCatching { android(result.multiParagraph) }.getOrElse { listOf(mapOf("error" to it.toString())) },
        )
    }

    private fun firstDifference(a: Any?, b: Any?, path: String = ""): String? = when {
        a is Map<*, *> && b is Map<*, *> -> (a.keys + b.keys).firstNotNullOfOrNull { k -> firstDifference(a[k], b[k], "$path.$k") }
        a is List<*> && b is List<*> ->
            if (a.size != b.size) "$path: ${a.size} vs ${b.size} items"
            else a.indices.firstNotNullOfOrNull { firstDifference(a[it], b[it], "$path[$it]") }
        a is Float && b is Float -> if (a == b || (a.isNaN() && b.isNaN())) null else "$path: $a vs $b"
        else -> if (a == b) null else "$path: $a vs $b"
    }

    // ---- Android's layer, reached through Compose's internals ----

    private fun android(mp: MultiParagraph): List<Map<String, Any?>> =
        (field(mp, "paragraphInfoList") as List<*>).map { info ->
            val paragraph = field(info!!, "paragraph")
            val textLayout = field(paragraph!!, "layout")
            val layout = field(textLayout!!, "layout") as Layout
            linkedMapOf(
                "start" to field(info, "startIndex"),
                "end" to field(info, "endIndex"),
                "top" to field(info, "top"),
            ) + layout(layout)
        }

    private fun layout(layout: Layout): Map<String, Any?> {
        val text = layout.text
        val lines = (0 until layout.lineCount).map { i ->
            listOf(
                layout.getLineStart(i), layout.getLineEnd(i), layout.getLineTop(i), layout.getLineBottom(i),
                layout.getLineBaseline(i), layout.getLineAscent(i), layout.getLineDescent(i),
                layout.getLineLeft(i), layout.getLineRight(i), layout.getLineWidth(i), layout.getLineMax(i),
                layout.getParagraphDirection(i), layout.getEllipsisStart(i), layout.getEllipsisCount(i),
                call(layout, "getStartHyphenEdit", i), call(layout, "getEndHyphenEdit", i),
            )
        }
        return linkedMapOf(
            "class" to layout.javaClass.simpleName,
            "width" to layout.width,
            "height" to layout.height,
            "paint" to paint(layout.paint),
            "params" to linkedMapOf(
                "alignment" to layout.alignment?.name,
                "spacingMultiplier" to layout.spacingMultiplier,
                "spacingAdd" to layout.spacingAdd,
                "breakStrategy" to call(layout, "getBreakStrategy"),
                "hyphenationFrequency" to call(layout, "getHyphenationFrequency"),
                "justificationMode" to call(layout, "getJustificationMode"),
                "fallbackLineSpacing" to call(layout, "isFallbackLineSpacingEnabled"),
                "lineBreakConfig" to call(layout, "getLineBreakConfig")?.let { c ->
                    listOf(call(c, "getLineBreakStyle"), call(c, "getLineBreakWordStyle"), call(c, "getHyphenation"))
                },
                "useBoundsForWidth" to call(layout, "getUseBoundsForWidth"),
                "ellipsize" to call(layout, "getEllipsize")?.toString(),
                "ellipsizedWidth" to call(layout, "getEllipsizedWidth"),
                "maxLines" to call(layout, "getMaxLines"),
                "textDirection" to call(layout, "getTextDirectionHeuristic")?.javaClass?.simpleName,
                "includePad" to call(layout, "isFontPaddingIncluded"),
                "leftIndents" to (call(layout, "getLeftIndents") as? IntArray)?.toList(),
                "rightIndents" to (call(layout, "getRightIndents") as? IntArray)?.toList(),
                "minimumFontMetrics" to call(layout, "getMinimumFontMetrics")?.let { m ->
                    m as android.graphics.Paint.FontMetrics
                    listOf(m.top, m.ascent, m.descent, m.bottom, m.leading)
                },
                "shiftDrawingOffsetForStartOverhang" to call(layout, "getShiftDrawingOffsetForStartOverhang"),
            ).filterValues { it != null },
            "spans" to spans(text),
            "lineFields" to LINE_FIELDS,
            "lines" to lines,
            "glyphs" to (0 until layout.lineCount).map { i -> glyphs(layout, text, i) },
        )
    }

    private fun paint(p: android.text.TextPaint): Map<String, Any?> = linkedMapOf(
        "textSize" to p.textSize,
        "textScaleX" to p.textScaleX,
        "textSkewX" to p.textSkewX,
        "letterSpacing" to p.letterSpacing,
        "wordSpacing" to p.wordSpacing,
        "fontFeatureSettings" to p.fontFeatureSettings,
        "fontVariationSettings" to p.fontVariationSettings,
        "flags" to p.flags,
        "hinting" to p.hinting,
        "locales" to p.textLocales.toLanguageTags(),
        "typeface" to p.typeface?.let { t ->
            linkedMapOf("weight" to t.weight, "italic" to t.isItalic, "family" to call(t, "getSystemFontFamilyName"))
        },
    ).filterValues { it != null }

    /** The glyphs Android's shaper gives a line, for lines in one style and one direction; null otherwise. */
    private fun glyphs(layout: Layout, text: CharSequence, line: Int): Map<String, Any?>? {
        val start = layout.getLineStart(line)
        val end = layout.getLineVisibleEnd(line)
        if (end <= start) return null
        if (text is Spanned && text.getSpans(start, end, MetricAffectingSpan::class.java).isNotEmpty()) return null
        if (layout.getParagraphDirection(line) != Layout.DIR_LEFT_TO_RIGHT || (0 until end - start).any { layout.isRtlCharAt(start + it) }) return null
        val shaped = TextRunShaper.shapeTextRun(text, start, end - start, start, end - start, 0f, 0f, false, layout.paint)
        val fonts = ArrayList<String>()
        val glyphs = (0 until shaped.glyphCount()).map { g ->
            val font = shaped.getFont(g)
            val name = "${font.file?.name ?: "buffer"}#${font.ttcIndex} ${font.style.weight}${if (font.style.slant != 0) "i" else ""}"
            var fi = fonts.indexOf(name)
            if (fi < 0) { fonts += name; fi = fonts.size - 1 }
            listOf(shaped.getGlyphId(g), shaped.getGlyphX(g), shaped.getGlyphY(g), fi)
        }
        return linkedMapOf("start" to start, "end" to end, "advance" to shaped.advance, "fonts" to fonts, "glyphs" to glyphs)
    }

    /** Every span on the layout's text: class, range, and its fields' values (so a span can be rebuilt). */
    private fun spans(text: CharSequence): List<Map<String, Any?>>? {
        if (text !is Spanned) return null
        return text.getSpans(0, text.length, Any::class.java).map { span ->
            val fields = linkedMapOf<String, Any?>()
            var c: Class<*>? = span.javaClass
            while (c != null && c != Any::class.java) {
                for (f in c.declaredFields) {
                    if (java.lang.reflect.Modifier.isStatic(f.modifiers)) continue
                    f.isAccessible = true
                    val v = runCatching { f.get(span) }.getOrNull()
                    fields[f.name] = when (v) {
                        null, is Number, is Boolean, is String -> v
                        is IntArray -> v.toList()
                        is FloatArray -> v.toList()
                        is android.graphics.Typeface -> "Typeface(weight=${v.weight}, italic=${v.isItalic})"
                        else -> v.javaClass.name
                    }
                }
                c = c.superclass
            }
            linkedMapOf(
                "class" to span.javaClass.name, "start" to text.getSpanStart(span), "end" to text.getSpanEnd(span),
                "flags" to text.getSpanFlags(span), "fields" to fields,
            )
        }
    }

    private fun field(target: Any, name: String): Any? {
        var c: Class<*>? = target.javaClass
        while (c != null) {
            runCatching { return c.getDeclaredField(name).apply { isAccessible = true }.get(target) }
            c = c.superclass
        }
        error("No field $name on ${target.javaClass.name}")
    }

    private fun call(target: Any, method: String): Any? =
        runCatching { target.javaClass.getMethod(method).invoke(target) }.getOrNull()

    /** A hidden one-int-argument getter (Layout's hyphen edits are @hide). */
    private fun call(target: Any, method: String, arg: Int): Any? = runCatching {
        var c: Class<*>? = target.javaClass
        while (c != null) {
            c.declaredMethods.firstOrNull { it.name == method && it.parameterCount == 1 }?.let {
                it.isAccessible = true
                return@runCatching it.invoke(target, arg)
            }
            c = c.superclass
        }
        null
    }.getOrNull()

    companion object {
        // Compose Multiplatform fonts are AndroidAssetFont instances in the reference renderer.
        private val assetFontPath = runCatching {
            Class.forName("androidx.compose.ui.text.font.AndroidAssetFont").getMethod("getPath")
        }.getOrNull()
        // Use the app's Compose version. Older text artifacts have fewer layout inputs and keep
        // the alignment ratio internal, even though it is stored in the same JVM value class.
        private val defaultLocalesGetter = TextLayoutInput::class.java.methods.singleOrNull { it.name == "getDefaultLocaleList" }
        private val alignmentRatioField = LineHeightStyle.Alignment::class.java.getDeclaredField("topRatio").apply { isAccessible = true }
        private val intrinsicsConstructor = MultiParagraphIntrinsics::class.java.constructors
            .filter { it.parameterTypes.getOrNull(5) == java.lang.Boolean.TYPE && it.parameterCount in 6..7 }
            .maxByOrNull { it.parameterCount }
            ?.let { constructor -> MultiParagraphIntrinsics::class.java.getConstructor(*constructor.parameterTypes) }
        private val lineHeightModeGetter = LineHeightStyle::class.java.methods.singleOrNull { it.name.startsWith("getMode-") }
        private val lineHeightStyleConstructor = LineHeightStyle::class.java.constructors
            .singleOrNull { it.parameterCount == 4 }?.let { LineHeightStyle::class.java.getConstructor(*it.parameterTypes) }
        private val lineHeightModes by lazy {
            valueClassOptions(Class.forName("androidx.compose.ui.text.style.LineHeightStyle\$Mode"))
                .mapKeys { TextSample.lineHeightModeName(it.key) }
        }
        private val textOverflows by lazy { valueClassOptions(TextOverflow::class.java) }
        private val trimUnbox by lazy { LineHeightStyle.Trim::class.java.getMethod("unbox-impl") }
        private val constraintsUnbox by lazy { Constraints::class.java.getMethod("unbox-impl") }
        private val paragraphConstructor by lazy {
            val constructors = MultiParagraph::class.java.constructors.filter {
                it.parameterCount == 5 && it.parameterTypes[0] == MultiParagraphIntrinsics::class.java &&
                    it.parameterTypes[1] == Long::class.javaPrimitiveType
            }
            val constructor = constructors.firstOrNull { it.parameterTypes[3] == Int::class.javaPrimitiveType }
                ?: constructors.single()
            MultiParagraph::class.java.getConstructor(*constructor.parameterTypes)
        }
        private val lineBaselineGetter = MultiParagraph::class.java.methods.singleOrNull { it.name == "getLineBaseline" }

        // A Compose value class exposes its named instances as mangled primitive getters on the JVM.
        private fun valueClassOptions(type: Class<*>): Map<String, Int> {
            val companion = type.getField("Companion").get(null)
            val toString = type.getMethod("toString-impl", Int::class.javaPrimitiveType)
            return companion.javaClass.methods.filter {
                it.name.startsWith("get") && '-' in it.name && it.parameterCount == 0 && it.returnType == Int::class.javaPrimitiveType
            }.associate { getter ->
                val value = getter.invoke(companion) as Int
                toString.invoke(null, value) as String to value
            }
        }

        val LINE_FIELDS = listOf(
            "start", "end", "top", "bottom", "baseline", "ascent", "descent", "left", "right", "width", "max",
            "direction", "ellipsisStart", "ellipsisCount", "startHyphenEdit", "endHyphenEdit",
        )
    }
}
