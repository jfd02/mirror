package androidx.core.view

import android.view.View

fun interface OnApplyWindowInsetsListener {
    fun onApplyWindowInsets(v: View, insets: WindowInsetsCompat): WindowInsetsCompat
}

object ViewCompat {
    // AndroidX Core's compatibility overloads resolve the constant before invoking View.
    fun performHapticFeedback(view: View, feedbackConstant: Int): Boolean {
        val effect = HapticFeedbackConstantsCompat.getFeedbackConstantOrFallback(feedbackConstant)
        return effect != HapticFeedbackConstantsCompat.NO_HAPTICS && view.performHapticFeedback(effect)
    }

    fun performHapticFeedback(view: View, feedbackConstant: Int, flags: Int): Boolean {
        val effect = HapticFeedbackConstantsCompat.getFeedbackConstantOrFallback(feedbackConstant)
        return effect != HapticFeedbackConstantsCompat.NO_HAPTICS && view.performHapticFeedback(effect, flags)
    }

    fun getRootWindowInsets(view: View) = WindowInsetsCompat.toWindowInsetsCompat(view.rootWindowInsets, view)

    fun setOnApplyWindowInsetsListener(view: View, listener: OnApplyWindowInsetsListener?) {
        view.insetsListener = listener
    }

    fun requestApplyInsets(view: View) = view.requestApplyInsets()

    fun dispatchApplyWindowInsets(view: View, insets: WindowInsetsCompat): WindowInsetsCompat {
        val dispatched = WindowInsetsCompat.toWindowInsetsCompat(view.dispatchApplyWindowInsets(insets.toWindowInsets()), view)
        return view.insetsListener?.onApplyWindowInsets(view, dispatched) ?: dispatched
    }

    fun setWindowInsetsAnimationCallback(view: View, callback: WindowInsetsAnimationCompat.Callback?) {
        view.insetsAnimationCallback = callback
    }
}

fun View.updatePadding(
    left: Int = paddingLeft,
    top: Int = paddingTop,
    right: Int = paddingRight,
    bottom: Int = paddingBottom,
) = setPadding(left, top, right, bottom)
