package mirror.live

import android.text.Annotation
import android.text.SpannableString
import android.text.Spanned
import android.text.SpannedString
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import mirror.text.TextSample
import kotlinx.browser.window
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.await
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.khronos.webgl.ArrayBuffer
import org.khronos.webgl.Int8Array
import org.khronos.webgl.get
import org.w3c.fetch.Response

/** Locale of the preview being shown ("" = default resources). */
val LocalAppLocale = staticCompositionLocalOf { "" }

/** One drawable file: the generator lists every qualifier variant, already resolved to night and density. */
class DrawableFile(val path: String, val night: Boolean, val dpi: Int)

/**
 * The app's Android resources, exported by `mirror live` to res/values.json (values keyed "locale|night")
 * and res/<dir>/<file> (drawables, fonts, raw resources and assets). Resource IDs are unique
 * across the selected Gradle modules. The index and fonts load before the first composition.
 */
object AppResources {
    private class ResourcePackage(val ids: IntRange, val name: String)

    private var values: JsonObject = JsonObject(emptyMap())
    private val fontBytes = HashMap<String, ByteArray>()
    private val composeFontBytes = HashMap<String, ByteArray>()
    private val assetFontBytes = HashMap<String, ByteArray>()
    private val styledDrawableBytes = HashMap<String, ByteArray>()
    private val fallbackFontPaths = ArrayList<String>()
    val drawables = HashMap<Int, List<DrawableFile>>()
    val fonts = HashMap<Int, String>()
    private val names = HashMap<Int, String>()
    private var idsByName = emptyMap<String, List<Int>>()
    private val packages = ArrayList<ResourcePackage>()

    internal var composeValues: Map<String, ByteArray> = emptyMap()
        private set

    suspend fun load(includeFallbackFonts: Boolean = true) {
        composeValues = loadComposeValues()
        val text = fetchText("res/values.json") ?: return
        values = Json.parseToJsonElement(text).jsonObject
        values["drawable"]?.jsonObject?.forEach { (id, files) ->
            drawables[id.toInt()] = files.jsonArray.map {
                val o = it.jsonObject
                DrawableFile(o.str("path")!!, o["night"]?.jsonPrimitive?.booleanOrNull == true, o["dpi"]?.jsonPrimitive?.intOrNull ?: 0)
            }
        }
        values["font"]?.jsonObject?.forEach { (id, path) -> fonts[id.toInt()] = path.jsonPrimitive.content }
        values["names"]?.jsonObject?.forEach { (id, name) -> names[id.toInt()] = name.jsonPrimitive.content }
        idsByName = names.keys.sorted().groupBy { names.getValue(it) }
        values["packages"]?.jsonArray?.forEach { value ->
            val pkg = value.jsonObject
            val first = pkg.getValue("first").jsonPrimitive.intOrNull ?: return@forEach
            val last = pkg.getValue("last").jsonPrimitive.intOrNull ?: return@forEach
            packages += ResourcePackage(first..last, pkg.getValue("name").jsonPrimitive.content)
        }
        if (includeFallbackFonts) {
            values["fallbackFonts"]?.jsonArray?.forEach { fallbackFontPaths += it.jsonPrimitive.content }
        }
        coroutineScope {
            val androidFonts = (fonts.values + fallbackFontPaths).distinct().map { path ->
                async { fetchBytes("res/$path")?.let { fontBytes[path] = it } }
            }
            val composeFonts = fetchText("compose-fonts.json")?.let { Json.parseToJsonElement(it).jsonArray }.orEmpty()
            val synchronousDrawables = styleDrawablePaths() + bitmapFactoryPaths()
            val styledDrawables = synchronousDrawables.map { path ->
                async { fetchBytes("res/$path")?.let { styledDrawableBytes[path] = it } }
            }
            (androidFonts + styledDrawables + composeFonts.map {
                val path = it.jsonPrimitive.content
                async { fetchBytes(path)?.let { composeFontBytes[path] = it } }
            }).awaitAll()
        }
    }

    private fun bitmapFactoryPaths(): Set<String> {
        if (values["preloadBitmapResources"]?.jsonPrimitive?.booleanOrNull != true) return emptySet()
        val images = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "ico", "avif", "heif", "heic", "dng")
        val raw = values["raw"]?.jsonObject.orEmpty().values.asSequence().map { it.jsonPrimitive.content }
        val drawable = drawables.values.asSequence().flatten().map { it.path }
        return (drawable + raw).filter { it.substringAfterLast('.').lowercase() in images }.toSet()
    }

    // TypedArray.getDrawable is synchronous. Fetch the drawable variants reachable from style values
    // before composition, leaving the ordinary painterResource loading path on demand.
    private fun styleDrawablePaths(): Set<String> {
        val visited = mutableSetOf<Int>()
        val paths = mutableSetOf<String>()
        val links = values["references"]?.jsonObject.orEmpty()
        fun collect(id: Int) {
            if (!visited.add(id)) return
            drawables[id]?.forEach { paths += it.path }
            links[id.toString()]?.jsonObject?.values?.forEach { value ->
                (value as? JsonPrimitive)?.intOrNull?.let(::collect)
            }
        }
        for (variants in values["style"]?.jsonObject.orEmpty().values) {
            for (style in variants.jsonObject.values) {
                for (value in style.jsonObject["attributes"]?.jsonObject.orEmpty().values) {
                    if (value is JsonPrimitive && !value.isString) value.intOrNull?.let(::collect)
                }
            }
        }
        return paths
    }

    internal fun styledDrawableData(path: String): ByteArray? = styledDrawableBytes[path]

    internal fun applicationId(): String? {
        val ids = values["applicationIds"]?.jsonObject ?: return null
        return ids.str(previewModule) ?: ids.values.distinct().singleOrNull()?.jsonPrimitive?.contentOrNull
    }

    internal data class FileProviderRoot(val kind: String, val name: String, val path: String)

    internal fun fileProviderRoots(authority: String): List<FileProviderRoot>? =
        values["fileProviderRoots"]?.jsonObject?.get(authority)?.jsonArray?.map { entry ->
            val root = entry.jsonObject
            FileProviderRoot(root.str("kind").orEmpty(), root.str("name").orEmpty(), root.str("path").orEmpty())
        }

    fun name(id: Int) = names[id] ?: "#$id"

    fun qualifiedName(id: Int): String? {
        val name = names[id] ?: return null
        val pkg = packages.firstOrNull { id in it.ids } ?: return name
        return "${pkg.name}:$name"
    }

    /** Android accepts a decimal ID, or [package:][type/]entry with caller-supplied defaults. */
    internal fun identifier(name: String, defaultType: String?, defaultPackage: String?): Int {
        name.toIntOrNull()?.let { return it }
        val path = name.substringAfter(':')
        val key = if ('/' in path) path else "${defaultType ?: return 0}/$path"
        val candidates = idsByName[key].orEmpty()
        val pkg = if (':' in name) name.substringBefore(':') else defaultPackage
        // The application ID can differ from the resource namespaces in the merged preview table.
        if (pkg == null || pkg == "mirror.live" || pkg == applicationId()) return candidates.firstOrNull() ?: 0
        return candidates.firstOrNull { id -> packages.any { it.name == pkg && id in it.ids } } ?: 0
    }

    internal fun previewThemeId(dark: Boolean = false): Int? {
        val night = values.str("previewThemeNight")?.takeIf { dark && it.isNotEmpty() }
        val name = night ?: values.str("previewTheme")?.takeIf { it.isNotEmpty() } ?: return null
        val entry = "style/${name.replace('.', '_')}"
        return checkNotNull(idsByName[entry]?.firstOrNull()) {
            "Preview theme $name is missing from the live resources"
        }
    }

    /** The id of the named font, preferring an exported file when modules share an entry name. */
    fun fontId(name: String, includeUnavailable: Boolean = false): Int? {
        val entry = "font/$name"
        return fonts.keys.firstOrNull { names[it] == entry }
            ?: if (includeUnavailable) idsByName[entry]?.firstOrNull() else null
    }

    fun fontData(path: String): ByteArray =
        fontBytes[path] ?: error("Font $path was not preloaded")

    internal fun composeFontData(path: String): ByteArray? = composeFontBytes[path]

    /** Resolve the recorder's Android resources, packaged Compose fonts and other asset fonts. */
    internal fun recordedFontData(name: String): ByteArray? =
        if (name.startsWith(TextSample.ASSET_FONT_PREFIX)) {
            composeFontData(name.removePrefix(TextSample.ASSET_FONT_PREFIX)) ?: assetFontData(name)
        } else {
            fontId(name)?.let(fonts::get)?.let(::fontData)
        }

    suspend fun loadTextFonts() = coroutineScope {
        val index = fetchText("text/asset-fonts.json") ?: return@coroutineScope
        Json.parseToJsonElement(index).jsonObject.map { (name, path) ->
            async { fetchBytes(path.jsonPrimitive.content)?.let { assetFontBytes[name] = it } }
        }.awaitAll()
    }

    fun assetFontData(name: String): ByteArray? = assetFontBytes[name]

    // Empty and provider-only Android font families fall back to the platform sans-serif in a local preview.
    internal fun fontPath(id: Int, weight: FontWeight, style: FontStyle): String? {
        fonts[id]?.let { return it }
        if (!name(id).startsWith("font/")) return null
        val fallback = when {
            style == FontStyle.Italic -> "Roboto-Italic.ttf"
            weight >= FontWeight.SemiBold -> "Roboto-Bold.ttf"
            weight >= FontWeight.Medium -> "Roboto-Medium.ttf"
            weight <= FontWeight.Light -> "Roboto-Light.ttf"
            else -> "Roboto-Regular.ttf"
        }
        return fallbackFontPaths.firstOrNull { it.endsWith("/$fallback") && it in fontBytes }
    }

    fun rawPath(id: Int): String? = values["raw"]?.jsonObject?.str(id.toString())?.let { "res/$it" }

    suspend fun rawBytes(id: Int): ByteArray? = rawPath(id)?.let { fetchBytes(it) }

    fun assetPath(module: String, name: String): String? {
        val assets = values["assets"]?.jsonObject ?: return null
        val path = assets[module]?.jsonObject?.str(name)?.takeIf(String::isNotEmpty)
            ?: assets.values.mapNotNull { it.jsonObject.str(name)?.takeIf(String::isNotEmpty) }
                .distinct().singleOrNull()
        return path?.let { "res/$it" }
    }

    fun fallbackFonts(): List<Font> = fallbackFontPaths.mapNotNull { path ->
        fontBytes[path]?.let {
            val italic = path.contains("Italic", ignoreCase = true)
            androidx.compose.ui.text.platform.Font("fallback:$path", it, FontWeight.Normal, if (italic) FontStyle.Italic else FontStyle.Normal)
        }
    }

    /** Value for an id, best qualifier match first: locale+night, locale, language, night, default. */
    fun lookup(type: String, id: Int, locale: String, night: Boolean, fallback: Boolean = true): JsonElement? {
        val byQualifier = values[type]?.jsonObject?.get(id.toString())?.jsonObject ?: return null
        val language = locale.substringBefore('-')
        val keys = buildList {
            if (locale.isNotEmpty() && locale != "ar-XB" && locale != "en-XA") {
                if (night) add("$locale|night")
                add("$locale|")
                if (language != locale) {
                    if (night) add("$language|night")
                    add("$language|")
                }
            }
            if (night) add("|night")
            add("|")
        }
        for (k in keys) byQualifier[k]?.let { return it }
        return if (fallback) byQualifier.values.firstOrNull() else null
    }

    fun string(id: Int, locale: String): String = when (id) {
        android.R.string.cancel -> "Cancel"
        android.R.string.copy -> "Copy"
        android.R.string.cut -> "Cut"
        android.R.string.ok -> "OK"
        android.R.string.paste -> "Paste"
        android.R.string.search_go -> "Search"
        android.R.string.selectAll -> "Select all"
        android.R.string.untitled -> "<Untitled>"
        androidx.compose.ui.R.string.selected -> "Selected"
        androidx.compose.ui.R.string.not_selected -> "Not selected"
        else -> resolvedText(lookup("string", id, locale, false), locale)?.textValue()?.pseudo(locale) ?: missing("string", id)
    }

    fun text(id: Int, locale: String): CharSequence =
        resolvedText(lookup("string", id, locale, false), locale)?.styledText(locale) ?: string(id, locale)

    fun plural(id: Int, locale: String, quantity: Int): String =
        pluralForm(id, locale, quantity)?.textValue()?.pseudo(locale) ?: missing("plurals", id)

    fun quantityText(id: Int, locale: String, quantity: Int): CharSequence =
        pluralForm(id, locale, quantity)?.styledText(locale) ?: missing("plurals", id)

    private fun pluralForm(id: Int, locale: String, quantity: Int): JsonElement? {
        val forms = lookup("plurals", id, locale, false)?.jsonObject ?: return null
        val key = pluralCategory(locale.substringBefore('-'), quantity)
        return resolvedText(forms[key] ?: forms["other"] ?: forms.values.firstOrNull(), locale)
    }

    private fun resolvedText(value: JsonElement?, locale: String): JsonElement? {
        var current = value
        repeat(8) {
            val id = ((current as? JsonObject)?.get("ref") as? JsonPrimitive)?.intOrNull ?: return current
            current = lookup("string", id, locale, false)
        }
        return current
    }

    private fun JsonElement.textValue(): String? = when (this) {
        is JsonObject -> str("text")
        is JsonPrimitive -> contentOrNull
        else -> null
    }

    private fun JsonElement.styledText(locale: String): CharSequence? {
        val source = textValue() ?: return null
        val text = source.pseudo(locale)
        fun position(i: Int) = when (locale) {
            "en-XA" -> i+1
            "ar-XB" -> source.take(i).pseudo(locale).length
            else -> i
        }
        val spans = (this as? JsonObject)?.get("spans")?.jsonArray ?: return text
        val styled = SpannableString(text)
        for (entry in spans) {
            val span = entry.jsonObject
            val key = span.str("key") ?: continue
            val value = span.str("value") ?: continue
            val start = span["start"]?.jsonPrimitive?.intOrNull ?: continue
            val end = span["end"]?.jsonPrimitive?.intOrNull ?: continue
            if (start in 0 until end && end <= source.length) {
                styled.setSpan(Annotation(key, value), position(start), position(end), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        return SpannedString(styled)
    }

    fun stringArray(id: Int, locale: String): Array<String> =
        (lookup("array", id, locale, false) as? JsonArray)
            ?.map { resolvedText(it, locale)?.textValue()?.pseudo(locale).orEmpty() }?.toTypedArray() ?: emptyArray()

    fun color(id: Int, night: Boolean): Color = when (id) {
        // The Android 17 framework colors.xml defines separate light and dark accent palettes.
        android.R.color.system_accent1_500 -> if (night) Color(0xFF69769B) else Color(0xFF6476A5)
        else -> lookup("color", id, "", night)?.jsonPrimitive?.contentOrNull?.let(::parseColor) ?: Color.Magenta
    }

    fun dimenDp(id: Int): Float = lookup("dimen", id, "", false)?.jsonPrimitive?.doubleOrNull?.toFloat() ?: 0f

    fun integer(id: Int): Int = lookup("integer", id, "", false)?.jsonPrimitive?.intOrNull ?: 0

    fun bool(id: Int): Boolean = lookup("bool", id, "", false)?.jsonPrimitive?.booleanOrNull ?: false

    private fun missing(type: String, id: Int): String = "<$type ${name(id)}>"

    private fun JsonObject.str(key: String) = (this[key] as? JsonPrimitive)?.contentOrNull
}

/** CLDR cardinal categories for the languages most apps ship; everything else falls back to one/other. */
fun pluralCategory(language: String, n: Int): String = when (language) {
    "ja", "ko", "zh", "th", "vi", "id", "ms", "tr" -> "other"
    "fr", "pt" -> if (n == 0 || n == 1) "one" else "other"
    "ru", "uk", "be" -> when {
        n % 10 == 1 && n % 100 != 11 -> "one"
        n % 10 in 2..4 && n % 100 !in 12..14 -> "few"
        else -> "many"
    }
    "pl" -> when {
        n == 1 -> "one"
        n % 10 in 2..4 && n % 100 !in 12..14 -> "few"
        else -> "many"
    }
    "cs", "sk" -> when (n) { 1 -> "one"; in 2..4 -> "few"; else -> "other" }
    "ar" -> when {
        n == 0 -> "zero"; n == 1 -> "one"; n == 2 -> "two"
        n % 100 in 3..10 -> "few"; n % 100 in 11..99 -> "many"; else -> "other"
    }
    else -> if (n == 1) "one" else "other"
}

/** "#RGB", "#ARGB", "#RRGGBB" or "#AARRGGBB", as in Android resources. */
fun parseColor(s: String): Color {
    var hex = s.trim().removePrefix("#")
    if (hex.length == 3 || hex.length == 4) hex = hex.map { "$it$it" }.joinToString("")
    if (hex.length == 6) hex = "FF$hex"
    return Color(hex.toLong(16).toInt())
}

private suspend fun fetchResponse(path: String): Response? = runCatching {
    val r = window.fetch(path).await<Response>()
    if (r.ok) r else null
}.getOrNull()

suspend fun fetchText(path: String): String? = fetchResponse(path)?.text()?.await<JsString>()?.toString()

suspend fun fetchBytes(path: String): ByteArray? {
    val buffer = fetchResponse(path)?.arrayBuffer()?.await<ArrayBuffer>() ?: return null
    val view = Int8Array(buffer)
    return ByteArray(view.length) { view[it] }
}
