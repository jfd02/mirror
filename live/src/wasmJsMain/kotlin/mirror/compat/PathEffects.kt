package mirror.compat

import androidx.compose.ui.graphics.PathEffect

// Skia returns no effect for an invalid radius. Android accepts that native null handle.
fun androidCornerPathEffect(radius: Float): PathEffect? =
    if (radius > 0f && radius.isFinite()) PathEffect.cornerPathEffect(radius) else null
