package android.widget

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import mirror.live.WindowContent
import mirror.live.hostWindow

/** Android window coordinates and offsets are physical pixels. */
open class PopupWindow(contentView: View? = null, width: Int = -2, height: Int = -2, focusable: Boolean = false) {
    constructor(context: Context) : this()
    constructor(width: Int, height: Int) : this(null, width, height)
    var contentView by mutableStateOf(contentView)
    var width by mutableStateOf(width)
    var height by mutableStateOf(height)
    var isFocusable by mutableStateOf(focusable)
    var isOutsideTouchable by mutableStateOf(false)
    var isClippingEnabled by mutableStateOf(true)
    private var host: Window? = null
    val isShowing get() = host != null
    fun interface OnDismissListener { fun onDismiss() }
    private var listener: OnDismissListener? = null
    fun setOnDismissListener(listener: OnDismissListener?) { this.listener = listener }

    private var position by mutableStateOf<PopupPositionProvider?>(null)
    private val content: @Composable () -> Unit = {
        Popup(popupPositionProvider = checkNotNull(position), onDismissRequest = ::dismiss,
            properties = PopupProperties(focusable = isFocusable, clippingEnabled = isClippingEnabled,
                dismissOnClickOutside = isFocusable || isOutsideTouchable)) {
            contentView?.WindowContent(width, height)
        }
    }

    fun showAsDropDown(anchor: View, xoff: Int = 0, yoff: Int = 0, gravity: Int = Gravity.START) =
        show(anchor, gravity, xoff, yoff, true)

    fun showAtLocation(parent: View, gravity: Int, x: Int, y: Int) = show(parent, gravity, x, y, false)

    private fun show(view: View, gravity: Int, x: Int, y: Int, dropdown: Boolean) {
        if (isShowing || contentView == null) return
        val window = view.context.hostWindow ?: return
        position = object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize,
            ): IntOffset {
                val rect = if (dropdown) view.windowBounds else IntRect(IntOffset.Zero, windowSize)
                val dx = rect.width - popupContentSize.width
                val dy = rect.height - popupContentSize.height
                val horizontal = when (gravity and (Gravity.START or Gravity.END)) {
                    Gravity.END -> if (layoutDirection == LayoutDirection.Rtl) Gravity.LEFT else Gravity.RIGHT
                    Gravity.START -> if (layoutDirection == LayoutDirection.Rtl) Gravity.RIGHT else Gravity.LEFT
                    else -> gravity and Gravity.HORIZONTAL_GRAVITY_MASK
                }
                val left = when (horizontal) {
                    Gravity.RIGHT -> if (dropdown) dx + x else dx - x
                    Gravity.CENTER_HORIZONTAL -> dx / 2 + x
                    else -> x
                }
                val top = if (dropdown) {
                    val below = rect.bottom + y
                    if (below + popupContentSize.height > windowSize.height && rect.top >= popupContentSize.height)
                        rect.top - popupContentSize.height + y else below
                } else when (gravity and Gravity.VERTICAL_GRAVITY_MASK) {
                    Gravity.BOTTOM -> dy - y
                    Gravity.CENTER_VERTICAL -> dy / 2 + y
                    else -> y
                }
                return IntOffset(rect.left + left, top)
            }
        }
        host = window
        window.children.add(content)
    }

    open fun dismiss() {
        val window = host ?: return
        host = null
        window.children.remove(content)
        listener?.onDismiss()
    }
}
