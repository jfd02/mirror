package androidx.core.view

import android.view.View

/** The browser host lays out its viewport before publishing its view to preview code. */
inline fun View.doOnLayout(action: (View) -> Unit) = action(this)
