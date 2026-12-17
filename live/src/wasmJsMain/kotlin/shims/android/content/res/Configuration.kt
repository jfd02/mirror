package android.content.res

import android.text.TextUtils
import androidx.core.os.LocaleListCompat
import java.util.Locale

/** The fields Compose code reads; defaults describe the 411×891 dp, 2x preview window. */
class Configuration(
    var uiMode: Int = UI_MODE_TYPE_NORMAL or UI_MODE_NIGHT_NO,
    var screenWidthDp: Int = 411,
    var screenHeightDp: Int = 891,
    var smallestScreenWidthDp: Int = 411,
    var densityDpi: Int = 320,
    var fontScale: Float = 1f,
    var orientation: Int = ORIENTATION_PORTRAIT,
    var locale: Locale = Locale.getDefault(),
    var screenLayout: Int = 0,
    var fontWeightAdjustment: Int = FONT_WEIGHT_ADJUSTMENT_UNDEFINED,
    var keyboard: Int = KEYBOARD_UNDEFINED,
    var keyboardHidden: Int = KEYBOARDHIDDEN_UNDEFINED,
    var hardKeyboardHidden: Int = HARDKEYBOARDHIDDEN_UNDEFINED,
) {
    constructor(other: Configuration) : this(
        other.uiMode, other.screenWidthDp, other.screenHeightDp, other.smallestScreenWidthDp,
        other.densityDpi, other.fontScale, other.orientation, other.locale, other.screenLayout,
        other.fontWeightAdjustment, other.keyboard, other.keyboardHidden, other.hardKeyboardHidden,
    )

    val isNightModeActive: Boolean get() = uiMode and UI_MODE_NIGHT_MASK == UI_MODE_NIGHT_YES
    val layoutDirection: Int get() = TextUtils.getLayoutDirectionFromLocale(locale)
    val isScreenRound: Boolean get() = screenLayout and SCREENLAYOUT_ROUND_MASK == SCREENLAYOUT_ROUND_YES
    val locales: LocaleListCompat get() = LocaleListCompat.create(locale)

    companion object {
        const val FONT_WEIGHT_ADJUSTMENT_UNDEFINED = Int.MAX_VALUE
        const val UI_MODE_TYPE_MASK = 15
        const val UI_MODE_TYPE_UNDEFINED = 0
        const val UI_MODE_TYPE_NORMAL = 1
        const val UI_MODE_TYPE_DESK = 2
        const val UI_MODE_TYPE_CAR = 3
        const val UI_MODE_TYPE_TELEVISION = 4
        const val UI_MODE_TYPE_APPLIANCE = 5
        const val UI_MODE_TYPE_WATCH = 6
        const val UI_MODE_TYPE_VR_HEADSET = 7
        const val UI_MODE_NIGHT_MASK = 48
        const val UI_MODE_NIGHT_UNDEFINED = 0
        const val UI_MODE_NIGHT_NO = 16
        const val UI_MODE_NIGHT_YES = 32
        const val ORIENTATION_UNDEFINED = 0
        const val ORIENTATION_PORTRAIT = 1
        const val ORIENTATION_LANDSCAPE = 2
        const val ORIENTATION_SQUARE = 3
        const val KEYBOARD_UNDEFINED = 0
        const val KEYBOARD_NOKEYS = 1
        const val KEYBOARD_QWERTY = 2
        const val KEYBOARD_12KEY = 3
        const val KEYBOARDHIDDEN_UNDEFINED = 0
        const val KEYBOARDHIDDEN_NO = 1
        const val KEYBOARDHIDDEN_YES = 2
        const val KEYBOARDHIDDEN_SOFT = 3
        const val HARDKEYBOARDHIDDEN_UNDEFINED = 0
        const val HARDKEYBOARDHIDDEN_NO = 1
        const val HARDKEYBOARDHIDDEN_YES = 2
        const val SCREENLAYOUT_SIZE_MASK = 15
        const val SCREENLAYOUT_SIZE_NORMAL = 2
        const val SCREENLAYOUT_SIZE_LARGE = 3
        const val SCREENLAYOUT_SIZE_XLARGE = 4
        const val SCREENLAYOUT_ROUND_MASK = 0x300
        const val SCREENLAYOUT_ROUND_YES = 0x200
    }
}
