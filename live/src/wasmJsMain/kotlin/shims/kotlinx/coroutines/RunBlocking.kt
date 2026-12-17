package kotlinx.coroutines

import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

/**
 * The browser cannot block. Previews use runBlocking to read fake repositories, which complete without really
 * suspending once Dispatchers.IO is unconfined (see mirror.compat), so run the block in place and return.
 */
fun <T> runBlocking(context: CoroutineContext = EmptyCoroutineContext, block: suspend CoroutineScope.() -> T): T {
    val ctx = context + Dispatchers.Unconfined
    var outcome: Result<T>? = null
    block.startCoroutine(CoroutineScope(ctx), Continuation(ctx) { outcome = it })
    val done = outcome ?: throw IllegalStateException("runBlocking: the block suspended, and the browser cannot block")
    return done.getOrThrow()
}
