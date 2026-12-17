package android.view

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import android.content.Context
import android.graphics.Color
import android.util.AndroidRuntimeException
import androidx.compose.ui.platform.ComposeView
import mirror.live.WindowContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf

/** Appearance state for Android system bars, which lie outside the browser's frame. */
class Window(context: Context = Context()) {
    internal val children = androidx.compose.runtime.mutableStateListOf<@androidx.compose.runtime.Composable () -> Unit>()
    val insetsController = WindowInsetsController()
    internal var currentInsets by androidx.compose.runtime.mutableStateOf(WindowInsets(0))
    fun setSoftInputMode(mode: Int) { attributes.softInputMode = mode }
    val decorView: View = object : View(context) {
        override val windowInsetsController get() = insetsController

        @Suppress("UNCHECKED_CAST")
        override fun <T : View> findViewById(id: Int): T? = when (id) {
            android.R.id.content -> contentView as? T
            else -> super.findViewById(id) ?: installedViews.firstNotNullOfOrNull { it.findViewById<T>(id) }
        }
    }
    internal val contentView: ViewGroup = ViewGroup(context).apply { id = android.R.id.content }
    internal val installedViews = androidx.compose.runtime.mutableStateListOf<View>()
    internal val installedView: View? get() = installedViews.firstOrNull()
    var attributes = WindowManager.LayoutParams()
    var statusBarColor = Color.BLACK
    var navigationBarColor = Color.BLACK
    var isStatusBarContrastEnforced = false
    var isNavigationBarContrastEnforced = true
    internal var decorFitsSystemWindows by androidx.compose.runtime.mutableStateOf(true)
    val flags: Int get() = attributes.flags
    internal var activityContent by mutableStateOf<(@Composable () -> Unit)?>(null)

    internal fun installContent(view: View?) {
        installedViews.clear()
        if (view != null) installedViews.add(view)
        activityContent = { installedViews.forEach { if (it is ComposeView) it.WindowContent() } }
    }

    internal fun installContentView(view: View?) {
        installContent(view)
        requireNotNull(view) { "Cannot add a null child view to a ViewGroup" }
    }

    internal fun appendContent(view: View?) {
        installedViews.add(requireNotNull(view) { "Cannot add a null child view to a ViewGroup" })
        if (activityContent == null) activityContent = { installedViews.forEach { if (it is ComposeView) it.WindowContent() } }
    }
    private var features = (1 shl FEATURE_OPTIONS_PANEL) or (1 shl FEATURE_CONTEXT_MENU)

    fun hasFeature(featureId: Int): Boolean = features and (1 shl featureId) != 0

    fun requestFeature(featureId: Int): Boolean {
        if (activityContent != null) throw AndroidRuntimeException("requestFeature() must be called before adding content")
        val requested = features or (1 shl featureId)
        val customTitleCompatible = (1 shl FEATURE_OPTIONS_PANEL) or (1 shl FEATURE_CONTEXT_MENU) or
            (1 shl FEATURE_CUSTOM_TITLE) or (1 shl FEATURE_ACTION_MODE_OVERLAY) or
            (1 shl FEATURE_CONTENT_TRANSITIONS) or (1 shl FEATURE_ACTIVITY_TRANSITIONS)
        if (requested and (1 shl FEATURE_CUSTOM_TITLE) != 0 && requested and customTitleCompatible.inv() != 0) {
            throw AndroidRuntimeException("You cannot combine custom titles with other title features")
        }
        if (featureId == FEATURE_ACTION_BAR && hasFeature(FEATURE_NO_TITLE)) return false
        features = if (featureId == FEATURE_NO_TITLE) requested and (1 shl FEATURE_ACTION_BAR).inv() else requested
        return true
    }

    fun setFlags(flags: Int, mask: Int) {
        attributes.flags = (attributes.flags and mask.inv()) or (flags and mask)
    }

    fun addFlags(flags: Int) = setFlags(flags, flags)
    fun clearFlags(flags: Int) = setFlags(0, flags)

    companion object {
        const val FEATURE_OPTIONS_PANEL = 0
        const val FEATURE_NO_TITLE = 1
        const val FEATURE_PROGRESS = 2
        const val FEATURE_LEFT_ICON = 3
        const val FEATURE_RIGHT_ICON = 4
        const val FEATURE_INDETERMINATE_PROGRESS = 5
        const val FEATURE_CONTEXT_MENU = 6
        const val FEATURE_CUSTOM_TITLE = 7
        const val FEATURE_ACTION_BAR = 8
        const val FEATURE_ACTION_BAR_OVERLAY = 9
        const val FEATURE_ACTION_MODE_OVERLAY = 10
        const val FEATURE_SWIPE_TO_DISMISS = 11
        const val FEATURE_CONTENT_TRANSITIONS = 12
        const val FEATURE_ACTIVITY_TRANSITIONS = 13
    }
}
