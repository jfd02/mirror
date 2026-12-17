@file:OptIn(UiToolingDataApi::class)

package mirror.render

import android.content.res.Resources
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.State
import androidx.compose.runtime.tooling.CompositionData
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutInfo
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.GenericFontFamily
import androidx.compose.ui.text.font.ResourceFont
import androidx.compose.ui.tooling.data.CallGroup
import androidx.compose.ui.tooling.data.Group
import androidx.compose.ui.tooling.data.NodeGroup
import androidx.compose.ui.tooling.data.UiToolingDataApi
import androidx.compose.ui.tooling.data.asTree
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import java.lang.reflect.ParameterizedType

private const val COLOR_GETTER_SUFFIX = "-0d7_KjU"
private val PLATFORM_ROOTS = setOf("java", "javax", "kotlin", "kotlinx", "android", "androidx")
private val MATERIAL_THEME_CLASSES = setOf(
    "androidx.compose.material3.ColorScheme",
    "androidx.compose.material3.Shapes",
    "androidx.compose.material.Shapes",
    "androidx.compose.material3.Typography",
    "androidx.compose.material.Colors",
    "androidx.compose.material.Typography",
)

/** Theme objects found in a composition: class name → (light/dark agnostic) property → value. */
typealias TokenSets = Map<String, Map<String, Any>>

class Inspector(private val resources: Resources, private val origin: Rect, private val density: Float) {

    private val owners = HashMap<Int, Int>()

    fun semantics(root: SemanticsNode, tokens: TokenSets): List<Map<String, Any?>> {
        val out = ArrayList<Map<String, Any?>>()
        fun visit(node: SemanticsNode, depth: Int) {
            val c = node.config
            val text = c.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }
                ?: c.getOrNull(SemanticsProperties.EditableText)?.text
            val desc = c.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ")
            val role = c.getOrNull(SemanticsProperties.Role)?.let(::roleName)
            val click = c.getOrNull(SemanticsActions.OnClick) != null
            val tag = c.getOrNull(SemanticsProperties.TestTag)?.takeIf { it != ROOT_TAG }
            val style = if (text != null) textStyle(node) else null
            val state = listOfNotNull(
                c.getOrNull(SemanticsProperties.StateDescription),
                c.getOrNull(SemanticsProperties.ToggleableState)?.toString(),
                c.getOrNull(SemanticsProperties.Selected)?.let { if (it) "Selected" else "Not selected" },
                c.getOrNull(SemanticsProperties.Disabled)?.let { "Disabled" },
            ).distinct().joinToString(" · ").ifEmpty { null }
            if (c.isMergingSemanticsOfDescendants || state != null || text != null || desc != null || role != null || click || tag != null) {
                out += linkedMapOf(
                    "bounds" to dp(node.boundsInRoot),
                    "depth" to depth,
                    "owner" to owners[node.id],
                    "merge" to c.isMergingSemanticsOfDescendants,
                    "text" to text,
                    "desc" to desc,
                    "role" to role,
                    "click" to click.takeIf { it },
                    "touch" to if (click) dp(node.touchBoundsInRoot) else null,
                    "tag" to tag,
                    "state" to state,
                    "style" to style?.let { describe(it) },
                    "token" to style?.let { styleToken(it, tokens) },
                    "colorTokens" to style?.let { colorTokens(it.color, tokens) }?.takeIf { it.isNotEmpty() },
                ).filterValues { it != null }
            }
            node.children.forEach { visit(it, depth + 1) }
        }
        visit(root, 0)
        return out
    }

    private fun textStyle(node: SemanticsNode): TextStyle? = runCatching {
        val results = ArrayList<TextLayoutResult>()
        node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        results.firstOrNull()?.layoutInput?.style
    }.getOrNull()

    /**
     * Composable calls written in app source files, flattened with parent indexes.
     * Library internals are skipped; library calls made from app code (Text, Row…) are kept.
     */
    fun composables(tables: Collection<CompositionData>): Pair<List<Map<String, Any?>>, TokenSets> {
        val out = ArrayList<MutableMap<String, Any?>>()
        val tokens = LinkedHashMap<String, Map<String, Any>>()
        val visibility = InspectVisibility(::dp)
        fun visit(g: Group, parent: Int) {
            g.data.forEach { collectTokens(it, tokens, 0) }
            if (parent >= 0 && g is NodeGroup && g.node is LayoutInfo) {
                val layout = g.node as LayoutInfo
                owners[layout.semanticsId] = parent
                visibility.record(layout, parent, out)
            }
            if (parent >= 0 && g is NodeGroup && g.modifierInfo.isNotEmpty()) {
                val call = out[parent]
                val bounds = dp(Rect(g.box.left.toFloat(), g.box.top.toFloat(), g.box.right.toFloat(), g.box.bottom.toFloat()))
                if (call["bounds"] == bounds && "paint" !in call) {
                    // A custom InspectorInfo implementation must never break a render.
                    runCatching { g.paint() }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { call["paint"] = it }
                }
            }
            var next = parent
            val loc = g.location
            val path = loc?.sourceFile?.let { Settings.sourcePath(it, loc.packageHash) }
            val name = g.name
            if (g is CallGroup && name != null && loc != null && path != null && isVisual(name, g)) {
                next = out.size
                out += linkedMapOf(
                    "name" to name,
                    "file" to path,
                    "line" to loc.lineNumber,
                    "bounds" to dp(Rect(g.box.left.toFloat(), g.box.top.toFloat(), g.box.right.toFloat(), g.box.bottom.toFloat())),
                    "parent" to parent.takeIf { it >= 0 },
                    "params" to params(g).takeIf { it.isNotEmpty() },
                ).filterValues { it != null }.toMutableMap()
            }
            g.children.forEach { visit(it, next) }
        }
        tables.forEach { table -> runCatching { table.asTree() }.getOrNull()?.let { visit(it, -1) } }
        return out to tokens
    }

    private fun params(g: CallGroup): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        for (p in g.parameters) {
            if (p.fromDefault || p.name.startsWith("$")) continue
            val v = simpleValue(p.value, p.inlineClass) ?: continue
            out[p.name] = v
        }
        return out
    }

    private fun simpleValue(v: Any?, inlineClass: String?): String? = when {
        v == null -> null
        inlineClass == "androidx.compose.ui.graphics.Color" && v is Long -> hex(Color(v.toULong()))
        inlineClass == "androidx.compose.ui.unit.Dp" && v is Float -> "${num(v)}dp"
        inlineClass == "androidx.compose.ui.unit.TextUnit" && v is Long -> textUnit(v)
        inlineClass != null -> null
        v is String -> if (v.length > 120) v.take(117) + "…" else v
        v is Number || v is Boolean || v is Enum<*> -> v.toString()
        v is TextStyle -> describe(v).entries.joinToString(", ") { "${it.key}=${it.value}" }
        else -> null
    }

    private fun isVisual(name: String, g: Group) =
        !name.startsWith("<") && !name.startsWith("remember") && g.box.width > 0 && g.box.height > 0

    /** Theme objects sit in slot data: as remembered values, changed() parameters or CompositionLocal provider maps. */
    private fun collectTokens(v: Any?, tokens: MutableMap<String, Map<String, Any>>, depth: Int) {
        if (v == null || depth > 3) return
        when (v) {
            is String, is Number, is Boolean, is Function<*> -> return
            is Map<*, *> -> v.values.forEach { collectTokens(it, tokens, depth + 1) }
            is ProvidedValue<*> -> collectTokens(runCatching { v.value }.getOrNull(), tokens, depth + 1)
            is State<*> -> collectTokens(runCatching { v.value }.getOrNull(), tokens, depth + 1)
            is Array<*> -> v.forEach { collectTokens(it, tokens, depth + 1) }
            else -> {
                val cls = v.javaClass
                val name = cls.simpleName
                if (name.isEmpty() || name in tokens) return
                if (cls !in notTokenSets) {
                    val set = tokenSet(v)
                    if (set != null) {
                        tokens[name] = set
                        return
                    }
                    notTokenSets += cls
                }
                if (holderField(cls) != null) collectTokens(unwrap(v), tokens, depth + 1)
            }
        }
    }

    private val notTokenSets = HashSet<Class<*>>()
    private val holderFields = HashMap<Class<*>, java.lang.reflect.Field?>()

    private fun holderField(cls: Class<*>): java.lang.reflect.Field? = holderFields.getOrPut(cls) {
        var c: Class<*>? = cls
        var found: java.lang.reflect.Field? = null
        while (found == null && c != null && c != Any::class.java) {
            found = c.declaredFields.firstOrNull { it.name == "value" || it.name == "state" }
            c = c.superclass
        }
        found?.also { runCatching { it.isAccessible = true } }
    }

    /** CompositionLocal maps hold internal ValueHolder wrappers; read their value or state field. */
    private fun unwrap(v: Any): Any? = runCatching {
        val inner = holderField(v.javaClass)?.get(v)
        if (inner is State<*>) inner.value else inner
    }.getOrNull()

    /** Only collect sets of related values, never an individual component parameter. */
    private fun tokenSet(obj: Any): Map<String, Any>? {
        val cls = obj.javaClass
        if (cls.isArray || (cls.name.substringBefore('.') in PLATFORM_ROOTS && cls.name !in MATERIAL_THEME_CLASSES)) return null
        val values = LinkedHashMap<String, Any>()
        for (m in cls.methods.sortedBy { it.name }) {
            if (m.parameterCount != 0 || !m.name.startsWith("get")) continue
            val prop = m.name.removePrefix("get").substringBefore('-').replaceFirstChar { it.lowercase() }
            try {
                when {
                    m.returnType == java.lang.Long.TYPE && m.name.endsWith(COLOR_GETTER_SUFFIX) ->
                        values[prop] = hex(Color((m.invoke(obj) as Long).toULong()))
                    m.returnType == List::class.java &&
                        (m.genericReturnType as? ParameterizedType)?.actualTypeArguments?.singleOrNull() == Color::class.java -> {
                        val stops = m.invoke(obj) as? List<*> ?: continue
                        if (stops.size >= 2 && stops.all { it is Color }) values[prop] = stops.map { hex(it as Color) }
                    }
                    m.returnType == java.lang.Float.TYPE && m.name.endsWith("-D9Ej5fM") &&
                        Regex("spacing|dimens|dimensions|spacingtokens", RegexOption.IGNORE_CASE).containsMatchIn(cls.simpleName) ->
                        values[prop] = num(m.invoke(obj) as Float) + "dp"
                    androidx.compose.ui.graphics.Shape::class.java.isAssignableFrom(m.returnType) -> {
                        val shape = m.invoke(obj) as? RoundedCornerShape ?: continue
                        val corners = listOf(shape.topStart, shape.topEnd, shape.bottomEnd, shape.bottomStart)
                        // Percentage shapes vary with the target's size.
                        if (corners.all { it.javaClass.simpleName == "DpCornerSize" }) {
                            values[prop] = corners.map { it.toPx(Size.Zero, Density(1f)) }
                        }
                    }
                    m.returnType == TextStyle::class.java -> values[prop] = describe(m.invoke(obj) as TextStyle)
                }
            } catch (_: Throwable) {
            }
        }
        return values.takeIf { it.size >= 3 }
    }

    fun describe(s: TextStyle): Map<String, Any> = linkedMapOf<String, Any?>(
        "size" to textUnit(s.fontSize),
        "weight" to s.fontWeight?.weight,
        "family" to s.fontFamily?.let(::familyName),
        "lineHeight" to textUnit(s.lineHeight),
        "letterSpacing" to textUnit(s.letterSpacing),
        "color" to s.color.takeIf { it != Color.Unspecified }?.let(::hex),
    ).filterValues { it != null }.mapValues { it.value!! }

    private fun styleToken(s: TextStyle, tokens: TokenSets): String? {
        val d = describe(s) - "color"
        for ((set, values) in tokens) for ((name, v) in values) {
            if (v is Map<*, *> && (v - "color") == d) return "$set.$name"
        }
        return null
    }

    /** Every token with this exact color, design-system sets before Material's (they are the more specific name). */
    private fun colorTokens(c: Color, tokens: TokenSets): List<String> {
        if (c == Color.Unspecified) return emptyList()
        val h = hex(c)
        return tokens.entries.sortedBy { if (it.key == "ColorScheme" || it.key == "Colors") 1 else 0 }
            .flatMap { (set, values) -> values.filterValues { it == h }.keys.map { "$set.$it" } }
            .take(6)
    }

    private fun familyName(f: FontFamily): String = when (f) {
        is GenericFontFamily -> f.name
        is FontListFontFamily -> f.fonts.map { font ->
            if (font is ResourceFont) runCatching { resources.getResourceEntryName(font.resId) }.getOrDefault("font#${font.resId}")
            else font.toString()
        }.distinct().joinToString(",")
        else -> f.toString()
    }

    private fun dp(r: Rect): List<Float> = listOf(
        (r.left - origin.left) / density, (r.top - origin.top) / density, r.width / density, r.height / density,
    ).map { Math.round(it * 10f) / 10f }

    companion object {
        const val ROOT_TAG = "mirror-root"

        fun hex(c: Color): String = String.format("#%08X", c.toArgb())

        fun num(f: Float): String = if (f == f.toLong().toFloat()) f.toLong().toString() else f.toString()

        fun textUnit(t: TextUnit): String? = when (t.type) {
            TextUnitType.Sp -> "${num(t.value)}sp"
            TextUnitType.Em -> "${num(t.value)}em"
            else -> null
        }

        /** TextUnit is a value class over a Long: type in the high bits, float in the low 32. */
        fun textUnit(raw: Long): String? {
            val value = java.lang.Float.intBitsToFloat((raw and 0xFFFFFFFFL).toInt())
            return when (raw and 0xFF00000000L) {
                0x100000000L -> "${num(value)}sp"
                0x200000000L -> "${num(value)}em"
                else -> null
            }
        }

        fun roleName(r: Role): String = r.toString()
    }
}
