package mirror.compat.compose

import mirror.live.AndroidDensity

typealias Density = androidx.compose.ui.unit.Density

/** Compose Android's Density factory supplies the same sp conversion as LocalDensity. */
fun Density(density: Float, fontScale: Float = 1f): Density = AndroidDensity(density, fontScale)
