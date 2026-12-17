package androidx.compose.ui.graphics

import android.graphics.Rect
import androidx.compose.ui.geometry.Rect as ComposeRect

fun Rect.toComposeRect(): ComposeRect =
    ComposeRect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())
