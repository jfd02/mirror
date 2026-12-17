package androidx.compose.ui.window

import android.view.WindowManager.LayoutParams

/** The Compose popup behaviors represented by Android window flags. */
@Suppress("FunctionName", "UNUSED_PARAMETER")
fun PopupProperties(
    flags: Int,
    inheritSecurePolicy: Boolean = true,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    excludeFromSystemGesture: Boolean = true,
    usePlatformDefaultWidth: Boolean = false,
    clippingEnabled: Boolean = (flags and LayoutParams.FLAG_LAYOUT_NO_LIMITS) == 0,
): PopupProperties = PopupProperties(
    focusable = (flags and LayoutParams.FLAG_NOT_FOCUSABLE) == 0,
    dismissOnBackPress = dismissOnBackPress,
    dismissOnClickOutside = dismissOnClickOutside,
    clippingEnabled = clippingEnabled,
    usePlatformDefaultWidth = usePlatformDefaultWidth,
)
