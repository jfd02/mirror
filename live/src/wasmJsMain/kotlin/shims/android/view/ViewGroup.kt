package android.view

import android.content.Context
import android.view.accessibility.AccessibilityEvent

/** Content handle and layout parameters used by Activity APIs. */
open class ViewGroup(context: Context) : View(context), ViewParent {
    private var explicitLayoutMode: Int? = null
    private var explicitTransitionGroup: Boolean? = null

    var layoutMode: Int
        get() = explicitLayoutMode ?: (parent as? ViewGroup)?.layoutMode ?: LAYOUT_MODE_CLIP_BOUNDS
        set(value) { explicitLayoutMode = value.takeUnless { it == -1 } }

    val isTransitionGroup: Boolean
        get() = explicitTransitionGroup ?: (background != null || transitionName != null ||
            (outlineProvider != null && outlineProvider !== ViewOutlineProvider.BACKGROUND))

    var isMotionEventSplittingEnabled: Boolean = true

    fun setTransitionGroup(isTransitionGroup: Boolean) { explicitTransitionGroup = isTransitionGroup }
    protected open fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {}
    open fun getNestedScrollAxes(): Int = 0
    open fun onRequestSendAccessibilityEvent(child: View, event: AccessibilityEvent): Boolean = true
    override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {}

    companion object {
        const val LAYOUT_MODE_CLIP_BOUNDS = 0
        const val LAYOUT_MODE_OPTICAL_BOUNDS = 1
    }

    open class LayoutParams(var width: Int, var height: Int) {
        companion object {
            const val MATCH_PARENT = -1
            const val WRAP_CONTENT = -2
        }
    }
}
