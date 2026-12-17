package androidx.core.content

import android.content.Context
import java.util.concurrent.Executor
import kotlinx.browser.window

object ContextCompat {
    fun getColor(context: Context, id: Int): Int = context.getColor(id)

    fun checkSelfPermission(context: Context, permission: String): Int = context.checkSelfPermission(permission)

    fun getMainExecutor(context: Context): Executor = Executor { command ->
        window.setTimeout({
            command()
            null
        }, 0)
    }
}

inline fun <reified T : Any> Context.getSystemService(): T? = getSystemService(T::class)
