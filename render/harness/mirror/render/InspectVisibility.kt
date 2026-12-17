package mirror.render

import androidx.compose.runtime.collection.MutableVector
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutInfo
import androidx.compose.ui.layout.boundsInRoot

/** Composition tables (especially lazy items) aren't in draw order. Number the
 * actual layout tree once, using Compose's own z-index / placement-order list. */
internal class InspectVisibility(private val dp: (Rect) -> List<Float>) {
    private val order = HashMap<LayoutInfo, Int>()
    private val roots = HashSet<LayoutInfo>()
    private val assigned = HashSet<Int>()

    // These tooling hooks are internal and have changed names across Compose versions.
    private val methods = HashMap<Class<*>, Map<String, java.lang.reflect.Method>>()
    private fun Any.hook(name: String) = methods.getOrPut(javaClass) {
        javaClass.methods.filter { it.parameterCount == 0 && !java.lang.reflect.Modifier.isStatic(it.modifiers) }
            .associateBy { it.name.substringBefore('$') }
    }[name]?.invoke(this)

    private fun number(node: LayoutInfo) {
        order[node] = order.size
        val children = node.hook("getZSortedChildren") as? MutableVector<*> ?: return
        for (i in 0 until children.size) number(children[i] as LayoutInfo)
    }

    fun record(node: LayoutInfo, index: Int, calls: List<MutableMap<String, Any?>>) {
        val ancestors = generateSequence(node) { it.parentInfo }
        val root = ancestors.last()
        if (roots.add(root)) runCatching { number(root) }
        // The alpha layer can be inside a padding or layout modifier.
        val hidden = ancestors.any { !it.isAttached || !it.isPlaced } || runCatching {
            (node.hook("getInnerCoordinator") ?: node).hook("isTransparent") == true
        }.getOrDefault(false)
        val clip = if (hidden) null else runCatching { dp(node.coordinates.boundsInRoot()) }.getOrNull()
        // Wrappers share their layout's order. A multi-layout group must not
        // inherit the clip or transparency of just its first child.
        var i = index
        while (assigned.add(i)) {
            val call = calls[i]
            order[node]?.let { call["order"] = it }
            if (call["bounds"] == calls[index]["bounds"] && node.width > 0 && node.height > 0) {
                if (hidden) call["hidden"] = true
                else if (clip != null && clip != call["bounds"]) call["clip"] = clip
            }
            i = call["parent"] as? Int ?: break
        }
    }
}
