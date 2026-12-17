package android.os

import kotlinx.browser.window

open class ResultReceiver(private val handler: Handler?) {
    protected open fun onReceiveResult(resultCode: Int, resultData: Bundle?) {}

    fun send(resultCode: Int, resultData: Bundle?) {
        if (handler == null) onReceiveResult(resultCode, resultData)
        else window.setTimeout({
            onReceiveResult(resultCode, resultData)
            null
        }, 0)
    }
}
