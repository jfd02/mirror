@file:OptIn(androidx.compose.ui.tooling.data.UiToolingDataApi::class)

package mirror.render

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendModeColorFilter
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradient
import androidx.compose.ui.graphics.RadialGradient
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.SweepGradient
import androidx.compose.ui.layout.LayoutInfo
import androidx.compose.ui.platform.InspectableValue
import androidx.compose.ui.tooling.data.NodeGroup
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.round

private val inspected = setOf("background", "border", "padding", "absolutePadding",
    "shadow", "graphicsLayer", "clip", "paint", "content")

// Read the ordered stops of Compose's built-in brushes. Some versions keep
// the property private, so there is no callable Kotlin getter on the JVM.
private fun gradientColors(brush: Any): List<String>? {
    if (brush !is LinearGradient && brush !is RadialGradient && brush !is SweepGradient) return null
    return runCatching {
        val field = brush.javaClass.getDeclaredField("colors")
        field.isAccessible = true
        (field.get(brush) as? List<*>)?.map { Inspector.hex(it as Color) }
    }.getOrNull()
}

// Read Compose's public inspector properties, without executing draw or graphicsLayer blocks.
// Record only the layout node belonging to this call, never its smaller descendants.
internal fun NodeGroup.paint(): Map<String, Any> {
    val layout = node as? LayoutInfo ?: return emptyMap()
    val direction = layout.layoutDirection
    val result = linkedMapOf<String, Any>()
    val padding = FloatArray(4)
    for (info in modifierInfo) {
        val m = info.modifier as? InspectableValue ?: continue
        val name = m.nameFallback
        if (name !in inspected) continue
        val props = m.inspectableElements.associate { it.name to it.value }
        fun dp(key: String) = (props[key] as? Dp)?.value?.takeIf { it.isFinite() }
        when (name) {
            "paint", "content" -> {
                val tint = props["colorFilter"] as? BlendModeColorFilter
                if (tint != null) result["content"] = Inspector.hex(tint.color)
            }
            "padding", "absolutePadding" -> {
                val all = m.valueOverride
                val p = all as? PaddingValues ?: props["paddingValues"] as? PaddingValues
                val h = dp("horizontal") ?: (all as? Dp)?.value ?: 0f
                val v = dp("vertical") ?: (all as? Dp)?.value ?: 0f
                val rtl = direction == LayoutDirection.Rtl
                padding[0] += p?.calculateTopPadding()?.value ?: dp("top") ?: v
                padding[1] += p?.calculateRightPadding(direction)?.value ?: dp("right") ?: dp(if (rtl) "start" else "end") ?: h
                padding[2] += p?.calculateBottomPadding()?.value ?: dp("bottom") ?: v
                padding[3] += p?.calculateLeftPadding(direction)?.value ?: dp("left") ?: dp(if (rtl) "end" else "start") ?: h
            }
            "background", "border" -> {
                val key = if (name == "border") "border" else "fill"
                val brush = props["brush"]
                val c = props["color"] as? Color ?: (brush as? SolidColor)?.value ?: m.valueOverride as? Color
                if (c != null && c != Color.Unspecified) {
                    if (c.alpha > 0f || key + "Brush" !in result) result[key] = Inspector.hex(c)
                } else if (brush != null) {
                    result[key + "Brush"] = brush.javaClass.simpleName
                    gradientColors(brush)?.let { result[key + "Stops"] = it }
                }
                if (name == "border") dp("width")?.let { result["borderWidth"] = Inspector.num(it) + "dp" }
            }
            "shadow" -> dp("elevation")?.let { result["elevation"] = Inspector.num(it) + "dp" }
            "graphicsLayer" -> {
                val px = props["shadowElevation"] as? Float ?: 0f
                if (px > 0f || (props["clip"] == true && "elevation" !in result)) {
                    result["elevation"] = Inspector.num(px / layout.density.density) + "dp"
                }
                if (px == 0f && props["clip"] != true) continue
            }
        }
        val shape = props["shape"] as? Shape ?: m.valueOverride as? Shape ?: continue
        result["shape"] = if (shape == androidx.compose.ui.graphics.RectangleShape) "Rectangle" else shape.javaClass.simpleName
        result.remove("radius")
        if (shape is RoundedCornerShape) {
            val size = Size(info.coordinates.size.width.toFloat(), info.coordinates.size.height.toFloat())
            result["radius"] = listOf(shape.topStart, shape.topEnd, shape.bottomEnd, shape.bottomStart).map {
                round(it.toPx(size, layout.density) / layout.density.density * 10f) / 10f
            }
        }
    }
    if (padding.all { it.isFinite() } && padding.any { it != 0f }) result["padding"] = padding.toList()
    return result
}
