package androidx.core.app

import android.os.Bundle

open class ActivityOptionsCompat protected constructor() {
    open fun toBundle(): Bundle? = null

    companion object {
        fun makeBasic(): ActivityOptionsCompat = ActivityOptionsCompat()
    }
}
