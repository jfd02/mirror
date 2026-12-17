package mirror.live

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.MultiParagraph
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.MultiParagraphIntrinsics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextLayoutInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import mirror.text.TextPlatform
import mirror.text.TextSample
import kotlinx.browser.document
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import kotlin.time.TimeSource

/**
 * `?textcheck`: lays out every sample in text/corpus.json (recorded on the JVM by `mirror render --text`) with this
 * build's text stack and publishes the measurements as `window.__textcheck` for `mirror text` to compare. Runs inside
 * the same composition setup as a preview, so fonts, fallbacks and the text backend are the ones previews get.
 */
@Composable
fun TextCheck(androidText: Boolean) {
    val resolver = LocalFontFamilyResolver.current
    LaunchedEffect(Unit) {
        if (!androidText) AppResources.fallbackFonts().forEach { resolver.preload(FontFamily(it)) }
        val corpus = fetchText("text/corpus.json")?.let { toValue(Json.parseToJsonElement(it)) } as? List<*> ?: emptyList<Any?>()
        val fonts = coroutineScope {
            assetFontPaths(corpus).distinct().map { name ->
                async { fetchBytes(name.removePrefix(TextSample.ASSET_FONT_PREFIX))?.let { name to it } }
            }.toList().awaitAll().filterNotNull().toMap()
        }
        val platform = BrowserTextPlatform(fonts)
        val started = TimeSource.Monotonic.markNow()
        val results = corpus.map { item ->
            @Suppress("UNCHECKED_CAST")
            val sample = item as Map<String, Any?>
            val id = sample["id"]
            runCatching {
                val density = AndroidDensity(
                    (sample["density"] as Number).toFloat(),
                    (sample["fontScale"] as Number).toFloat(),
                    softWrap = sample["softWrap"] as? Boolean ?: true,
                    includeFontPadding = (sample["style"] as? Map<*, *>)?.get("includeFontPadding") == true,
                )
                val paragraph = TextSample.layout(sample, platform, resolver, density)
                mapOf("id" to id) + TextSample.results(paragraph, (sample["text"] as String).length, platform)
            }.getOrElse { mapOf("id" to id, "error" to it.toString()) }
        }
        val out = mapOf("ms" to started.elapsedNow().inWholeMilliseconds, "results" to results)
        publishTextCheck(toJson(out).toString())
    }
}

/** Hands a check page's results to `mirror text` and marks the page done. */
fun publishTextCheck(json: String) {
    publish(json)
    document.body?.setAttribute("data-ready", "true")
}

private fun assetFontPaths(value: Any?): Sequence<String> = when (value) {
    is List<*> -> value.asSequence().flatMap(::assetFontPaths)
    is Map<*, *> -> sequenceOf((value["res"] as? String)?.takeIf { it.startsWith(TextSample.ASSET_FONT_PREFIX) })
        .filterNotNull() + value.values.asSequence().flatMap(::assetFontPaths)
    else -> emptySequence()
}

private class BrowserTextPlatform(private val assetFonts: Map<String, ByteArray>) : TextPlatform {
    @OptIn(ExperimentalTextApi::class)
    override fun resourceFont(name: String, weight: FontWeight, style: FontStyle, variations: Map<String, Float>): Font? {
        val settings = variations.map { (axis, value) -> FontVariation.Setting(axis, value) }
        if (name.startsWith(TextSample.ASSET_FONT_PREFIX)) {
            val bytes = AppResources.assetFontData(name) ?: assetFonts[name] ?: return null
            return androidx.compose.ui.text.platform.Font(name, bytes, weight, style,
                variationSettings = FontVariation.Settings(*settings.toTypedArray()))
        }
        val id = AppResources.fontId(name, includeUnavailable = true) ?: return null
        if (variations.isEmpty()) return androidx.compose.ui.text.font.Font(id, weight, style)
        return androidx.compose.ui.text.font.Font(id, weight, style, variationSettings = FontVariation.Settings(*settings.toTypedArray()))
    }

    override fun resourceName(font: Font): String? = null

    // Compose Multiplatform has no includeFontPadding; Compose on Android defaults it to false, as the browser lays out.
    override fun platformStyle(includeFontPadding: Boolean): PlatformTextStyle? = null

    override fun includeFontPadding(style: TextStyle): Boolean? = null

    override fun defaultLocales(input: TextLayoutInput): LocaleList = input.defaultLocaleList

    override fun lineHeightAlignmentRatio(alignment: LineHeightStyle.Alignment): Float = alignment.topRatio

    override fun lineHeightMode(style: LineHeightStyle): String = style.mode.toString()

    override fun lineHeightStyle(alignment: Float, trim: LineHeightStyle.Trim, mode: String): LineHeightStyle {
        val modes = listOf(LineHeightStyle.Mode.Fixed, LineHeightStyle.Mode.Minimum, LineHeightStyle.Mode.Tight, LineHeightStyle.Mode.PerLine)
        val namedMode = modes.firstOrNull { it.toString() == mode } ?: error("Unknown line-height mode $mode")
        return LineHeightStyle(LineHeightStyle.Alignment(alignment), trim, namedMode)
    }

    override fun paragraphIntrinsics(
        text: AnnotatedString, style: TextStyle, density: Density, resolver: FontFamily.Resolver,
        softWrap: Boolean, locales: LocaleList,
    ): MultiParagraphIntrinsics = MultiParagraphIntrinsics(text, style, emptyList(), density, resolver, softWrap, locales)

    override fun paragraph(intrinsics: MultiParagraphIntrinsics, constraints: Constraints, maxLines: Int, overflow: String): MultiParagraph {
        val overflows = listOf(TextOverflow.Clip, TextOverflow.Ellipsis, TextOverflow.Visible, TextOverflow.StartEllipsis, TextOverflow.MiddleEllipsis)
        val namedOverflow = overflows.firstOrNull { it.toString() == overflow } ?: error("Unknown text overflow $overflow")
        return MultiParagraph(intrinsics, constraints, maxLines = maxLines, overflow = namedOverflow)
    }

    override fun lineBaseline(paragraph: MultiParagraph, line: Int): Float = paragraph.getLineBaseline(line)
}

private fun toValue(e: JsonElement): Any? = when (e) {
    is JsonNull -> null
    is JsonObject -> e.mapValues { toValue(it.value) }
    is JsonArray -> e.map(::toValue)
    is JsonPrimitive -> when {
        e.isString -> e.content
        e.booleanOrNull != null -> e.booleanOrNull
        e.longOrNull != null -> e.longOrNull!!.toInt()
        else -> e.doubleOrNull
    }
}

private fun toJson(v: Any?): JsonElement = when (v) {
    null -> JsonNull
    is Map<*, *> -> JsonObject(v.entries.associate { it.key.toString() to toJson(it.value) })
    is List<*> -> JsonArray(v.map(::toJson))
    is Boolean -> JsonPrimitive(v)
    is Float -> if (v.isNaN() || v.isInfinite()) JsonNull else JsonPrimitive(v)
    is Double -> if (v.isNaN() || v.isInfinite()) JsonNull else JsonPrimitive(v)
    is Number -> JsonPrimitive(v)
    else -> JsonPrimitive(v.toString())
}

private fun publish(json: String): Unit = js("{ window.__textcheck = json; }")
