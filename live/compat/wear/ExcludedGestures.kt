package androidx.compose.foundation

import androidx.compose.ui.Modifier

/** There is no Android system gesture region around the browser's preview frame. */
fun Modifier.systemGestureExclusion(): Modifier = this
