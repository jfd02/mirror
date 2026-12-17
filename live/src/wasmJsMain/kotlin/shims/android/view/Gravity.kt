package android.view

object Gravity {
    const val NO_GRAVITY = 0
    const val CENTER_HORIZONTAL = 1
    const val LEFT = 3
    const val RIGHT = 5
    const val CENTER_VERTICAL = 16
    const val TOP = 48
    const val BOTTOM = 80
    const val CENTER = CENTER_VERTICAL or CENTER_HORIZONTAL
    const val START = 0x00800000 or LEFT
    const val END = 0x00800000 or RIGHT
    const val HORIZONTAL_GRAVITY_MASK = 7
    const val VERTICAL_GRAVITY_MASK = 112
}
