@file:Suppress("DEPRECATION_ERROR")

package mirror.compat

import androidx.compose.foundation.onFocusedBoundsChanged as legacyOnFocusedBoundsChanged
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates

/** Preserve the legacy Android callback for source that still imports this Compose API. */
fun Modifier.onFocusedBoundsChanged(onPositioned: (LayoutCoordinates?) -> Unit): Modifier =
    legacyOnFocusedBoundsChanged(onPositioned)
