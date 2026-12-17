@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package mirror.live

import androidx.compose.runtime.tooling.CompositionData
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.node.LayoutNode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.serialization.json.add
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private fun bounds(rect: Rect, crop: PreviewCrop, density: Float) = buildJsonArray {
    add((rect.left - crop.origin.x + crop.offset.x) / density)
    add((rect.top - crop.origin.y + crop.offset.y) / density)
    add(rect.width / density)
    add(rect.height / density)
}

internal fun placeholderBounds(placements: Set<PlacedPlaceholder>, crop: PreviewCrop, density: Float): JsonArray = buildJsonArray {
    val visible = Rect(crop.origin.x.toFloat(), crop.origin.y.toFloat(),
        (crop.origin.x + crop.bounds.width).toFloat(), (crop.origin.y + crop.bounds.height).toFloat())
    for (placement in placements) {
        val rect = placement.coordinates?.takeIf { it.isAttached }?.boundsInWindow()?.intersect(visible) ?: continue
        if (!rect.isEmpty) add(buildJsonObject {
            put("label", placement.label)
            put("reason", placement.reason)
            put("bounds", bounds(rect, crop, density))
        })
    }
}

// A navigated screen need not have any of the original JVM call sites.
// Take a local snapshot on entry to Inspect, in the same crop as pointer input.
internal fun devTree(roots: List<SemanticsNode>, crop: PreviewCrop, density: Float, placeholders: JsonArray,
                     tables: Set<CompositionData>): String {
    // Use placement order even when lazy content comes from a subcomposition.
    val owners = mutableMapOf<LayoutNode, Int>()
    val named = devCalls(tables)
    val calls = buildJsonArray {
        var next = 0
        fun visit(node: LayoutNode, parent: Int?, ancestors: List<DevCall>) {
            if (!node.isPlaced || !node.isAttached || node.innerCoordinator.isTransparent()) return
            val rect = node.outerCoordinator.boundsInWindow()
            if (rect.isEmpty) return
            val names = named[node].orEmpty()
            val common = names.zip(ancestors).takeWhile { (a, b) -> a == b }.size
            val local = names.drop(common).distinct()
            val box = bounds(rect, crop, density)
            val paint = node.devPaint()
            var link = parent
            val order = next
            for ((i, call) in local.ifEmpty { listOf(null) }.withIndex()) {
                val leaf = i >= local.lastIndex
                add(buildJsonObject {
                    call?.let {
                        put("name", it.name)
                        fun source(value: DevSource) = buildJsonArray {
                            add(value.file)
                            add(value.hash)
                            add(value.line)
                        }
                        it.site?.let { put("site", source(it)) }
                        it.definition?.let { put("declaration", source(it)) }
                    }
                    put("bounds", box)
                    put("order", order)
                    link?.let { put("parent", it) }
                    if (leaf && paint.isNotEmpty()) put("paint", paint)
                })
                link = next++
            }
            owners[node] = checkNotNull(link)
            node.zSortedChildren.forEach { visit(it, link, names.ifEmpty { ancestors }) }
        }
        roots.forEach { visit(it.layoutNode, null, emptyList()) }
    }
    val semantics = buildJsonArray {
        fun visit(node: SemanticsNode, depth: Int) {
            val owner = owners[node.layoutNode] ?: return
            val rect = node.boundsInWindow
            if (!rect.isEmpty) add(buildJsonObject {
                val config = node.config
                put("owner", owner)
                put("depth", depth)
                put("merge", config.isMergingSemanticsOfDescendants)
                put("bounds", bounds(rect, crop, density))
                val text = config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }
                    ?: config.getOrNull(SemanticsProperties.EditableText)?.text
                if (text != null) {
                    put("text", text)
                    devTextStyle(config)?.let { put("style", it) }
                }
                config.getOrNull(SemanticsProperties.ContentDescription)?.let { put("desc", it.joinToString(" ")) }
                config.getOrNull(SemanticsProperties.Role)?.let { put("role", it.toString()) }
                val state = listOfNotNull(config.getOrNull(SemanticsProperties.StateDescription),
                    config.getOrNull(SemanticsProperties.ToggleableState)?.toString(),
                    config.getOrNull(SemanticsProperties.Selected)?.let { if (it) "Selected" else "Not selected" },
                    config.getOrNull(SemanticsProperties.Disabled)?.let { "Disabled" }).distinct()
                if (state.isNotEmpty()) put("state", state.joinToString(" · "))
                if (config.contains(SemanticsActions.OnClick)) {
                    put("click", true)
                    put("touch", bounds(node.touchBoundsInRoot.translate(node.positionInWindow - node.positionInRoot), crop, density))
                }
            })
            node.children.forEach { visit(it, depth + 1) }
        }
        roots.forEach { visit(it, 0) }
    }
    return buildJsonObject {
        put("semantics", semantics)
        put("layouts", true)
        put("composables", calls)
        if (placeholders.isNotEmpty()) {
            put("partial", true)
            put("placeholders", placeholders)
        }
    }.toString()
}
