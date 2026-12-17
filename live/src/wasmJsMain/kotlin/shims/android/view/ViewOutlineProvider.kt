package android.view

import android.graphics.Outline

abstract class ViewOutlineProvider {
    abstract fun getOutline(view: View, outline: Outline)

    companion object {
        val BACKGROUND: ViewOutlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                val bounds = view.background?.bounds ?: view.windowBounds.let {
                    android.graphics.Rect(0, 0, it.width, it.height)
                }
                outline.setRect(bounds.left, bounds.top, bounds.right, bounds.bottom)
            }
        }

        val BOUNDS: ViewOutlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRect(0, 0, view.windowBounds.width, view.windowBounds.height)
            }
        }

        val PADDED_BOUNDS: ViewOutlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRect(view.paddingLeft, view.paddingTop,
                    view.windowBounds.width - view.paddingRight, view.windowBounds.height - view.paddingBottom)
            }
        }
    }
}
