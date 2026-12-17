package mirror.live

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.center

/** Keep the recording's origin fixed on the board as secondary windows come and go.
 * Compose positions every layer in the virtual device's coordinates. A preview
 * consisting solely of a dialog is anchored at that dialog, even with a menu
 * or keyboard above it. A dialog over app content dims the entire screen. */
internal fun windowCrop(screen: IntSize, frame: IntRect?, windows: List<SemanticsNode>, keyboardVisible: Boolean): PreviewCrop {
    val device = IntRect(IntOffset.Zero, screen)
    val standalone = frame == null && windows.first().config.contains(SemanticsProperties.IsDialog)
    val anchor = frame ?: windows.first().overlayBounds() ?: device
    // Keep the phone fixed throughout the inset animation. A standalone
    // dialog is centered at rest, then Compose moves it above the keys.
    if (keyboardVisible) {
        val origin = if (standalone) device.center - anchor.size.center else anchor.topLeft
        return PreviewCrop(device, IntOffset.Zero, true, offset = -origin)
    }
    val modal = !standalone && windows.any { it.config.contains(SemanticsProperties.IsDialog) }
    var bounds = if (modal) device else anchor
    if (!modal) {
        for (window in windows) {
            val rect = window.overlayBounds() ?: continue
            bounds = IntRect(
                minOf(bounds.left, rect.left), minOf(bounds.top, rect.top),
                maxOf(bounds.right, rect.right), maxOf(bounds.bottom, rect.bottom),
            )
        }
    }
    val visible = bounds.intersect(device)
    return PreviewCrop(IntRect(IntOffset.Zero, visible.size), visible.topLeft, true,
        offset = visible.topLeft - anchor.topLeft)
}
