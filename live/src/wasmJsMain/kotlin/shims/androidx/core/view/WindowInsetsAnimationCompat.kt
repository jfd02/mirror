package androidx.core.view

import android.view.animation.Interpolator
import androidx.core.graphics.Insets

class WindowInsetsAnimationCompat(
    val typeMask: Int,
    val interpolator: Interpolator?,
    val durationMillis: Long,
) {
    var fraction = 0f
    val interpolatedFraction get() = interpolator?.getInterpolation(fraction) ?: fraction
    var alpha = 1f

    class BoundsCompat(val lowerBound: Insets, val upperBound: Insets)

    abstract class Callback(val dispatchMode: Int) {
        open fun onPrepare(animation: WindowInsetsAnimationCompat) {}
        open fun onStart(animation: WindowInsetsAnimationCompat, bounds: BoundsCompat): BoundsCompat = bounds
        abstract fun onProgress(
            insets: WindowInsetsCompat,
            runningAnimations: MutableList<WindowInsetsAnimationCompat>,
        ): WindowInsetsCompat
        open fun onEnd(animation: WindowInsetsAnimationCompat) {}

        companion object {
            const val DISPATCH_MODE_STOP = 0
            const val DISPATCH_MODE_CONTINUE_ON_SUBTREE = 1
        }
    }
}
