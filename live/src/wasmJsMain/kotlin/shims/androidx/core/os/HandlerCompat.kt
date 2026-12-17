package androidx.core.os

import android.os.Handler
import android.os.Looper

object HandlerCompat {
    fun createAsync(looper: Looper): Handler = Handler(looper)
}
