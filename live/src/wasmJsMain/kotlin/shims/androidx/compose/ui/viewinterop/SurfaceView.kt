package androidx.compose.ui.viewinterop

import android.content.Context
import android.view.SurfaceView
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

/** Reserve the surface slot while the player is waiting for video output. */
@Composable
fun <T : SurfaceView> AndroidView(
    factory: (Context) -> T,
    modifier: Modifier = Modifier,
    onRelease: (T) -> Unit = {},
    update: (T) -> Unit = {},
) {
    val context = LocalContext.current
    val view = remember(context) { factory(context) }
    DisposableEffect(view) { onDispose { onRelease(view) } }
    SideEffect { update(view) }
    Spacer(modifier)
}
