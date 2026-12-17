package androidx.core.content

import android.content.SharedPreferences

/** androidx.core's edit block: applies by default and commits when asked. */
inline fun SharedPreferences.edit(commit: Boolean = false, action: SharedPreferences.Editor.() -> Unit) {
    val editor = edit()
    editor.action()
    if (commit) editor.commit() else editor.apply()
}
