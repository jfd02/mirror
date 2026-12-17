package android.view

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

interface WindowManager {
    class LayoutParams {
        var flags: Int = 0
        var softInputMode by androidx.compose.runtime.mutableIntStateOf(0)
        var layoutInDisplayCutoutMode = LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT

        companion object {
            const val SOFT_INPUT_ADJUST_MASK = 0xf0
            const val SOFT_INPUT_ADJUST_RESIZE = 0x10
            const val SOFT_INPUT_ADJUST_PAN = 0x20
            const val SOFT_INPUT_ADJUST_NOTHING = 0x30
            const val FLAG_ALLOW_LOCK_WHILE_SCREEN_ON = 0x00000001
            const val FLAG_DIM_BEHIND = 0x00000002
            const val FLAG_BLUR_BEHIND = 0x00000004
            const val FLAG_NOT_FOCUSABLE = 0x00000008
            const val FLAG_NOT_TOUCHABLE = 0x00000010
            const val FLAG_NOT_TOUCH_MODAL = 0x00000020
            const val FLAG_TOUCHABLE_WHEN_WAKING = 0x00000040
            const val FLAG_KEEP_SCREEN_ON = 0x00000080
            const val FLAG_LAYOUT_IN_SCREEN = 0x00000100
            const val FLAG_LAYOUT_NO_LIMITS = 0x00000200
            const val FLAG_FULLSCREEN = 0x00000400
            const val FLAG_FORCE_NOT_FULLSCREEN = 0x00000800
            const val FLAG_DITHER = 0x00001000
            const val FLAG_SECURE = 0x00002000
            const val FLAG_SCALED = 0x00004000
            const val FLAG_IGNORE_CHEEK_PRESSES = 0x00008000
            const val FLAG_LAYOUT_INSET_DECOR = 0x00010000
            const val FLAG_ALT_FOCUSABLE_IM = 0x00020000
            const val FLAG_WATCH_OUTSIDE_TOUCH = 0x00040000
            const val FLAG_SHOW_WHEN_LOCKED = 0x00080000
            const val FLAG_SHOW_WALLPAPER = 0x00100000
            const val FLAG_TURN_SCREEN_ON = 0x00200000
            const val FLAG_DISMISS_KEYGUARD = 0x00400000
            const val FLAG_SPLIT_TOUCH = 0x00800000
            const val FLAG_HARDWARE_ACCELERATED = 0x01000000
            const val FLAG_LAYOUT_IN_OVERSCAN = 0x02000000
            const val FLAG_TRANSLUCENT_STATUS = 0x04000000
            const val FLAG_TRANSLUCENT_NAVIGATION = 0x08000000
            const val FLAG_LAYOUT_ATTACHED_IN_DECOR = 0x40000000
            const val FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS = Int.MIN_VALUE
            const val LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT = 0
            const val LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS = 3
        }
    }
}
