package mirror.live.check

import android.app.compat.CompatChanges
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily
import android.graphics.fonts.FontFileUtil
import android.graphics.fonts.FontStyle
import android.graphics.fonts.FontVariationAxis
import android.graphics.text.TextRunShaper
import android.os.LocaleList
import android.text.TextPaint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import mirror.live.AppResources
import mirror.live.SystemFiles
import mirror.live.fetchBytes
import mirror.live.fetchText
import mirror.live.publishTextCheck
import java.nio.ByteBuffer
import kotlinx.serialization.json.*
import kotlin.math.abs
import kotlin.math.round
import kotlin.time.TimeSource

/**
 * `?textcheck=glyphs` replays the JVM's visible UTF-16 runs from `text/corpus.json` and publishes
 * `{ms, results: [{id, paragraphs: [{glyphs: [null | {start, end, advance, fonts, glyphs}]}]}]}`.
 * Each glyph is `[id, x, y, fontIndex]`, with fonts named `file#ttc weight[i]`.
 * A failed sample or paragraph publishes an `error` in its place.
 */
@Composable
fun GlyphCheck() {
    LaunchedEffect(Unit) {
        val started = TimeSource.Monotonic.markNow()
        val results = runCatching {
            val corpus = Json.parseToJsonElement(checkNotNull(fetchText("text/corpus.json"))).jsonArray
            fetchText("text/target-sdk.txt")?.trim()?.toIntOrNull()?.let {
                CompatChanges.targetSdkVersion = it
            }
            SystemFiles.load()
            val resourceFonts = fetchText("text/fonts.json")?.let { Json.parseToJsonElement(it).jsonObject }
                .orEmpty().mapNotNull { (name, path) -> fetchBytes(path.jsonPrimitive.content)?.let { name to it } }.toMap()
            val paint = TextPaint()
            val fonts = ReplayFonts(resourceFonts)
            val samples = try {
                JsonArray(corpus.map { replaySample(it.jsonObject, paint, fonts) })
            } finally {
                paint.releaseNativeObject()
            }
            buildJsonObject {
                put("ms", started.elapsedNow().inWholeMilliseconds)
                put("results", samples)
            }
        }.getOrElse { errorResult(it) }
        publishTextCheck(results.toString())
    }
}

private fun replaySample(sample: JsonObject, paint: TextPaint, fonts: ReplayFonts): JsonObject = buildJsonObject {
    put("id", sample.getValue("id"))
    runCatching {
        val text = sample.string("text") ?: error("Missing sample text")
        val style = sample["style"] as? JsonObject ?: JsonObject(emptyMap())
        val paragraphs = sample["android"] as? JsonArray ?: JsonArray(emptyList())
        put("paragraphs", JsonArray(paragraphs.map { paragraph ->
            runCatching { replayParagraph(sample, style, text, paragraph.jsonObject, paint, fonts) }
                .getOrElse(::errorResult)
        }))
    }.onFailure { put("error", it.toString()) }
}

private fun replayParagraph(sample: JsonObject, style: JsonObject, text: String, paragraph: JsonObject,
    paint: TextPaint, fonts: ReplayFonts): JsonObject {
    paint.configure(sample, style, paragraph.getValue("paint").jsonObject, fonts)
    val visible = text.substring(paragraph.int("start"), paragraph.int("end")).toCharArray()
    (paragraph["glyphEllipses"] as? JsonArray)?.forEach { ellipsis ->
        val (start, count) = ellipsis.jsonArray.map { it.jsonPrimitive.int }
        visible[start] = '\u2026'
        visible.fill('\uFEFF', start + 1, start + count)
    }
    val content = visible.concatToString()
    val glyphLines = paragraph["glyphLines"] as? JsonArray ?: JsonArray(emptyList())
    return buildJsonObject {
        put("glyphs", JsonArray(glyphLines.map { line ->
            if (line == JsonNull) JsonNull else shapeLine(content, line.jsonArray, paint)
        }))
    }
}

private fun shapeLine(text: String, range: JsonArray, paint: TextPaint): JsonObject {
    val start = range[0].jsonPrimitive.int
    val end = range[1].jsonPrimitive.int
    val count = end - start
    val shaped = TextRunShaper.shapeTextRun(text, start, count, start, count, 0f, 0f, false, paint)
    val fonts = LinkedHashMap<Long, Int>()
    val names = ArrayList<String>()
    try {
        return buildJsonObject {
            put("start", start)
            put("end", end)
            put("advance", shaped.advance)
            put("glyphs", buildJsonArray {
                for (i in 0 until shaped.glyphCount()) {
                    val font = shaped.getFont(i)
                    val index = fonts.getOrPut(font.nativePtr) {
                        names += fontIdentity(font)
                        fonts.size
                    }
                    add(buildJsonArray {
                        add(shaped.getGlyphId(i))
                        add(shaped.getGlyphX(i))
                        add(shaped.getGlyphY(i))
                        add(index)
                    })
                }
            })
            put("fonts", buildJsonArray { names.forEach { add(it) } })
        }
    } finally {
        shaped.release()
    }
}

private val tracking = Regex("(-?[\\d.]+)(sp|em)")

private fun TextPaint.configure(sample: JsonObject, style: JsonObject, recorded: JsonObject, fonts: ReplayFonts) {
    val size = recorded.float("textSize", 0f)
    val face = recorded["typeface"] as? JsonObject ?: JsonObject(emptyMap())
    val spacing = recorded.float("letterSpacing", 0f)
    val roundedSpacing = recorded["letterSpacing"]?.jsonPrimitive?.doubleOrNull?.times(1000)
        ?.let { abs(it - round(it)) < 1e-8 } == true
    val originalSpacing = tracking.matchEntire(style.string("letterSpacing").orEmpty())?.destructured
        ?.let { (number, unit) ->
            val value = number.toFloat()
            if (unit == "em") value else value * sample.float("density", 1f) * sample.float("fontScale", 1f) / size
        }
    textSize = size
    textScaleX = recorded.float("textScaleX", 1f)
    textSkewX = recorded.float("textSkewX", 0f)
    // Older captures rounded Paint letter spacing to three decimal places.
    letterSpacing = originalSpacing?.takeIf { roundedSpacing && abs(it - spacing) <= 0.0005001f } ?: spacing
    wordSpacing = recorded.float("wordSpacing", 0f)
    flags = recorded.int("flags")
    hinting = recorded.int("hinting", 1)
    density = sample.float("density", 1f)
    textLocales = LocaleList.forLanguageTags(recorded.string("locales").orEmpty())
    fontFeatureSettings = recorded.string("fontFeatureSettings")
    fontVariationSettings = null
    typeface = fonts.typeface(style, face)
    fontVariationSettings = recorded.string("fontVariationSettings")
}

private class ReplayFonts(private val supplemental: Map<String, ByteArray>) {
    private data class ResourceFont(val name: String, val weight: Int, val slant: Int, val axes: String? = null)
    private data class TypefaceKey(val resources: List<ResourceFont>, val system: String?, val weight: Int, val italic: Boolean)
    private val buffers = HashMap<String, ByteBuffer>()
    private val supportedAxes = HashMap<String, Set<Int>>()
    private val resourceFamilies = HashMap<List<ResourceFont>, FontFamily>()
    private val typefaces = HashMap<TypefaceKey, Typeface>()

    fun typeface(style: JsonObject, paint: JsonObject): Typeface {
        val family = style["fontFamily"]
        val system = paint.string("family") ?: (family as? JsonPrimitive)?.contentOrNull?.takeUnless { it == "Default" }
        val weight = paint.int("weight", 400)
        val italic = paint["italic"]?.jsonPrimitive?.booleanOrNull == true
        val slant = if (italic) FontStyle.FONT_SLANT_ITALIC else FontStyle.FONT_SLANT_UPRIGHT
        val resources = (family as? JsonArray).orEmpty().mapNotNull { item ->
            val face = item.jsonObject
            val res = face.string("res") ?: error("Missing resource font name")
            if (res == "?") return@mapNotNull null
            // The recorded Paint identifies the system face used when a provider font was unavailable.
            if (system != null && res !in supplemental && AppResources.fontId(res) == null &&
                AppResources.fontId(res, includeUnavailable = true) != null) return@mapNotNull null
            val variations = (face["variations"] as? JsonObject)?.entries?.joinToString(", ") { (axis, value) ->
                "'$axis' " + value.jsonPrimitive.float
            }
            ResourceFont(res, face.int("weight", 400), if (face.string("style") == "Italic")
                FontStyle.FONT_SLANT_ITALIC else FontStyle.FONT_SLANT_UPRIGHT, variations)
        }
        val resolved = resources.groupBy { it.name to it.slant }.values.flatMap { faces ->
            if (faces.size == 1) faces else {
                // Compose declares separate instances of a variable file in the same resource family.
                val axes = supportedAxes.getOrPut(faces.first().name) {
                    FontFileUtil.getSupportedAxes(fontBuffer(faces.first().name), 0)
                }
                if (weightAxis !in axes) faces else {
                    val requested = style.int("fontWeight", weight)
                    val selected = faces.minBy { abs(it.weight - requested) }
                    // Older samples record the weights of the individual faces.
                    // Other axes must be explicitly requested by the font.
                    val axisSettings = selected.axes ?: "'wght' " + selected.weight
                    listOf(selected.copy(weight = weight, axes = axisSettings))
                }
            }
        }
        return typefaces.getOrPut(TypefaceKey(resolved, system, weight, italic)) {
            if (resolved.isNotEmpty()) {
                val resourceFamily = resourceFamilies.getOrPut(resolved) { loadFamily(resolved) }
                val builder = Typeface.CustomFallbackBuilder(resourceFamily).setStyle(FontStyle(weight, slant))
                if (system != null) builder.setSystemFallback(system)
                builder.build()
            } else {
                Typeface.create(Typeface.create(system, Typeface.NORMAL), weight, italic)
            }
        }
    }

    private fun fontBuffer(name: String): ByteBuffer = buffers.getOrPut(name) {
        val bytes = AppResources.recordedFontData(name) ?: supplemental[name] ?: error("Missing font resource $name")
        ByteBuffer.allocateDirect(bytes.size).put(bytes).flip()
    }

    private fun loadFamily(faces: List<ResourceFont>): FontFamily {
        val fonts = faces.map { face ->
            Font.Builder(fontBuffer(face.name))
                .setWeight(face.weight)
                .setSlant(face.slant)
                .setFontVariationSettings(face.axes)
                .build()
        }
        val builder = FontFamily.Builder(fonts.first())
        fonts.drop(1).forEach(builder::addFont)
        return builder.build()
    }

    private companion object {
        val weightAxis = FontVariationAxis("wght", 0f).openTypeTagValue
    }
}

private fun fontIdentity(font: Font): String {
    val style = font.style
    val name = font.file?.name ?: "buffer"
    val italic = if (style.slant == FontStyle.FONT_SLANT_ITALIC) "i" else ""
    return "$name#${font.ttcIndex} ${style.weight}$italic"
}

private fun errorResult(error: Throwable) = buildJsonObject { put("error", error.toString()) }
private fun JsonObject.string(name: String) = get(name)?.jsonPrimitive?.contentOrNull
private fun JsonObject.int(name: String, default: Int = 0) = get(name)?.jsonPrimitive?.intOrNull ?: default
private fun JsonObject.float(name: String, default: Float) = get(name)?.jsonPrimitive?.floatOrNull ?: default
