package androidx.compose.ui.platform

import android.content.Context
import android.view.View
import android.view.ViewParent
import android.view.Window
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.DialogWindowProvider

/** Compose content installed by an Android window's setContentView. */
class ComposeView(context: Context) : View(context) {
    private var content by mutableStateOf<(@Composable () -> Unit)?>(null)
    override var parent: ViewParent? = null
        private set

    internal fun attachDialog(dialog: Window?) {
        parent = dialog?.let {
            object : ViewParent, DialogWindowProvider {
                override val window = it
                override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) = Unit
            }
        }
    }

    override val windowInsetsController
        get() = (parent as? DialogWindowProvider)?.window?.insetsController ?: super.windowInsetsController

    fun setContent(content: @Composable () -> Unit) { this.content = content }

    @Composable
    internal fun Content() { content?.invoke() }
}
