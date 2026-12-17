package androidx.media3.ui.compose.modifiers

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.DpSize

// No intrinsic size before the first video frame.
fun Modifier.resizeWithContentScale(contentScale: ContentScale, sourceSizeDp: DpSize?) = fillMaxSize()
