package mirror.compat

import android.graphics.RenderNode
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.skiaImageFilter
import org.jetbrains.skia.Canvas

fun Canvas.drawRenderNode(node: RenderNode) = node.draw(this)

fun RenderEffect.asAndroidRenderEffect(): android.graphics.RenderEffect =
    android.graphics.RenderEffect.fromSkia(checkNotNull(skiaImageFilter))
