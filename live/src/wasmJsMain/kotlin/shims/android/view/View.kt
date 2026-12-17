package android.view

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.Drawable
import android.os.IBinder
import androidx.metrics.performance.PerformanceMetricsState

/** The host view exposed to Compose code for context and view-side effects. */
open class View(
    val context: Context,
    open val isInEditMode: Boolean = false,
) {
    internal var windowBounds by androidx.compose.runtime.mutableStateOf(androidx.compose.ui.unit.IntRect.Zero)
    val resources get() = context.resources
    open val isHardwareAccelerated: Boolean get() = context.isHardwareAccelerated
    open val parent: ViewParent? get() = null
    open val rootWindowInsets get() = (context as? Activity)?.window?.takeIf { it.insetsController.keyboard != null }?.currentInsets
        ?: WindowInsets.current()
    internal var insetsListener: androidx.core.view.OnApplyWindowInsetsListener? = null
    internal var insetsAnimationCallback: androidx.core.view.WindowInsetsAnimationCompat.Callback? = null
    open fun requestApplyInsets() {
        val insets = dispatchApplyWindowInsets(rootWindowInsets)
        insetsListener?.onApplyWindowInsets(this, androidx.core.view.WindowInsetsCompat.toWindowInsetsCompat(insets, this))
    }
    val viewTreeObserver: ViewTreeObserver by lazy { ViewTreeObserver() }
    val windowToken: IBinder by lazy { WindowToken(this) }
    open val windowInsetsController: WindowInsetsController?
        get() = (context as? Activity)?.window?.insetsController

    fun interface OnApplyWindowInsetsListener {
        fun onApplyWindowInsets(view: View, insets: WindowInsets): WindowInsets
    }

    private var platformInsetsListener: OnApplyWindowInsetsListener? = null

    fun setOnApplyWindowInsetsListener(listener: OnApplyWindowInsetsListener?) {
        platformInsetsListener = listener
    }

    fun dispatchApplyWindowInsets(insets: WindowInsets): WindowInsets =
        platformInsetsListener?.onApplyWindowInsets(this, insets) ?: insets

    var keepScreenOn: Boolean = false
    var background: Drawable? = null
    var transitionName: String? = null
    var outlineProvider: ViewOutlineProvider? = ViewOutlineProvider.BACKGROUND
    var id: Int = NO_ID
    var paddingLeft: Int = 0
        private set
    var paddingTop: Int = 0
        private set
    var paddingRight: Int = 0
        private set
    var paddingBottom: Int = 0
        private set

    fun setPadding(left: Int, top: Int, right: Int, bottom: Int) {
        paddingLeft = left
        paddingTop = top
        paddingRight = right
        paddingBottom = bottom
    }

    @Suppress("UNCHECKED_CAST")
    open fun <T : View> findViewById(id: Int): T? = if (id != NO_ID && this.id == id) this as? T else null
    var isHapticFeedbackEnabled: Boolean = true
    internal var attachedToPreview: Boolean = false
    internal val performanceMetrics by lazy { PerformanceMetricsState.Holder() }

    // ShadowView acknowledges the one-argument API without invoking the vibration service.
    open fun performHapticFeedback(feedbackConstant: Int): Boolean {
        context.reportHapticFeedback(feedbackConstant)
        return true
    }

    open fun performHapticFeedback(feedbackConstant: Int, flags: Int): Boolean {
        if (!attachedToPreview || feedbackConstant == HapticFeedbackConstants.NO_HAPTICS) return false
        if (!isHapticFeedbackEnabled && flags and HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING == 0) return false
        context.reportHapticFeedback(feedbackConstant)
        return true
    }

    companion object {
        const val NO_ID = -1
        const val LAYOUT_DIRECTION_LTR = 0
        const val LAYOUT_DIRECTION_RTL = 1
        const val DRAG_FLAG_GLOBAL = 1 shl 8
    }
}

private fun Context.reportHapticFeedback(constant: Int) {
    when (val report = previewHapticFeedback) {
        null -> when (this) {
            is ContextWrapper -> baseContext.reportHapticFeedback(constant)
            is ContextThemeWrapper -> baseContext.reportHapticFeedback(constant)
            else -> Unit
        }
        else -> report(constant)
    }
}

internal class WindowToken(val view: View) : IBinder

interface ViewParent {
    fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean)
}
