package mirror.render

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher

@OptIn(ExperimentalCoroutinesApi::class)
internal class PreviewBackgroundWork {
    private val clock = TestCoroutineScheduler()
    private val dispatcher = UnconfinedTestDispatcher(clock)

    @Volatile
    var used = false
        private set

    fun advanceTo(elapsed: Long) {
        clock.advanceTimeBy(elapsed - clock.currentTime)
        clock.runCurrent()
    }

    companion object {
        @Volatile
        private var active: PreviewBackgroundWork? = null

        // App bytecode reaches this from any thread. Outside a capture, use the real dispatcher.
        @JvmStatic
        fun defaultDispatcher(): CoroutineDispatcher {
            val work = active ?: return Dispatchers.Default
            work.used = true
            return work.dispatcher
        }

        fun <T> capture(block: (PreviewBackgroundWork) -> T): T {
            val work = PreviewBackgroundWork()
            active = work
            try {
                return block(work)
            } finally {
                active = null
            }
        }
    }
}
