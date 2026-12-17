package android.content.res

import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.util.DisplayMetrics
import android.util.TypedValue
import androidx.compose.ui.graphics.toArgb
import mirror.live.AppResources
import mirror.live.drawableFile
import mirror.live.formatAndroid
import mirror.live.styledDrawable
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject

class Resources internal constructor(
    private val locale: String,
    private val night: Boolean,
    private val previewConfiguration: () -> Configuration?,
) {
    constructor(locale: String, night: Boolean) : this(locale, night, { null })

    val configuration: Configuration
        get() = previewConfiguration() ?: Configuration(
            uiMode = Configuration.UI_MODE_TYPE_NORMAL or if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO,
            locale = if (locale.isEmpty()) Locale.getDefault() else Locale.forLanguageTag(locale),
        )
    val displayMetrics: DisplayMetrics get() {
        val config = configuration
        return DisplayMetrics().apply {
            densityDpi = config.densityDpi
            density = densityDpi.toFloat() / DisplayMetrics.DENSITY_DEFAULT
            scaledDensity = density * config.fontScale
            fontScale = config.fontScale
            xdpi = densityDpi.toFloat()
            widthPixels = (config.screenWidthDp * density).roundToInt()
            heightPixels = (config.screenHeightDp * density).roundToInt()
        }
    }

    internal fun withConfiguration(configuration: Configuration): Resources = withConfiguration { configuration }

    internal fun withConfiguration(configuration: () -> Configuration): Resources = Resources(locale, night, configuration)

    private val resourceLocale get() = configuration.locale.toLanguageTag()
    private val isNight get() = configuration.isNightModeActive
    internal fun value(type: String, id: Int) = AppResources.lookup(type, id, resourceLocale, isNight, fallback = false)

    internal fun finalResourceId(id: Int): Int {
        var current = id
        val visited = mutableSetOf<Int>()
        while (visited.add(current)) {
            current = (value("references", current) as? JsonPrimitive)?.intOrNull ?: return current
        }
        return 0
    }

    fun getString(id: Int): String = AppResources.string(id, resourceLocale)
    fun getString(id: Int, vararg formatArgs: Any?): String = formatAndroid(getString(id), formatArgs)
    fun getText(id: Int): CharSequence = AppResources.text(id, resourceLocale)
    fun getQuantityString(id: Int, quantity: Int): String = AppResources.plural(id, resourceLocale, quantity)
    fun getQuantityString(id: Int, quantity: Int, vararg formatArgs: Any?): String =
        formatAndroid(getQuantityString(id, quantity), formatArgs)
    fun getQuantityText(id: Int, quantity: Int): CharSequence = AppResources.quantityText(id, resourceLocale, quantity)
    fun getStringArray(id: Int): Array<String> = AppResources.stringArray(id, resourceLocale)
    fun getTextArray(id: Int): Array<CharSequence> {
        val strings = getStringArray(id)
        return Array(strings.size) { strings[it] }
    }
    fun getColor(id: Int): Int = when (id) {
        android.R.color.white -> -1
        else -> AppResources.color(finalResourceId(id), isNight).toArgb()
    }
    fun getColor(id: Int, theme: Any?): Int = getColor(id)
    fun getIdentifier(name: String, defType: String?, defPackage: String?): Int =
        AppResources.identifier(name, defType, defPackage)
    fun getResourceName(id: Int): String = AppResources.qualifiedName(id)
        ?: throw NotFoundException("Unable to find resource ID #0x${id.toUInt().toString(16)}")
    private fun dimensionData(id: Int): Int {
        val resolved = finalResourceId(id)
        return (value("dimensionValues", resolved) as? JsonPrimitive)?.content?.let(::parseDimension)
            ?: TypedValue.dimensionData(AppResources.dimenDp(resolved), TypedValue.COMPLEX_UNIT_DIP)
    }
    fun getDimension(id: Int): Float = TypedValue.complexToDimension(dimensionData(id), displayMetrics)
    fun getDimensionPixelSize(id: Int): Int = TypedValue.complexToDimensionPixelSize(dimensionData(id), displayMetrics)
    fun getDimensionPixelOffset(id: Int): Int = TypedValue.complexToDimensionPixelOffset(dimensionData(id), displayMetrics)
    fun getInteger(id: Int): Int = (value("integer", finalResourceId(id)) as? JsonPrimitive)?.intOrNull ?: 0
    fun getBoolean(id: Int): Boolean = (value("bool", finalResourceId(id)) as? JsonPrimitive)?.booleanOrNull ?: false

    fun getDrawable(id: Int, theme: Theme? = null): Drawable {
        val resolved = finalResourceId(id)
        if (getResourceTypeName(resolved) == "color" || resolved == android.R.color.white) {
            return ColorDrawable(getColor(resolved))
        }
        return styledDrawable(resolved, isNight, displayMetrics.densityDpi)
            ?: throw NotFoundException("Unable to load drawable #0x${id.toUInt().toString(16)}")
    }
    fun openRawResource(id: Int): InputStream {
        val resolved = finalResourceId(id)
        val path = AppResources.rawPath(resolved)?.removePrefix("res/")
            ?: drawableFile(resolved, isNight, displayMetrics.densityDpi)?.path
        return path?.let(AppResources::styledDrawableData)?.let(::ByteArrayInputStream)
            ?: throw NotFoundException("Unable to open resource #0x${id.toUInt().toString(16)}")
    }
    fun getResourceEntryName(id: Int): String = AppResources.name(id).substringAfter('/')
    fun getResourceTypeName(id: Int): String = AppResources.name(id).substringBefore('/')

    fun newTheme(): Theme = Theme()

    class NotFoundException(message: String) : RuntimeException(message)

    inner class Theme internal constructor() {
        private val styles = mutableListOf<Pair<Int, Boolean>>()
        private var attributeConfiguration: Pair<String, Boolean>? = null
        private var cachedAttributes = emptyMap<String, JsonElement>()

        fun setTo(other: Theme) {
            if (this === other) return
            styles.clear()
            styles.addAll(other.styles)
            attributeConfiguration = null
        }

        fun applyStyle(resId: Int, force: Boolean) {
            if (resId == 0) return
            styles += resId to force
            attributeConfiguration = null
        }

        private fun attributes(): Map<String, JsonElement> {
            val config = resourceLocale to isNight
            if (attributeConfiguration == config) return cachedAttributes
            cachedAttributes = buildMap {
                for ((id, force) in styles) {
                    val inherited = mutableListOf<Map<String, JsonElement>>()
                    val visited = mutableSetOf<Int>()
                    var current = finalResourceId(id)
                    while (current != 0 && visited.add(current)) {
                        val style = value("style", current)?.jsonObject ?: break
                        inherited += style.getValue("attributes").jsonObject
                        current = (style["parent"] as? JsonPrimitive)?.intOrNull ?: 0
                    }
                    // The closest style supplies each entry. The force flag governs the overlay on the theme.
                    val merged = linkedMapOf<String, JsonElement>()
                    inherited.asReversed().forEach(merged::putAll)
                    for ((name, entry) in merged) {
                        if (entry == JsonPrimitive("@undefined")) {
                            if (force) remove(name)
                        } else if (force || name !in this) put(name, entry)
                    }
                }
            }
            attributeConfiguration = config
            return cachedAttributes
        }

        fun obtainStyledAttributes(attrs: IntArray): TypedArray {
            val values = attributes()
            return TypedArray(this, this@Resources, attrs, Array(attrs.size) { index ->
                resolve(values, attributeName(attrs[index]), resolveRefs = true)
                    ?.takeUnless { it.type == TypedValue.TYPE_REFERENCE && it.data == 0 } ?: TypedValue()
            })
        }

        fun obtainStyledAttributes(resId: Int, attrs: IntArray): TypedArray =
            newTheme().apply { setTo(this@Theme); applyStyle(resId, force = true) }.obtainStyledAttributes(attrs)

        // Android takes XML values first, then the style the theme names in defStyleAttr, else defStyleRes, then the theme.
        // Previews never inflate layout XML, so a set adds nothing here.
        fun obtainStyledAttributes(set: AttributeSet?, attrs: IntArray, defStyleAttr: Int, defStyleRes: Int): TypedArray {
            val named = TypedValue()
            val style = if (defStyleAttr != 0 && resolveAttribute(defStyleAttr, named, true) &&
                named.type == TypedValue.TYPE_REFERENCE) named.data else 0
            val res = if (style != 0) style else defStyleRes
            return if (res != 0) obtainStyledAttributes(res, attrs) else obtainStyledAttributes(attrs)
        }

        fun resolveAttribute(resId: Int, outValue: TypedValue, resolveRefs: Boolean): Boolean =
            copyResolved(resolve(attributes(), attributeName(resId), resolveRefs), outValue)

        internal fun booleanAttribute(name: String): Boolean? {
            val value = TypedValue()
            return if (resolveAttribute(name, value, resolveRefs = true)) value.data != 0 else null
        }

        internal fun resolveAttribute(name: String, outValue: TypedValue, resolveRefs: Boolean): Boolean {
            val values = attributes()
            return copyResolved(resolve(values, name, resolveRefs) ?: resolve(values, "android:$name", resolveRefs), outValue)
        }

        private fun copyResolved(value: TypedValue?, output: TypedValue): Boolean {
            if (value == null) return false
            output.setTo(value)
            return true
        }

        private fun attributeName(id: Int): String = when (id) {
            android.R.attr.scrollbarSize -> "android:scrollbarSize"
            android.R.attr.scrollbarThumbVertical -> "android:scrollbarThumbVertical"
            else -> AppResources.qualifiedName(id)?.replace(":attr/", ":") ?: getResourceEntryName(id)
        }

        private fun resolve(values: Map<String, JsonElement>, name: String, resolveRefs: Boolean): TypedValue? {
            val visited = mutableSetOf<String>()
            var attr = name
            while (visited.add(attr)) {
                val entry = values[attr] ?: (if (!attr.startsWith("android:")) values[attr.substringAfter(':')] else null)
                    ?: return null
                if (entry is JsonPrimitive && entry.isString && entry.content.startsWith('?')) {
                    attr = entry.content.removePrefix("?").replace("attr/", "")
                } else return typedStyleValue(entry, resolveRefs)
            }
            return null
        }
    }

    private fun typedStyleValue(entry: JsonElement, resolveRefs: Boolean): TypedValue {
        if (entry !is JsonPrimitive) return entry.jsonObject.let { objectValue ->
            (objectValue["int"] as? JsonPrimitive)?.intOrNull?.let { typedValue(TypedValue.TYPE_INT_DEC, it) }
                ?: typedValue(TypedValue.TYPE_STRING, text = (objectValue["string"] as? JsonPrimitive)?.content)
        }
        if (entry.isString) return literalStyleValue(entry.content)
        val first = entry.intOrNull ?: return TypedValue()
        if (!resolveRefs) return typedValue(TypedValue.TYPE_REFERENCE, first)
        val id = finalResourceId(first)
        if (id == 0) return TypedValue()
        val resource = when (getResourceTypeName(id)) {
            "color" -> typedValue(TypedValue.TYPE_INT_COLOR_ARGB8, getColor(id))
            "string" -> typedValue(TypedValue.TYPE_STRING, text = getText(id))
            "integer" -> typedValue(TypedValue.TYPE_INT_DEC, getInteger(id))
            "bool" -> typedValue(TypedValue.TYPE_INT_BOOLEAN, if (getBoolean(id)) -1 else 0)
            "dimen" -> typedValue(TypedValue.TYPE_DIMENSION, dimensionData(id))
            "drawable", "mipmap", "font", "raw" -> {
                val path = if (id in AppResources.drawables) drawableFile(id, isNight, displayMetrics.densityDpi)?.path
                    ?.let { "res/$it" } else AppResources.rawPath(id)
                if (path == null) typedValue(TypedValue.TYPE_REFERENCE, id) else typedValue(TypedValue.TYPE_STRING, text = path)
            }
            else -> typedValue(TypedValue.TYPE_REFERENCE, id)
        }
        return resource.also { it.resourceId = id }
    }
}
