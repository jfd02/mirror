package androidx.appcompat.app

import androidx.appcompat.widget.Toolbar

open class ActionBar internal constructor(private val toolbar: Toolbar? = null) {
    open var title: CharSequence? = toolbar?.title
        set(value) { field = value; toolbar?.title = value }
    open var subtitle: CharSequence? = toolbar?.subtitle
        set(value) { field = value; toolbar?.subtitle = value }
    var displayOptions: Int = DISPLAY_SHOW_TITLE
        private set
    var isShowing: Boolean = true
        private set

    fun setDisplayOptions(options: Int) = setDisplayOptions(options, -1)
    fun setDisplayOptions(options: Int, mask: Int) {
        displayOptions = (displayOptions and mask.inv()) or (options and mask)
    }

    fun setDisplayHomeAsUpEnabled(enabled: Boolean) =
        setDisplayOptions(if (enabled) DISPLAY_HOME_AS_UP else 0, DISPLAY_HOME_AS_UP)

    fun setDisplayShowTitleEnabled(enabled: Boolean) =
        setDisplayOptions(if (enabled) DISPLAY_SHOW_TITLE else 0, DISPLAY_SHOW_TITLE)

    fun show() { isShowing = true }
    fun hide() { isShowing = false }

    companion object {
        const val DISPLAY_USE_LOGO = 1
        const val DISPLAY_SHOW_HOME = 2
        const val DISPLAY_HOME_AS_UP = 4
        const val DISPLAY_SHOW_TITLE = 8
        const val DISPLAY_SHOW_CUSTOM = 16
    }
}
