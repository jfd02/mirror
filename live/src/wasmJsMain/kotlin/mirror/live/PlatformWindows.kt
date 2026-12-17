package mirror.live

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import android.view.Window
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import kotlinx.coroutines.flow.first

internal val Context.hostWindow: Window?
    get() = when (this) {
        is Activity -> window
        is ContextWrapper -> baseContext.hostWindow
        else -> null
    }

// Activity-local and ordered by show(), just like Compose's scene layers.
@Composable
internal fun Window.PlatformWindows() {
    for (content in children) key(content) { content() }
}

@Composable
internal fun View.WindowContent(width: Int = -2, height: Int = -2) {
    DisposableEffect(this) {
        attachedToPreview = true
        onDispose { attachedToPreview = false }
    }
    val modifier = with(LocalDensity.current) {
        var result: Modifier = Modifier
        if (width == -1) result = result.fillMaxWidth()
        if (height == -1) result = result.fillMaxHeight()
        if (width > 0) result = result.width(width.toDp())
        if (height > 0) result = result.height(height.toDp())
        result
    }
    CompositionLocalProvider(LocalView provides this) {
        Box(modifier.onGloballyPositioned { windowBounds = it.boundsInWindow().roundToIntRect() }) {
            if (this@WindowContent is ComposeView) Content()
        }
    }
}

// ADJUST_PAN keeps the original measurement. Track focus in content coordinates
// so the translation itself never feeds back into the next inset calculation.
@Composable
internal fun PanDialog(content: @Composable () -> Unit) {
    val screen = LocalWindowInfo.current.containerSize.height
    val keyboard = LocalSoftwareKeyboardController.current as? PreviewIme
    var bottom by remember { mutableIntStateOf(0) }
    var topInRoot by remember { mutableIntStateOf(0) }
    val request = keyboard?.request
    LaunchedEffect(request) {
        bottom = 0
        if (request != null) {
            val rect = snapshotFlow { request.textFieldRectInRoot() }.first { it != null && !it.isEmpty }
            bottom = checkNotNull(rect).bottom.toInt() - topInRoot
        }
    }
    Box(Modifier.layout { measurable, constraints ->
        val child = measurable.measure(constraints)
        val top = (screen - child.height) / 2
        val visible = screen - (keyboard?.bottom ?: 0)
        val shift = if (bottom == 0) 0 else (top + bottom + 4.dp.roundToPx() - visible).coerceAtLeast(0)
        // Dialog centers its layer. Extend it equally up and down to keep
        // the panned content inside the layer's hit region.
        val height = (child.height + 2 * shift).coerceAtMost(screen)
        layout(child.width, height) { child.place(0, top - shift - (screen - height) / 2) }
    }.onGloballyPositioned { topInRoot = it.positionInRoot().y.toInt() }) { content() }
}
