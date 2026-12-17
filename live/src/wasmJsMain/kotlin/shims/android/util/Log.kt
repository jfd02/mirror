package android.util

object Log {
    const val VERBOSE = 2
    const val DEBUG = 3
    const val INFO = 4
    const val WARN = 5
    const val ERROR = 6
    const val ASSERT = 7

    fun v(tag: String?, msg: String, tr: Throwable? = null): Int = log("V", tag, msg, tr)
    fun d(tag: String?, msg: String, tr: Throwable? = null): Int = log("D", tag, msg, tr)
    fun i(tag: String?, msg: String, tr: Throwable? = null): Int = log("I", tag, msg, tr)
    fun w(tag: String?, msg: String, tr: Throwable? = null): Int = log("W", tag, msg, tr)
    fun w(tag: String?, tr: Throwable?): Int = log("W", tag, "", tr)
    fun e(tag: String?, msg: String, tr: Throwable? = null): Int = log("E", tag, msg, tr)
    fun wtf(tag: String?, msg: String, tr: Throwable? = null): Int = log("A", tag, msg, tr)
    fun isLoggable(tag: String?, level: Int): Boolean = true
    fun getStackTraceString(tr: Throwable?): String = tr?.stackTraceToString() ?: ""

    private fun log(level: String, tag: String?, msg: String, tr: Throwable?): Int {
        println("$level/$tag: $msg" + (tr?.let { "\n" + it.stackTraceToString() } ?: ""))
        return msg.length
    }
}
