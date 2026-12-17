package android.view

/** Single-pointer Android input event, in local pixels and uptime milliseconds. */
class MotionEvent internal constructor(
    val action: Int,
    val x: Float,
    val y: Float,
    val downTime: Long,
    val eventTime: Long,
) {
    val actionMasked get() = action and ACTION_MASK
    val pointerCount get() = 1

    companion object {
        const val AXIS_SCROLL = 26
        const val ACTION_MASK = 0xff
        const val ACTION_DOWN = 0
        const val ACTION_UP = 1
        const val ACTION_MOVE = 2
        const val ACTION_CANCEL = 3
    }
}
