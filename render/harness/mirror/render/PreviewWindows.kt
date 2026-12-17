package mirror.render

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.view.Gravity
import android.view.PixelCopy
import android.view.View
import android.view.WindowManager.LayoutParams
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.window.DialogWindowProvider
import java.util.concurrent.Executor
import java.util.function.Consumer
import kotlin.math.roundToInt
import androidx.compose.ui.geometry.Rect as ComposeRect

/** The Compose test rule has settled layout when this snapshot is taken on the main thread. */
internal class PreviewWindows private constructor(private val layers: List<Layer>, private val crop: Rect) {
    private class Layer(val node: SemanticsNode, view: View, displayFrame: Rect? = null, attachedFrame: Rect? = null) {
        val decor: View = view.rootView
        val params = decor.layoutParams as? LayoutParams
        val frame = Rect().also { frame ->
            val layout = params
            if (displayFrame != null && layout != null) {
                // Reproduce WindowLayout.computeFrames for the fullscreen preview display.
                val parent = attachedFrame?.takeIf { layout.flags and LayoutParams.FLAG_LAYOUT_IN_SCREEN == 0 } ?: displayFrame
                Gravity.apply(
                    layout.gravity, decor.width, decor.height, parent,
                    (layout.x + layout.horizontalMargin * parent.width()).toInt(),
                    (layout.y + layout.verticalMargin * parent.height()).toInt(),
                    frame, decor.layoutDirection,
                )
                if (layout.flags and LayoutParams.FLAG_LAYOUT_NO_LIMITS == 0) {
                    Gravity.applyDisplay(layout.gravity, displayFrame, frame, decor.layoutDirection)
                }
            } else {
                val location = IntArray(2).also(decor::getLocationOnScreen)
                frame.set(location[0], location[1], location[0] + decor.width, location[1] + decor.height)
            }
        }
        private val viewLocation = IntArray(2).also(view::getLocationInWindow)
        private val decorLocation = IntArray(2).also(decor::getLocationInWindow)
        val x = frame.left + viewLocation[0] - decorLocation[0]
        val y = frame.top + viewLocation[1] - decorLocation[1]
        val bounds = node.boundsInRoot.let {
            Rect(it.left.roundToInt(), it.top.roundToInt(), it.right.roundToInt(), it.bottom.roundToInt())
        }.apply { offset(x, y) }
    }

    val nodes get() = layers.map { it.node }
    val metadata get() = layers.map { layer ->
        val b = layer.bounds
        mapOf("type" to layer.params?.type, "bounds" to listOf(b.left - crop.left, b.top - crop.top, b.width(), b.height()))
    }

    fun semantics(resources: Resources, tokens: TokenSets) = layers.flatMap { layer ->
        val x = (crop.left - layer.x).toFloat()
        val y = (crop.top - layer.y).toFloat()
        Inspector(resources, ComposeRect(x, y, x + crop.width(), y + crop.height()), Spec.DENSITY)
            .semantics(layer.node, tokens)
    }

    fun capture(): Bitmap {
        val image = Bitmap.createBitmap(crop.width(), crop.height(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(image)
        try {
            for ((index, layer) in layers.withIndex()) {
                if (layer.bounds.isEmpty) continue
                val params = layer.params
                if (index > 0 && params != null && params.flags and LayoutParams.FLAG_DIM_BEHIND != 0) {
                    canvas.drawColor(Color.argb(params.dimAmount, 0f, 0f, 0f))
                }
                val region = Rect(layer.bounds)
                region.offset(-layer.frame.left, -layer.frame.top)
                val pixels = Bitmap.createBitmap(region.width(), region.height(), Bitmap.Config.ARGB_8888)
                try {
                    val status = PreviewPixelCopy.request(layer.decor, region, pixels)
                    check(status == PixelCopy.SUCCESS) { "Preview window PixelCopy failed with status $status" }
                    canvas.drawBitmap(
                        pixels, (layer.bounds.left - crop.left).toFloat(), (layer.bounds.top - crop.top).toFloat(), null,
                    )
                } finally {
                    pixels.recycle()
                }
            }
            return image
        } catch (failure: Throwable) {
            image.recycle()
            throw failure
        } finally {
            canvas.setBitmap(null)
        }
    }

    companion object {
        @OptIn(InternalComposeUiApi::class)
        fun fitDialogs(roots: List<SemanticsNode>): Boolean {
            var changed = false
            for (root in roots) {
                val view = (root.root as ViewRootForTest).view
                val dialog = generateSequence(view) { it.parent as? View }.filterIsInstance<DialogWindowProvider>().firstOrNull()
                    ?: continue
                val window = dialog.window
                val attrs = window.attributes
                if (attrs.width != LayoutParams.WRAP_CONTENT) continue
                val resources = view.resources
                val preferredId = resources.getIdentifier("config_prefDialogWidth", "dimen", "android")
                if (preferredId == 0) continue
                val preferred = resources.getDimensionPixelSize(preferredId)
                val decor = window.decorView
                if (preferred <= 0 || preferred >= decor.width) continue

                // ViewRootImpl.measureHierarchy tries the preferred width, then halfway
                // to the available width if the view reports MEASURED_STATE_TOO_SMALL.
                val display = resources.displayMetrics
                val height = View.MeasureSpec.makeMeasureSpec(display.heightPixels, View.MeasureSpec.AT_MOST)
                val width = listOf(preferred, (preferred + display.widthPixels) / 2).firstOrNull { candidate ->
                    decor.measure(View.MeasureSpec.makeMeasureSpec(candidate, View.MeasureSpec.AT_MOST), height)
                    decor.measuredWidthAndState and View.MEASURED_STATE_TOO_SMALL == 0
                } ?: display.widthPixels
                window.setLayout(width, attrs.height)
                changed = true
            }
            return changed
        }

        @OptIn(InternalComposeUiApi::class)
        fun find(hostNode: SemanticsNode, roots: List<SemanticsNode>): PreviewWindows? {
            val hostView = (hostNode.root as ViewRootForTest).view
            val host = Layer(hostNode, hostView)
            val layers = mutableListOf(host)
            val seen = mutableSetOf(host.decor)
            val overlays = roots.mapNotNull { node ->
                val view = (node.root as ViewRootForTest).view
                if (!view.isShown || !seen.add(view.rootView)) null else node to view
            }.sortedBy { (_, view) -> (view.rootView.layoutParams as? LayoutParams)?.type }
            for ((node, view) in overlays) {
                val layout = view.rootView.layoutParams as? LayoutParams
                val attached = layers.lastOrNull { it.decor.windowToken == layout?.token }
                val layer = Layer(node, view, host.frame, attached?.frame)
                if (!layer.bounds.isEmpty) layers += layer
            }
            if (layers.size == 1) return null
            val bounds = Rect(host.bounds)
            layers.drop(1).forEach { bounds.union(it.bounds) }
            // An empty activity is just the launch surface of a standalone overlay preview.
            return PreviewWindows(layers.filter { !it.bounds.isEmpty }, bounds)
        }
    }
}

/** Use the reference runtime's View overload even if the app's test classpath has an older Android stub. */
private object PreviewPixelCopy {
    private val builder = Class.forName("android.view.PixelCopy\$Request\$Builder")
    private val ofWindow = builder.getMethod("ofWindow", View::class.java)
    private val setSourceRect = builder.getMethod("setSourceRect", Rect::class.java)
    private val setDestinationBitmap = builder.getMethod("setDestinationBitmap", Bitmap::class.java)
    private val build = builder.getMethod("build")
    private val request = PixelCopy::class.java.getMethod("request", build.returnType, Executor::class.java, Consumer::class.java)
    private val getStatus = Class.forName("android.view.PixelCopy\$Result").getMethod("getStatus")

    fun request(view: View, region: Rect, bitmap: Bitmap): Int {
        val builder = ofWindow.invoke(null, view)
        setSourceRect.invoke(builder, region)
        setDestinationBitmap.invoke(builder, bitmap)
        var status = PixelCopy.ERROR_UNKNOWN
        request.invoke(null, build.invoke(builder), Executor(Runnable::run), Consumer<Any> { result ->
            status = getStatus.invoke(result) as Int
        })
        return status
    }
}
