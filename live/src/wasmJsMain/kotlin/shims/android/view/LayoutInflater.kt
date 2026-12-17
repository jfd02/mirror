package android.view

import android.content.Context

/** Context handle for Android view factory callbacks. */
class LayoutInflater private constructor(val context: Context) {
    companion object {
        fun from(context: Context): LayoutInflater = LayoutInflater(context)
    }
}
