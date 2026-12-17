package androidx.xr.compose.platform

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.xr.runtime.Session

// Ordinary browser previews are hosted in a flat window without an Android XR session.
class SpatialCapabilities internal constructor() {
    val isSpatialUiEnabled: Boolean get() = false
}

class SpatialConfiguration internal constructor() {
    fun requestHomeSpaceMode() = Unit
    fun requestFullSpaceMode() = Unit
}

val LocalSession = staticCompositionLocalOf<Session?> { null }
val LocalSpatialCapabilities = staticCompositionLocalOf { SpatialCapabilities() }
val LocalSpatialConfiguration = staticCompositionLocalOf { SpatialConfiguration() }
