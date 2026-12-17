package mirror.compat

import kotlin.time.Clock

object System {
    fun currentTimeMillis(): Long = Clock.System.now().toEpochMilliseconds()
    fun nanoTime(): Long = (performanceMillis() * 1_000_000).toLong()
}

private fun performanceMillis(): Double = js("performance.now()")
