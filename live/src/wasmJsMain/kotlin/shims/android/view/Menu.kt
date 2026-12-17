package android.view

import android.content.Context

/** Options menu handles passed to Android window and fragment callbacks. */
interface Menu {
    fun add(title: CharSequence): MenuItem
    fun add(titleRes: Int): MenuItem
    fun add(groupId: Int, itemId: Int, order: Int, title: CharSequence): MenuItem
    fun add(groupId: Int, itemId: Int, order: Int, titleRes: Int): MenuItem
    fun findItem(id: Int): MenuItem?
    fun getItem(index: Int): MenuItem
    fun size(): Int
    fun removeItem(id: Int)
    fun clear()
}

interface MenuItem {
    val itemId: Int
    val groupId: Int
    val order: Int
    val title: CharSequence?
    val isVisible: Boolean
    val isEnabled: Boolean
    val isChecked: Boolean
    fun setTitle(title: CharSequence?): MenuItem
    fun setVisible(visible: Boolean): MenuItem
    fun setEnabled(enabled: Boolean): MenuItem
    fun setChecked(checked: Boolean): MenuItem
}

open class MenuInflater(context: Context) {
    // Preview windows have no native menu resource inflation.
    open fun inflate(menuRes: Int, menu: Menu) {}
}
