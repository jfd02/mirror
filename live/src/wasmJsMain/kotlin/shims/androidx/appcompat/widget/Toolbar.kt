package androidx.appcompat.widget

import android.content.Context
import android.util.AttributeSet
import android.view.View

/** Toolbar state available to an activity's support action bar. */
open class Toolbar(context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0) : View(context) {
    var title: CharSequence? = null
    var subtitle: CharSequence? = null
}
