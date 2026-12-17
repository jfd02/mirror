package androidx.compose.material3

/**
 * The Android overload configures the sheet dialog's system bar icons.
 * Browser sheets have no system bars of their own. Both dismissal policies
 * still belong to the sheet, and the parent window must remain untouched.
 */
@Suppress("UNUSED_PARAMETER")
@ExperimentalMaterial3Api
fun ModalBottomSheetProperties(
    isAppearanceLightStatusBars: Boolean,
    isAppearanceLightNavigationBars: Boolean,
    shouldDismissOnBackPress: Boolean = true,
    shouldDismissOnClickOutside: Boolean = true,
): ModalBottomSheetProperties = ModalBottomSheetProperties(
    shouldDismissOnBackPress = shouldDismissOnBackPress,
    shouldDismissOnClickOutside = shouldDismissOnClickOutside,
)
