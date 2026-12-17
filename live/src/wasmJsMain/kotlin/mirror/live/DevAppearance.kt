@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")
@file:OptIn(androidx.compose.runtime.tooling.ComposeToolingApi::class)

package mirror.live

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.tooling.CompositionData
import androidx.compose.runtime.tooling.CompositionGroup
import androidx.compose.runtime.tooling.SourceInformation
import androidx.compose.runtime.tooling.parseSourceInformation
import androidx.compose.ui.graphics.BlendModeColorFilter
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradient
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RadialGradient
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.SweepGradient
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.node.LayoutNode
import androidx.compose.ui.platform.InspectableValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.GenericFontFamily
import androidx.compose.ui.text.platform.LoadedFont
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.toSize
import kotlinx.serialization.json.*
import kotlin.math.absoluteValue
import kotlin.math.round

internal data class DevSource(val file: String, val hash: String, val line: Int)
internal data class DevCall(val name: String, val site: DevSource?, val definition: DevSource?)

private class SourceGroup(val info: SourceInformation, val file: String?, val hash: String?) {
    private var index = 0
    private val repeat = info.locations.indexOfFirst { it.isRepeatable }

    fun nextSite(): DevSource? {
        if (index >= info.locations.size && repeat >= 0) index = repeat
        return source(info.locations.getOrNull(index++)?.lineNumber)
    }

    fun source(line: Int?): DevSource? =
        if (file != null && hash != null && line != null && line > 0) DevSource(file, hash, line) else null
}

// Compose's tooling parser supplies the file, hash, and call positions. Follow
// its slot order to associate those positions with emitted layout nodes.
internal fun devCalls(tables: Set<CompositionData>): Map<LayoutNode, List<DevCall>> {
    val calls = mutableMapOf<LayoutNode, List<DevCall>>()
    val parsed = mutableMapOf<String, SourceInformation?>()
    val chain = mutableListOf<DevCall>()
    fun visit(group: CompositionGroup, parent: SourceGroup?) {
        val info = group.sourceInfo?.let { parsed.getOrPut(it) { parseSourceInformation(it) } }
        val context = info?.let { SourceGroup(it, it.sourceFile ?: parent?.file, it.packageHash ?: parent?.hash) }
        val site = if (info?.isCall == true) parent?.nextSite() else null
        val name = info?.functionName?.takeIf {
            it.firstOrNull()?.isUpperCase() == true && it != "Layout" &&
                context?.hash != mirrorPackageHash
        }
        val call = name?.let {
            DevCall(it, site, context?.source(info.locations.firstOrNull()?.lineNumber))
        }
        if (call != null) chain.add(call)
        val node = group.node as? LayoutNode
        if (node != null && chain.isNotEmpty()) calls[node] = chain.toList()
        group.compositionGroups.forEach { visit(it, context ?: parent) }
        if (call != null) chain.removeAt(chain.lastIndex)
    }
    for (table in tables) table.compositionGroups.forEach { visit(it, null) }
    return calls
}

private val mirrorPackageHash = "mirror.live".hashCode().absoluteValue.toString(36)
private fun Color.inspectHex() = "#" + toArgb().toUInt().toString(16).padStart(8, '0').uppercase()
private fun Float.inspectNumber() = if (this == toInt().toFloat()) toInt().toString() else toString()
private fun TextUnit.inspectUnit() = if (isSpecified) value.inspectNumber() + if (isSp) "sp" else "em" else null

internal fun devTextStyle(config: SemanticsConfiguration): JsonObject? = runCatching {
    val layouts = mutableListOf<TextLayoutResult>()
    config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
    val style = layouts.firstOrNull()?.layoutInput?.style ?: return null
    buildJsonObject {
        style.fontSize.inspectUnit()?.let { put("size", it) }
        style.fontWeight?.let { put("weight", it.weight) }
        when (val family = style.fontFamily) {
            is GenericFontFamily -> put("family", family.name)
            is FontListFontFamily -> {
                val names = family.fonts.filterIsInstance<LoadedFont>().map { font ->
                    font.identity.removePrefix("res:").removePrefix("file:").substringBefore(':')
                        .substringAfterLast('/').substringBeforeLast('.')
                }.distinct()
                if (names.isNotEmpty()) put("family", names.joinToString(","))
            }
            null -> Unit
            else -> put("family", family.toString())
        }
        style.lineHeight.inspectUnit()?.let { put("lineHeight", it) }
        style.letterSpacing.inspectUnit()?.let { put("letterSpacing", it) }
        if (style.color != Color.Unspecified) put("color", style.color.inspectHex())
    }
}.getOrNull()

private val paintModifiers = setOf("background", "border", "graphicsLayer", "clip", "shadow", "padding",
    "absolutePadding", "paint", "content")

internal fun LayoutNode.devPaint(): JsonObject = buildJsonObject {
    val padding = FloatArray(4)
    val scale = density.density
    val rtl = layoutDirection == LayoutDirection.Rtl
    val brushes = mutableSetOf<String>()
    for (info in getModifierInfo()) {
        val modifier = info.modifier as? InspectableValue ?: continue
        // Custom inspector callbacks can fail independently of the rendered node.
        runCatching {
            val name = modifier.nameFallback
            if (name !in paintModifiers) return@runCatching
            val props = modifier.inspectableElements.associate { it.name to it.value }
            fun dp(key: String) = (props[key] as? Dp)?.value?.takeIf { it.isFinite() }
            when (name) {
                "paint", "content" -> (props["colorFilter"] as? BlendModeColorFilter)?.let {
                    put("content", it.color.inspectHex())
                }
                "background", "border" -> {
                    val key = if (name == "border") "border" else "fill"
                    val brush = props["brush"]
                    val color = props["color"] as? Color ?: (brush as? SolidColor)?.value ?: modifier.valueOverride as? Color
                    val alpha = (props["alpha"] as? Float)?.takeIf { it.isFinite() } ?: 1f
                    if (color != null && color != Color.Unspecified) {
                        if (color.alpha > 0f || key !in brushes) put(key, color.copy(alpha = color.alpha * alpha).inspectHex())
                    } else if (brush != null) {
                        brushes.add(key)
                        put(key + "Brush", brush::class.simpleName)
                        val stops = when (brush) {
                            is LinearGradient -> brush.colors
                            is RadialGradient -> brush.colors
                            is SweepGradient -> brush.colors
                            else -> emptyList()
                        }
                        if (stops.isNotEmpty()) put(key + "Stops", buildJsonArray { stops.forEach { add(it.inspectHex()) } })
                    }
                    if (name == "border") dp("width")?.let { put("borderWidth", it.inspectNumber() + "dp") }
                }
                "graphicsLayer" -> {
                    val elevation = (props["shadowElevation"] as? Float ?: 0f) / scale
                    if (elevation <= 0 && props["clip"] != true) return@runCatching
                    put("elevation", elevation.inspectNumber() + "dp")
                }
                "shadow" -> dp("elevation")?.let { put("elevation", it.inspectNumber() + "dp") }
                "padding", "absolutePadding" -> {
                    val all = (modifier.valueOverride as? Dp)?.value ?: 0f
                    val p = modifier.valueOverride as? PaddingValues ?: props["paddingValues"] as? PaddingValues
                    val h = dp("horizontal") ?: all
                    val v = dp("vertical") ?: all
                    padding[0] += p?.calculateTopPadding()?.value ?: dp("top") ?: v
                    padding[1] += p?.calculateRightPadding(layoutDirection)?.value ?: dp("right") ?: dp(if (rtl) "start" else "end") ?: h
                    padding[2] += p?.calculateBottomPadding()?.value ?: dp("bottom") ?: v
                    padding[3] += p?.calculateLeftPadding(layoutDirection)?.value ?: dp("left") ?: dp(if (rtl) "end" else "start") ?: h
                }
            }
            val shape = props["shape"] as? Shape ?: modifier.valueOverride as? Shape ?: return@runCatching
            if (shape == androidx.compose.ui.graphics.RectangleShape) {
                put("shape", "Rectangle")
            } else {
                put("shape", shape::class.simpleName)
                if (shape is RoundedCornerShape) {
                    val outline = shape.createOutline(info.coordinates.size.toSize(), layoutDirection, density) as? Outline.Rounded
                    val radii = outline?.roundRect?.let {
                        listOf(it.topLeftCornerRadius.x, it.topRightCornerRadius.x, it.bottomRightCornerRadius.x, it.bottomLeftCornerRadius.x)
                    } ?: List(4) { 0f }
                    put("radius", buildJsonArray { radii.forEach { add(round(it / scale * 10f) / 10f) } })
                }
            }
        }
    }
    if (padding.all { it.isFinite() } && padding.any { it != 0f }) put("padding", buildJsonArray { padding.forEach { add(it) } })
}
