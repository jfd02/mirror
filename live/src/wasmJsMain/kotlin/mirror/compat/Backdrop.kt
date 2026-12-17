package mirror.compat

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.isSpecified

/** Draws the app's fallback fill when the platform has no Android backdrop RenderNode. */
fun Modifier.drawBackdropFallback(shape: Shape, color: Color): Modifier = drawBehind {
    if (color.isSpecified && color.alpha > 0f) {
        drawOutline(shape.createOutline(size, layoutDirection, this), color)
    }
}
