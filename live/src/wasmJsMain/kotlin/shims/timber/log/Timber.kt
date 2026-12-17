package timber.log

import android.util.Log
import mirror.compat.format

class Timber private constructor() {
    abstract class Tree {
        protected open fun isLoggable(tag: String?, priority: Int): Boolean = true
        protected abstract fun log(priority: Int, tag: String?, message: String, t: Throwable?)

        internal fun dispatch(priority: Int, tag: String?, t: Throwable?, message: String?, args: Array<out Any?>) {
            if (!isLoggable(tag, priority) || message.isNullOrEmpty() && t == null) return
            val formatted = when {
                message.isNullOrEmpty() -> t!!.stackTraceToString()
                args.isEmpty() -> message
                else -> message.format(*args)
            }
            log(priority, tag, formatted, t)
        }
    }

    companion object Forest {
        private val trees = mutableListOf<Tree>()
        private var nextTag: String? = null

        fun plant(tree: Tree) {
            trees += tree
        }

        fun tag(tag: String): Forest {
            nextTag = tag
            return this
        }

        fun v(message: String, vararg args: Any?) = emit(Log.VERBOSE, null, message, args)
        fun d(message: String, vararg args: Any?) = emit(Log.DEBUG, null, message, args)
        fun i(message: String, vararg args: Any?) = emit(Log.INFO, null, message, args)
        fun w(message: String, vararg args: Any?) = emit(Log.WARN, null, message, args)
        fun e(message: String, vararg args: Any?) = emit(Log.ERROR, null, message, args)
        fun v(t: Throwable?, message: String? = null, vararg args: Any?) = emit(Log.VERBOSE, t, message, args)
        fun d(t: Throwable?, message: String? = null, vararg args: Any?) = emit(Log.DEBUG, t, message, args)
        fun i(t: Throwable?, message: String? = null, vararg args: Any?) = emit(Log.INFO, t, message, args)
        fun w(t: Throwable?, message: String? = null, vararg args: Any?) = emit(Log.WARN, t, message, args)
        fun e(t: Throwable?, message: String? = null, vararg args: Any?) = emit(Log.ERROR, t, message, args)

        private fun emit(priority: Int, t: Throwable?, message: String?, args: Array<out Any?>) {
            val tag = nextTag
            nextTag = null
            trees.toList().forEach { it.dispatch(priority, tag, t, message, args) }
        }
    }
}
