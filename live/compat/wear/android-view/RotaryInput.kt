package android.view

import android.content.Context
import kotlin.math.roundToInt

object InputDevice {
    const val SOURCE_ROTARY_ENCODER = 0x00400000
}


class ViewConfiguration private constructor(density: Float) {
    val scaledMinimumFlingVelocity = (50 * density).roundToInt()
    val scaledMaximumFlingVelocity = (8000 * density).roundToInt()

    fun getScaledMinimumFlingVelocity(inputDeviceId: Int, axis: Int, source: Int): Int =
        scaledMinimumFlingVelocity

    fun getScaledMaximumFlingVelocity(inputDeviceId: Int, axis: Int, source: Int): Int =
        scaledMaximumFlingVelocity

    companion object {
        fun get(context: Context): ViewConfiguration = ViewConfiguration(context.resources.displayMetrics.density)
    }
}
