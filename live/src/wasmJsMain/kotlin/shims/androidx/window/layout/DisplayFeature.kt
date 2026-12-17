package androidx.window.layout

import android.graphics.Rect

interface DisplayFeature {
    val bounds: Rect
}

interface FoldingFeature : DisplayFeature {
    val isSeparating: Boolean
    val occlusionType: OcclusionType
    val orientation: Orientation
    val state: State

    enum class OcclusionType { NONE, FULL }
    enum class Orientation { VERTICAL, HORIZONTAL }
    enum class State { FLAT, HALF_OPENED }
}
