package mirror.live

import androidx.compose.ui.dom.domEventOrNull
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.NavigationEventInput

// PlatformContext.Empty shares a dispatcher. A prewarmed frame must never
// receive another phone's Back, even when it was composed more recently.
internal class PreviewNavigation : NavigationEventInput(), NavigationEventDispatcherOwner {
    override val navigationEventDispatcher = NavigationEventDispatcher()
    private var enabled = false

    init { navigationEventDispatcher.addInput(this) }

    override fun onHasEnabledHandlersChanged(hasEnabledHandlers: Boolean) {
        enabled = hasEnabledHandlers
    }

    fun back(): Boolean {
        if (!enabled) return false
        dispatchOnBackCompleted()
        return true
    }
}

internal val KeyEvent.isBackPress: Boolean
    get() = type == KeyEventType.KeyDown &&
        (key == Key.Escape || key == Key.Back || domEventOrNull?.key == "BrowserBack")
