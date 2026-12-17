package mirror.live

import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal class PlacedPlaceholder(val label: String, val reason: String) {
    var coordinates: LayoutCoordinates? = null
}

internal val LocalPreviewPlaceholders = staticCompositionLocalOf<MutableSet<PlacedPlaceholder>?> { null }

@Composable
fun unportedComposable(label: String, diagnostic: String, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val placeholders = LocalPreviewPlaceholders.current
    val placement = remember(label, diagnostic) { PlacedPlaceholder(label, diagnostic) }
    DisposableEffect(placeholders, placement) {
        placeholders?.add(placement)
        onDispose { placeholders?.remove(placement) }
    }
    Layout(
        content = {},
        modifier = modifier.defaultMinSize(minWidth = 96.dp, minHeight = 40.dp)
            .onPlaced { placement.coordinates = it }
            .drawBehind {
                drawRect(Color(0xFFE4E5E7))
                val padding = 6.dp.toPx()
                val width = (size.width - 2 * padding).toInt()
                if (width > 0) {
                    val text = measurer.measure(label, style = TextStyle(color = Color(0xFF42464D), fontSize = 11.sp),
                        overflow = TextOverflow.Ellipsis, softWrap = false, maxLines = 1, constraints = Constraints(maxWidth = width))
                    if (text.size.height <= size.height) {
                        drawText(text, topLeft = Offset(padding, (size.height - text.size.height) / 2))
                    }
                }
            }
    ) { _, constraints -> layout(constraints.minWidth, constraints.minHeight) {} }
}
