package mirror.live

import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.DisposableHandle
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.Runnable

/** Uses the frozen Compose clock for coroutine delays inside a verification scene. */
@OptIn(InternalCoroutinesApi::class)
internal class PreviewDispatcher : CoroutineDispatcher(), Delay {
    private class Timer(val dueMillis: Long, val block: Runnable)

    private val timers = mutableListOf<Timer>()
    private var nowMillis = 0L

    override fun isDispatchNeeded(context: CoroutineContext) = false

    override fun dispatch(context: CoroutineContext, block: Runnable) = Dispatchers.Unconfined.dispatch(context, block)

    override fun scheduleResumeAfterDelay(timeMillis: Long, continuation: CancellableContinuation<Unit>) {
        val pending = schedule(timeMillis, Runnable { continuation.resume(Unit) })
        continuation.invokeOnCancellation { pending.dispose() }
    }

    override fun invokeOnTimeout(timeMillis: Long, block: Runnable, context: CoroutineContext): DisposableHandle =
        schedule(timeMillis, block)

    private fun schedule(timeMillis: Long, block: Runnable): DisposableHandle {
        val timer = Timer(nowMillis + timeMillis.coerceIn(0L, Long.MAX_VALUE - nowMillis), block)
        timers += timer
        return DisposableHandle { timers.remove(timer) }
    }

    fun advanceTo(elapsed: Long) {
        while (true) {
            val timer = timers.minByOrNull { it.dueMillis } ?: break
            if (timer.dueMillis > elapsed) break
            timers.remove(timer)
            nowMillis = timer.dueMillis
            timer.block.run()
        }
        nowMillis = elapsed
    }
}
